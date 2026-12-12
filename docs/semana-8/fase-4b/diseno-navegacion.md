# Diseño de la corrección de navegación (L8)

Este documento describe la causa de la limitación L8 registrada en Fase 4, las alternativas evaluadas, la decisión adoptada y la configuración de Activities, tareas e Intents resultante. La reproducción y los resultados se encuentran en [Diagnóstico de L8](diagnostico-l8.md) y en [Validación de Fase 4B](validacion-fase-4b.md).

## Contexto y estado anterior

Fase 4 (commit productivo `e0f795e`) corrigió la limitación L1 de Fase 3 trasladando el Intent Filter del enlace `veterinariaapp://pedidos` a `EnlaceExternoActivity`. Esta Activity no tiene interfaz, se ejecuta en una tarea propia (`taskAffinity=""`) y reenvía la acción y la URI a `MainActivity` con `NEW_TASK`, `CLEAR_TOP` y `SINGLE_TOP`.

Fase 4 registró L8 así: si la tarea se creó con un Intent distinto del lanzador y el sistema finalizaba el proceso con otra Activity propia encima de `MainActivity`, el ícono agregaba una segunda `MainActivity`. El procedimiento de Fase 4 evitó el caso volviendo a crear la tarea desde el lanzador antes de finalizar el proceso; esa normalización aisló la restauración, pero no corrigió el defecto.

## Causa

Al recibir un Intent con `NEW_TASK` dirigido a la Activity raíz de una tarea existente, el sistema reutiliza la tarea y compara el Intent recibido con el Intent raíz de la tarea mediante la igualdad de filtro de Intents ([`Intent.filterEquals`](https://developer.android.com/reference/android/content/Intent#filterEquals(android.content.Intent)): acción, URI, tipo, identificador, paquete, componente y categorías; no compara extras ni flags). Si no coinciden y la Activity raíz no está en la cima, inicia una nueva instancia encima de la tarea. Este comportamiento corresponde al código de AOSP (`ActivityStarter`, tratamiento de una tarea reutilizada) y se comprobó de forma experimental en API 35 y API 37 (ver [Diagnóstico de L8](diagnostico-l8.md)).

En el estado anterior, cuando no existía la tarea, el reenvío de `EnlaceExternoActivity` la creaba con este Intent raíz:

```text
act=android.intent.action.VIEW dat=veterinariaapp://pedidos flg=0x34000000 cmp=cl.duoc.veterinariaapp/.MainActivity
```

El ícono del lanzador emite `act=android.intent.action.MAIN cat=[android.intent.category.LAUNCHER] cmp=cl.duoc.veterinariaapp/.MainActivity`, que nunca coincide con esa raíz. Con `AgendaActivity` o `DetallePedidoActivity` en la cima, pulsar el ícono agregaba otra `MainActivity`.

La reproducción de Fase 4B corrige la descripción de Fase 4 en un punto: la duplicación **no depende de la finalización del proceso**. Ocurre también con el proceso vivo, al volver desde la pantalla de inicio. La finalización del proceso solo la hace más visible, porque la tarea restaurada conserva su Intent raíz. La misma causa explica la incidencia I7 de Fase 4 con tareas creadas por `am start -n` sin acción.

## Alternativas evaluadas

| Alternativa | Efecto sobre L8 | Consecuencias | Decisión |
|---|---|---|---|
| `launchMode="singleTask"` en `MainActivity` | El ícono no duplica `MainActivity` | El ícono finaliza todas las Activities situadas encima: la agenda y el detalle no se restaurarían y los borradores se perderían. | Descartada |
| `singleInstance` o `singleInstancePerTask` | Evita la duplicación | Separa `MainActivity` de sus Activities secundarias o cambia la estructura de tareas; Atrás y Recientes cambian. `singleInstancePerTask` requiere API 31 (minSdk 23). | Descartada |
| Cambiar `taskAffinity` de forma global | No ataca la causa | La comparación depende del Intent raíz, no de la afinidad; altera la identidad de las tareas. | Descartada |
| `FLAG_ACTIVITY_CLEAR_TASK` o `makeRestartActivityTask` en el reenvío | Evita la duplicación en la tarea creada por el enlace | Destruye la tarea completa en cada enlace; viola la navegación ordinaria. | Descartada |
| Finalizar en `onCreate` una `MainActivity` que no es raíz y recibió el Intent del lanzador (`isTaskRoot`) | Oculta la duplicación | Crea y finaliza una Activity en cada caso; es un sustituto de una navegación coherente, expresamente excluido. | Descartada |
| Restaurar el Intent Filter `VIEW` en `MainActivity` | Reintroduce L1 | Fase 4 lo sustituyó por el receptor intermedio. | Descartada |
| Un único Intent `MAIN`/`LAUNCHER` desde el receptor con un extra propio que indique el historial | Corrige L8 | `MainActivity` está exportada: leer un extra abre una nueva vía de entrada que cualquier aplicación puede usar y contradice el contrato vigente («los extras no se leen»). | Descartada |
| Enviar primero el Intent del ícono y después el reenvío vigente | Corrige L8 | Sin cambios en el manifiesto, en los modos de lanzamiento ni en la validación de `MainActivity`. | **Adoptada** |

## Decisión adoptada

`EnlaceExternoActivity` envía dos Intents explícitos, en este orden:

1. `inicioDeTareaPrincipal(contexto)`: [`Intent.makeMainActivity`](https://developer.android.com/reference/android/content/Intent#makeMainActivity(android.content.ComponentName)) hacia `MainActivity` (acción `MAIN`, categoría `LAUNCHER`, sin URI ni extras) con `NEW_TASK`. Es el mismo Intent, salvo flags, que emite el ícono.
   - Si la tarea no existe, la crea con esa raíz.
   - Si existe con la misma raíz, solo la trae al frente.
   - Si `MainActivity` está en la cima, la recibe en `onNewIntent` y la interpreta como arranque ordinario (`SolicitudExterna.Ninguna`).
2. `reenvioAMainActivity(contexto, intent)`: sin cambios respecto de Fase 4. Contiene solo la acción y la URI recibidas, con `NEW_TASK`, `CLEAR_TOP` y `SINGLE_TOP`. Se finalizan las Activities propias situadas encima de `MainActivity` y la misma instancia recibe el enlace en `onNewIntent`.

Como toda tarea de la aplicación tiene ahora la raíz del ícono, el Intent del lanzador coincide siempre con ella. El sistema recupera la tarea tal como estaba, con el proceso vivo o tras su finalización, sin agregar instancias.

Componentes modificados:

- [`EnlaceExternoActivity.kt`](../../../app/src/main/java/cl/duoc/veterinariaapp/EnlaceExternoActivity.kt): segundo `startActivity` y la función `inicioDeTareaPrincipal`.
- [`MainActivity.kt`](../../../app/src/main/java/cl/duoc/veterinariaapp/MainActivity.kt): solo documentación (KDoc).

No se modificaron el manifiesto, los modos de lanzamiento, las afinidades, `interpretarSolicitudExterna`, el esquema Room ni ninguna otra Activity.

## Flujo del enlace

```mermaid
sequenceDiagram
    participant E as Emisor (otra aplicación o shell)
    participant R as EnlaceExternoActivity (tarea propia)
    participant S as Sistema (ActivityTaskManager)
    participant M as MainActivity (tarea de la aplicación)
    E->>S: VIEW veterinariaapp://pedidos
    S->>R: onCreate
    R->>S: 1. MAIN/LAUNCHER, NEW_TASK
    alt la tarea no existe
        S->>M: crea la tarea con raíz MAIN/LAUNCHER (onCreate, arranque ordinario)
    else la tarea existe
        S->>S: trae la tarea al frente (raíz coincidente, sin nueva instancia)
    end
    R->>S: 2. VIEW + URI, NEW_TASK | CLEAR_TOP | SINGLE_TOP
    S->>S: finaliza AgendaActivity o DetallePedidoActivity si están encima
    S->>M: onNewIntent(VIEW): validación y sección Historial
    R->>R: finish()
```

## Comportamiento esperado de la pila

| Situación | Pila resultante (superior a inferior) | Raíz de la tarea |
|---|---|---|
| Inicio desde el ícono | `[MainActivity]` | Intent del ícono |
| Enlace con la aplicación cerrada | `[MainActivity]`, sección Historial | `MAIN`/`LAUNCHER` (antes: `VIEW` + URI) |
| Enlace con `MainActivity`, la agenda o el detalle visibles, o en segundo plano | `[MainActivity]`, sección Historial; misma instancia y misma tarea | Sin cambios |
| Ícono con la agenda o el detalle visibles (proceso vivo) | `[AgendaActivity o DetallePedidoActivity, MainActivity]` | Sin cambios |
| Ícono tras finalizar el proceso con la agenda o el detalle visibles | `[AgendaActivity o DetallePedidoActivity, MainActivity]`, restauradas en un proceso nuevo | Sin cambios |
| Atrás desde la Activity restaurada | `[MainActivity]`; un segundo Atrás deja la tarea en segundo plano | Sin cambios |

## Restauración de estado

- La recuperación desde el ícono restaura la Activity superior con su estado guardado. Para la agenda, el borrador del formulario se conserva en el `SavedStateHandle` de `AgendaViewModel`. Para el detalle, el identificador del pedido proviene de los extras de su Intent explícito, que el sistema conserva en la tarea. No se agregó persistencia de borradores.
- `MainActivity` no vuelve a aplicar el enlace tras una recreación ni al restaurarse: solo interpreta `getIntent()` en `onCreate` sin estado guardado, y el Intent raíz ya no contiene la URI.
- **Formularios no confirmados ante un enlace:** el enlace es una apertura voluntaria de otro destino. `CLEAR_TOP` finaliza `AgendaActivity` y su ViewModel, por lo que el borrador no confirmado se descarta sin registrar ninguna cita. Al volver a abrir la agenda, el formulario está cerrado. Es el comportamiento de Fase 4, ahora comprobado expresamente (N19).

## Seguridad

- No cambian los componentes exportados: `MainActivity` (lanzador) y `EnlaceExternoActivity` (filtro `VIEW` `veterinariaapp://pedidos`). `AgendaActivity` y `DetallePedidoActivity` siguen con `exported="false"`.
- El primer Intent lo construye íntegramente la aplicación: no contiene acción, URI, extras, `ClipData`, flags ni permisos del emisor. El segundo conserva las garantías de Fase 4 (caso A34).
- La validación de `MainActivity` no cambia: un Intent `MAIN` sin URI se interpreta como arranque ordinario y no lee extras.
- No se agregaron permisos, proveedores, servicios ni receptores.

## Consecuencias para futuras entradas

Una entrada futura mediante notificaciones (Fase 5) que abra un destino interno deberá preservar la misma invariante: la tarea de la aplicación se crea con la raíz del ícono. Por ejemplo, con un `PendingIntent` construido con `TaskStackBuilder` cuya Activity inferior sea `MainActivity` con el Intent del ícono, o pasando por un receptor equivalente. Esta fase no implementa notificaciones.

## Limitaciones

| Id | Descripción |
|---|---|
| L9 | Una tarea creada con la versión anterior (raíz `VIEW`) que siguiera existiendo tras la actualización conservaría esa raíz, y el ícono podría duplicar `MainActivity` en ella. Las tareas creadas después de la actualización no se ven afectadas. En una comprobación exploratoria en API 35 (fuera de la secuencia formal) no ocurrió: la instalación con `adb install -r` finalizó las Activities de la tarea antigua; el ícono creó una tarea nueva con raíz `MAIN`/`LAUNCHER` y la entrada antigua desapareció de Recientes ([evidencia](evidencias/exploracion/l9-actualizacion-api-35/)). No se comprobó en API 37 ni con una actualización desde una tienda de aplicaciones. |
| L10 | Cada enlace provoca, además del reenvío, la llegada del Intent del ícono. Si `MainActivity` está en la cima, recibe dos llamadas a `onNewIntent` (arranque ordinario y enlace); el resultado final es el del enlace. |

Estado: el operador aceptó L9 y L10 como limitaciones conocidas en Fase 4C; no se investigan ni se modifican.

## Fuentes

- Android Developers, [Tasks and the back stack](https://developer.android.com/guide/components/activities/tasks-and-back-stack).
- Android Developers, [`<activity>`: `launchMode` y `taskAffinity`](https://developer.android.com/guide/topics/manifest/activity-element).
- Android Developers, referencia de [`Intent.filterEquals`](https://developer.android.com/reference/android/content/Intent#filterEquals(android.content.Intent)) e [`Intent.makeMainActivity`](https://developer.android.com/reference/android/content/Intent#makeMainActivity(android.content.ComponentName)).
- Código de AOSP, `ActivityStarter` (reutilización de una tarea al iniciar su Activity raíz con un Intent distinto). Se cita como referencia de implementación; el comportamiento se comprobó experimentalmente.

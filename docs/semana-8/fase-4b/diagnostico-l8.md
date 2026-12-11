# Diagnóstico de L8

Este documento registra la reproducción de L8 con el código de Fase 4 (commit productivo `e0f795e`), su causa y la comparación con el comportamiento tras la corrección (commit `4d8b6da`). El diseño de la corrección se describe en [Diseño de la navegación](diseno-navegacion.md), y la validación completa en [Validación de Fase 4B](validacion-fase-4b.md).

## Descripción registrada en Fase 4

Fase 4 registró L8 como limitación a partir de ejecuciones exploratorias: tras finalizar el proceso con `AgendaActivity` o `DetallePedidoActivity` visible en una tarea creada por un Intent distinto del lanzador, el ícono agregaba una segunda `MainActivity` encima de la pila restaurada. Atribuyó la diferencia a que el Intent del ícono no coincide con el Intent raíz de la tarea y la dejó fuera de su alcance, sin cambiar el código productivo ([Diseño de Fase 4](../fase-4/diseno-agenda.md#limitaciones-conocidas), [Validación de Fase 4](../fase-4/validacion-fase-4.md#ejecuciones-exploratorias)). Ese registro histórico no se modifica.

Fase 4B confirma esa explicación con el Intent raíz registrado por el sistema, comprueba que la duplicación no requiere la muerte del proceso y la reproduce con el mismo procedimiento que después valida la corrección.

## Reproducción

### Procedimiento externo con el APK de Fase 4

Se ejecuta [`navegacion_fase4b.py`](../herramientas/navegacion_fase4b.py) con el APK debug compilado desde `e0f795e`. Es el mismo procedimiento que valida la corrección (paso 08 de la [secuencia formal](validacion-fase-4b.md#secuencia-formal)). En la recuperación, el ícono se pulsa en el lanzador del sistema, sin borrar datos y sin forzar la raíz de la tarea.

Resultado en Pixel 6 API 35: 201 de 229 comprobaciones aprobadas. Las 28 fallidas corresponden exclusivamente a la raíz de la tarea creada por la URI (N02) y a los escenarios en que la tarea nace de la URI (N11, N12, sus tres repeticiones y N13-ADB), además del agregado N18. Los escenarios con la tarea creada desde el ícono (N09 y N10) se aprobaron. En Medium Phone API 37 (paso 12) el resultado fue el mismo, 201 de 229, con exactamente las mismas 28 comprobaciones fallidas.

Raíz de la tarea según `dumpsys activity recents` (evidencia en `dumpsys/`):

| Escenario | Tarea | Intent raíz |
|---|---|---|
| N01, creada por el ícono | 314 | `act=MAIN cat=[LAUNCHER] flg=0x10200000 cmp=.../.MainActivity` |
| N02, creada por la URI | 316 | `act=VIEW dat=veterinariaapp://pedidos flg=0x34000000 cmp=.../.MainActivity` |

Pila de la tarea en N11 (agenda) y N12 (detalle), de la Activity superior a la inferior:

| Escenario | Momento | PID | Pila |
|---|---|---|---|
| N11 | Antes de finalizar | 17588 | `AgendaActivity`, `MainActivity` |
| N11 | Tras `am kill` | (ninguno) | `AgendaActivity`, `MainActivity` |
| N11 | Tras pulsar el ícono | 18020 | **`MainActivity`**, `AgendaActivity`, `MainActivity` |
| N12 | Antes de finalizar | 18708 | `DetallePedidoActivity`, `MainActivity` |
| N12 | Tras `am kill` | (ninguno) | `DetallePedidoActivity`, `MainActivity` |
| N12 | Tras pulsar el ícono | 18982 | **`MainActivity`**, `DetallePedidoActivity`, `MainActivity` |

Las capturas `12-n11-tras-recuperar.png` y `14-n12-tras-recuperar.png` muestran la sección Clientes de la `MainActivity` nueva en lugar del formulario o del detalle. El mismo resultado se repitió en N11-R1 a N11-R3, en N12-R1 a N12-R3 y en N13-ADB, donde el ícono se emite con `am start`. La reproducción es determinista: falló en las nueve recuperaciones de tareas creadas por la URI (cinco con la agenda y cuatro con el detalle) en cada dispositivo.

En API 37 se observaron las mismas raíces (`MAIN` `0x10200000` en N01, tarea 335; `VIEW` `0x34000000` en N02, tarea 337) y las mismas pilas: N11, tarea 351, PID 14068 antes y 14591 después, `MainActivity`, `AgendaActivity`, `MainActivity`; N12, tarea 353, PID 15381 antes y 15663 después, `MainActivity`, `DetallePedidoActivity`, `MainActivity`. Las capturas 12 y 14 del paso 12 muestran igualmente la sección Clientes.

### Pruebas instrumentadas sin la corrección

Las pruebas A35 a A38 ([Inventario de pruebas](pruebas-fase-4b.md#pruebas-instrumentadas-nuevas)) se ejecutaron en API 35 con el primer envío de `EnlaceExternoActivity` desactivado temporalmente, es decir, con el comportamiento de Fase 4. El cambio no se confirmó y el archivo se restauró antes de continuar.

| Prueba | Resultado | Mensaje |
|---|---|---|
| A35 | Fallida | Acción raíz esperada `MAIN`, obtenida `VIEW` |
| A36 | Fallida | Se esperaba la misma `AgendaActivity` reanudada; se obtuvo una `MainActivity` |
| A37 | Fallida | Se esperaba la misma `DetallePedidoActivity` reanudada; se obtuvo una `MainActivity` |
| A38 | Aprobada | Solo examina la función auxiliar del primer envío |

A36 y A37 se ejecutan dentro del proceso de la aplicación, que nunca se finaliza. Por tanto, **la duplicación no depende de la muerte del proceso**: basta con que la tarea haya nacido de la URI y que otra Activity propia esté encima de `MainActivity` cuando se pulsa el ícono. La muerte del proceso solo hace visible el caso más frecuente, porque es la situación en que el usuario vuelve a la aplicación desde el ícono en lugar de desde Recientes.

## Causa

Cuando un Intent con `FLAG_ACTIVITY_NEW_TASK` apunta a la Activity raíz de una tarea existente, el sistema reutiliza esa tarea. Que además entregue el Intent a la instancia existente o cree otra encima depende de dos condiciones:

- si el Intent nuevo equivale al Intent raíz de la tarea según `Intent.filterEquals`, que compara la acción, la URI, el tipo, el componente y las categorías, sin considerar los extras;
- si la Activity raíz se encuentra en la cima.

Si el Intent equivale al raíz, el sistema solo trae la tarea al frente tal como estaba. Si no equivale y la Activity raíz no está en la cima, sin flags que lo impidan, inicia una instancia nueva encima. Así lo implementa `ActivityStarter` en el código fuente de Android (AOSP) y lo describe la documentación de [tareas y pila de actividades](https://developer.android.com/guide/components/activities/tasks-and-back-stack).

En Fase 4, `EnlaceExternoActivity` creaba la tarea con el Intent `VIEW veterinariaapp://pedidos` reenviado a `MainActivity`, que quedaba registrado como raíz. El Intent del ícono (`MAIN`/`LAUNCHER`) nunca equivale a esa raíz, de modo que, con la agenda o el detalle encima, el sistema añadía una `MainActivity`. Con la tarea creada desde el ícono, la raíz es el propio Intent del ícono y el problema no aparece. Esa diferencia coincide exactamente con los escenarios fallidos y aprobados de la reproducción.

Se descartaron como causa:

- **La restauración del estado:** el destino restaurado (agenda o detalle) conserva su identificador de `ActivityRecord` y su estado; la Activity nueva se añade encima, no lo sustituye.
- **El procedimiento de prueba:** el mismo procedimiento, con el APK corregido, no produce duplicación.
- **El dispositivo o el emulador:** el resultado es idéntico en las nueve recuperaciones de cada uno de los dos dispositivos, con Android 15 y Android 17, y en la prueba instrumentada.

## Comparación tras la corrección

Con el APK compilado desde `4d8b6da`, el mismo procedimiento (paso 09) aprueba las 229 comprobaciones en API 35:

| Escenario | Intent raíz de la tarea | Pila tras pulsar el ícono |
|---|---|---|
| N01, creada por el ícono | `act=MAIN cat=[LAUNCHER] flg=0x10200000` | No aplica |
| N02, creada por la URI | `act=MAIN cat=[LAUNCHER] flg=0x10000000` | No aplica |
| N11 | Igual que N02 (tarea 248) | `AgendaActivity`, `MainActivity` (PID 11137 antes, 11576 después) |
| N12 | Igual que N02 (tarea 250) | `DetallePedidoActivity`, `MainActivity` (PID 12329 antes, 12547 después) |

La raíz de la tarea creada por la URI difiere de la del ícono solo en el flag `FLAG_ACTIVITY_RESET_TASK_IF_NEEDED` (`0x00200000`), que `filterEquals` no considera. Las capturas `12-n11-tras-recuperar.png` y `14-n12-tras-recuperar.png` del paso 09 muestran el formulario con el borrador y el detalle de PED-001. Las pruebas A35 a A38 se aprueban en ambos dispositivos.

En Medium Phone API 37 (paso 13) también se aprueban las 229 comprobaciones: N02 crea la tarea 372 con raíz `act=MAIN cat=[LAUNCHER] flg=0x10000000`; tras pulsar el ícono, la pila de N11 es `AgendaActivity`, `MainActivity` (tarea 386, PID 31772 antes y 32274 después) y la de N12, `DetallePedidoActivity`, `MainActivity` (tarea 388, PID 1447 antes y 2095 después). El detalle por dispositivo se encuentra en [Validación de Fase 4B](validacion-fase-4b.md#resultados-por-dispositivo).

## Evidencias

| Evidencia | Ubicación |
|---|---|
| Procedimiento con el APK de Fase 4 | [`evidencias/navegacion-antes/`](evidencias/navegacion-antes/) |
| Procedimiento con el APK corregido | [`evidencias/navegacion/`](evidencias/navegacion/) |
| Pruebas instrumentadas sin la corrección | [`evidencias/instrumentadas-sin-correccion/`](evidencias/instrumentadas-sin-correccion/) |

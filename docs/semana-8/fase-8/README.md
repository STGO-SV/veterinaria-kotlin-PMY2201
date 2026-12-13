# Semana 8, Fase 8: Validación integral del producto terminado

Esta fase acredita el funcionamiento integrado de la versión final de la Semana 8, sin incorporar funcionalidades. Combina la regresión automatizada completa en ambos dispositivos con una secuencia externa breve, [`integracion_fase8.py`](../herramientas/integracion_fase8.py), centrada en las interacciones entre los componentes de las Fases 5, 6 y 7.

## Versión validada

| Elemento | Valor |
|---|---|
| Código validado | `c5dbcbf` (cierre de Fase 7); esta fase no modifica código productivo ni pruebas |
| Procedimiento de integración | `b5b8884` |
| Documentación y evidencias | Commit posterior a `b5b8884` |

## Entorno

- Windows 11, Gradle 9.6, AGP 9.5.3, Kotlin 2.2.10, Room 2.8.5, compileSdk y targetSdk 37, minSdk 23.
- Pixel 6 API 35 (Android 15) como AVD principal.
- Medium Phone API 37.0 (Android 17).
- Ambos emuladores se iniciaron con `-no-snapshot -read-only`.

## Resultados automatizados

| Comprobación | Resultado |
|---|---|
| Compilación debug (`:app:assembleDebug`) y consumidores de prueba | Correcta |
| Compilación release (`:app:compileReleaseKotlin :app:processReleaseMainManifest`, procedimiento de Fase 4) | Correcta |
| Pruebas unitarias | 136 de 136: `:app` 53 ejecutadas en esta fase; `:datos` y `:utilidades` `UP-TO-DATE`, porque sus entradas no cambiaron desde la última ejecución |
| Android Lint (`:app`) | 0 errores y 8 advertencias (`GradleDependency` y `NewerVersionAvailable`, heredadas) |
| Android Lint (`:consumidor-pedidos`) | 0 errores y 1 advertencia (`MissingApplicationIcon`) |
| Instrumentadas, Pixel 6 API 35 (suite completa) | 102 de 102, sin omisiones |
| Instrumentadas, Medium Phone API 37.0 (suite completa) | 102 de 102, sin omisiones |

Los informes XML de ambos dispositivos llevan marca de tiempo de esta fase y corresponden al código validado. Son 102 casos distintos, ejecutados una vez en cada dispositivo.

## Integración externa

La secuencia se ejecutó en API 35 sobre un APK compilado con `-PdemostrarProgreso=true` (1,8 s de latencia en el Service), con datos ficticios. Resultado: 38 de 38 comprobaciones en el primer intento ([resultado](evidencias/integracion/resultado-api35.json)).

| Escenario | Acreditación |
|---|---|
| Registro y selección de cliente | Mediante la interfaz; cliente persistido en Room |
| Confirmación de pedido y existencias | PED-001 confirmado; Alimento 12 → 8 y Pelota 15 → 14 en la base |
| Consulta de pedidos persistidos | Estado leído de la base e historial visible |
| Actualización desde el historial | «Actualizar o cancelar PED-001», localizado en la `LazyColumn`, abre el detalle; avance a «En preparación» |
| Aviso automático y Service en segundo plano | Inicio pulsado tras la solicitud: Service activo con la aplicación en segundo plano, aviso publicado, transición persistida y Service detenido después |
| Notificación hacia el historial | Abre MainActivity con el estado actualizado y una sola MainActivity en la pila |
| Cancelación desde el historial | Estado `CANCELADO` persistido, existencias repuestas una vez (12 y 15) y la tarjeta muestra «Estado final» sin acciones |
| Broadcast Receiver | Evento real `adb emu power ac off/on` con la aplicación en segundo plano: aviso «Alimentación conectada» sin cambios en los datos; avisos sin datos personales |
| Content Provider | La variante autorizada lee PED-001 con el estado vigente `CANCELADO`; la variante sin permiso recibe `SecurityException` ([autorizada](evidencias/integracion/instrument-autorizado-api35.txt), [sin permiso](evidencias/integracion/instrument-sin-permiso-api35.txt)) |
| Intent implícito y enlace externo | `VIEW veterinariaapp://pedidos` abre el historial con una sola MainActivity |
| Intents explícitos | Detalle del pedido y agenda abiertos desde la pantalla principal |
| Agenda | AgendaActivity abierta y vuelta a la pantalla principal; su funcionalidad completa la acreditan las pruebas instrumentadas de agenda en ambos dispositivos |
| Persistencia tras finalizar el proceso | `am kill` con la aplicación en segundo plano; al volver desde el ícono, el pedido sigue cancelado y la base es idéntica |

La secuencia no se repitió en API 37. Sus componentes ya estaban acreditados allí por las suites instrumentadas de esta fase y por los procedimientos de las Fases 5 (28 de 28) y 6 (13 de 13). El punto pendiente era específico de API 35.

## Comprobaciones pendientes resueltas

| Pendiente | Resolución |
|---|---|
| Fase 5, I2: historial desde la notificación en API 35 | **Resuelta.** Con la tarea creada desde el ícono real (`Navegacion.iniciar_en_frio("icono")`), la notificación abrió el historial con la pila `[MainActivity]` ([captura](evidencias/capturas/01-historial-desde-la-notificacion-api35.png)). |
| Procedimientos externos con el historial en `LazyColumn` | **Resuelta** para el procedimiento usado. `Dispositivo.buscar` desplaza la pantalla hasta encontrar el pedido; la secuencia localizó y abrió PED-001 dos veces. Los procedimientos históricos no se modificaron. |
| Migración hasta el esquema vigente | **Sin brecha.** G25 migra de la versión 1 a la 3 conservando los datos comerciales y contrasta con `3.json`. G26 migra de la 2 a la 3 con datos y cita, verifica las tablas, asigna `CONFIRMADO` a los pedidos históricos y persiste una transición posterior. Ambas aprobaron en los dos dispositivos. |
| Denegación al usuario `shell` (Fase 6, API 35) | Acreditada manualmente en Fase 6; no se repitió. |
| Detalle con fuente ampliada y tema oscuro (limitación de Fase 7) | **Resuelta.** Con fuente al 200 % y tema oscuro, los controles «Pasar a «En preparación»» y «Cancelar pedido» de un pedido no terminal siguen alcanzables ([captura](evidencias/capturas/03-detalle-fuente-200-oscuro-api35.png)). La captura se obtuvo tras la secuencia, con una comprobación manual breve: se confirmó PED-002 desde el carrito y se aplicaron la fuente y el tema con `configurar` de `capturas_fase7.py` (3 de 3 comprobaciones). |

## Evidencias anteriores reutilizadas

Cada fase acreditó estas evidencias sobre el código de entonces. Las suites instrumentadas de esta fase vuelven a cubrir los mismos comportamientos sobre la versión final, en ambos dispositivos.

| Comportamiento | Evidencia | Justificación |
|---|---|---|
| Supervivencia al proceso, ambos dispositivos | [Fase 2](../fase-2/README.md) | Persistencia sin cambios de diseño; recuperación revalidada en el paso 7 de la secuencia |
| Activities e Intents (62 comprobaciones) | [Fase 3](../fase-3/README.md) | Intents sin cambios desde 4B; enlace e Intents explícitos revalidados |
| Agenda y actualización desde Fase 3 | [Fase 4](../fase-4/README.md) | Agenda sin cambios desde Fase 4; pruebas instrumentadas aprobadas en ambos dispositivos |
| Navegación entre tareas (L8 resuelta) | [Fase 4B](../fase-4b/README.md) | No se reproduce L8 con versiones anteriores; la pila sin duplicados se revalidó tras la notificación y el enlace |
| Service, avisos, permiso denegado y receptor | [Fase 5](../fase-5/README.md) | Capturas de API 37 vigentes; la secuencia actual revalida la integración en API 35 |
| Content Provider y modelo de permisos | [Fase 6](../fase-6/README.md) | Contrato sin cambios; consulta y denegación revalidadas con datos de esta sesión |
| Interfaz y responsividad | [Fase 7](../fase-7/README.md) | Capturas vigentes; solo se añadió la del detalle |

## Incidencias y limitaciones restantes

- **Incidencias.** No se produjeron incidencias de infraestructura ni fallos en esta fase. No se usaron reintentos ni reinicios de AVD.
- **Defectos productivos.** No se identificaron defectos productivos.
- **Limitaciones aceptadas.** L9, L10 y las limitaciones documentadas en las Fases 5 a 7 siguen vigentes:
  - `START_NOT_STICKY`.
  - Receptor activo solo mientras existe el proceso.
  - Firma de depuración compartida para el permiso `signature`.
  - Sin `ContentObserver`.
  - La primera tarjeta del historial puede quedar bajo el borde en pantallas estrechas.

  Ninguna impide satisfacer los requisitos.
- **Lint.** Persisten las advertencias de Lint heredadas, que tratan sobre versiones de dependencias.

## Cumplimiento de los requisitos académicos

| Requisito de Semana 8 | Estado | Acreditación |
|---|---|---|
| Service con notificaciones automáticas, también en segundo plano | Cumplido | Fase 5; secuencia de esta fase |
| Broadcast Receiver ante un evento real del sistema | Cumplido | Fase 5; secuencia de esta fase |
| Content Provider con permisos para aplicaciones autorizadas | Cumplido | Fase 6; secuencia de esta fase |
| Integración entre componentes | Cumplido | Secuencia de esta fase (38 de 38) |
| Interfaz Compose y Material 3: logotipo, navegación, formulario con validación e historial con `LazyColumn` | Cumplido | Fase 7; suites de esta fase |
| Persistencia, Activities, Intents y agenda (fases anteriores) | Cumplido | Fases 2 a 4B; suites de esta fase |

Dictamen: la versión `c5dbcbf` compila; la regresión automatizada aprueba en ambos dispositivos; los componentes exigidos funcionan de manera integrada; y el pendiente de Fase 5 en API 35 quedó resuelto. No hay defectos conocidos que impidan satisfacer los requisitos académicos.

## Reproducción

Requisitos generales: los de la [reproducción de Fase 4](../fase-4/README.md#reproducción).

```powershell
.\gradlew.bat :app:assembleDebug :datos:test :utilidades:test :app:testDebugUnitTest :app:lintDebug :app:compileReleaseKotlin :app:processReleaseMainManifest
```

```powershell
$env:ANDROID_SERIAL = "emulator-5554"; .\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
.\gradlew.bat :app:assembleDebug -PdemostrarProgreso=true :consumidor-pedidos:assembleDebug :consumidor-pedidos:assembleAutorizadoDebugAndroidTest :consumidor-pedidos:assembleSinPermisoDebugAndroidTest
```

```powershell
python docs/semana-8/herramientas/integracion_fase8.py --adb <adb> --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --consumidor consumidor-pedidos/build/outputs/apk --salida <directorio>
```

La secuencia borra los datos de la aplicación, registra datos ficticios, instala las variantes consumidoras y desconecta y reconecta la alimentación del emulador. Debe ejecutarse con un límite de tiempo externo.

## Evidencias

[`evidencias/`](evidencias/) contiene:

- Los informes XML instrumentados de ambos dispositivos.
- El resultado de la secuencia y las salidas de los consumidores.
- Tres capturas de API 35, revisadas visualmente.
- Un [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) que se excluye a sí mismo.

No se incluye el XML de Lint, porque contiene rutas absolutas del equipo; su resultado se resume arriba.

| Captura | Acredita |
|---|---|
| [01](evidencias/capturas/01-historial-desde-la-notificacion-api35.png) | Historial abierto desde la notificación (Fase 5, I2), con «En preparación» |
| [02](evidencias/capturas/02-historial-pedido-cancelado-api35.png) | Pedido cancelado desde el historial: estado final y sin acciones |
| [03](evidencias/capturas/03-detalle-fuente-200-oscuro-api35.png) | Detalle con fuente al 200 % y tema oscuro, con los controles alcanzables |

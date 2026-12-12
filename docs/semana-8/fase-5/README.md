# Semana 8, Fase 5: Service, notificaciones de pedidos y Broadcast Receiver

Esta fase incorpora estados a los pedidos confirmados. Agrega un Started Service que aplica cada cambio de estado y publica un aviso local, y un Broadcast Receiver que responde al evento del sistema `ACTION_POWER_CONNECTED`. Los avisos son notificaciones locales del dispositivo: no se envían a los clientes ni a ningún servidor.

## Referencias Git

| Commit | Contenido |
|---|---|
| `159c3c6` | Punto de partida (cierre de Fase 4C) |
| `828d72a` | Código productivo: estados, migración 2 a 3, Service, avisos, receptor e interfaz |
| `de9e101` | Pruebas unitarias e instrumentadas |
| `355d77e` | Procedimiento ADB [`servicio_fase5.py`](../herramientas/servicio_fase5.py) |
| Commit posterior | Esta documentación y sus evidencias |

## Componentes

| Componente | Módulo | Responsabilidad |
|---|---|---|
| `EstadoPedido`, `exigirTransicionPedido`, `CambioEstadoPedido` | `:datos` | Estados, transiciones permitidas y rechazo `TransicionPedidoNoPermitida` |
| `RepositorioEstadoPedidos` | `:datos` | Contrato del cambio de estado, implementado por `ClinicaVeterinaria` (memoria) y `RepositorioClinicaPersistente` (Room) |
| `MIGRACION_2_3` | `:app` | Agrega `pedidos.estado` (esquema 3) |
| `ServicioEstadoPedidos` | `:app` | Started Service no exportado: aplica la transición y publica el aviso |
| `AvisosLocales` | `:app` | Canales, comprobación del permiso, contenido de los avisos y `PendingIntent` hacia el historial |
| `ReceptorAlimentacion` | `:app` | `BroadcastReceiver` de `ACTION_POWER_CONNECTED`, registrado dinámicamente |
| `DetallePedidoViewModel`, `PantallaDetallePedido`, `SeccionPedidos` | `:app` | Estado visible en el historial y en el detalle; botones de transición en el detalle |

```mermaid
sequenceDiagram
    participant U as Detalle (Activity)
    participant VM as DetallePedidoViewModel
    participant S as ServicioEstadoPedidos
    participant R as RepositorioClinicaPersistente
    participant N as AvisosLocales
    U->>VM: cambiarEstado(nuevo)
    VM->>S: startService (Intent explícito)
    S->>R: cambiarEstadoPedido (dispatcher de E/S, transacción)
    R-->>S: CambioEstadoPedido o rechazo
    S->>N: notificarEstado (solo si se confirmó)
    R-->>VM: nueva revisión, el detalle se vuelve a leer
    S->>S: stopSelf al terminar
```

## Estados y transiciones

```mermaid
stateDiagram-v2
    [*] --> CONFIRMADO
    CONFIRMADO --> EN_PREPARACION
    EN_PREPARACION --> LISTO_PARA_RETIRO
    LISTO_PARA_RETIRO --> ENTREGADO
    CONFIRMADO --> CANCELADO
    EN_PREPARACION --> CANCELADO
    LISTO_PARA_RETIRO --> CANCELADO
    ENTREGADO --> [*]
    CANCELADO --> [*]
```

- **Validación.** La transición se valida en el dominio (`EstadoPedido.admite`) y otra vez en la transacción del repositorio. El `UPDATE` exige además el estado leído, de modo que una solicitud repetida o concurrente no puede aplicarse dos veces.
- **Cancelación.** En la misma transacción repone las unidades de cada línea. Como `CANCELADO` es terminal, la devolución no puede repetirse.
- **Importes.** El detalle, los importes y la tasa histórica no se modifican ni se recalculan.
- **Migración.** `MIGRACION_2_3` ejecuta `ALTER TABLE pedidos ADD COLUMN estado TEXT NOT NULL DEFAULT 'CONFIRMADO'`. Los pedidos existentes ya estaban confirmados y la versión anterior no registraba avances posteriores, por lo que `CONFIRMADO` es el único estado justificado; no se emiten avisos retroactivos. No hay migración destructiva.

## Service y notificaciones

- **Tipo de Service.** Basta un Started Service de corta duración. Se inicia desde la interfaz visible, lo que Android permite en todas las versiones. El trabajo, una transacción de SQLite, dura milisegundos, por lo que no se requiere un Foreground Service ni un tipo de servicio en primer plano.
- **Ejecución.** El trabajo corre fuera del hilo principal. Mientras hay solicitudes pendientes, el proceso conserva la prioridad de un Service iniciado y completa el trabajo aunque la aplicación pase a segundo plano. Al terminar la última solicitud llama a `stopSelf(startId)`. Usa `START_NOT_STICKY`.
- **Avisos.** Hay avisos para todas las transiciones; los exigidos son `EN_PREPARACION` y `LISTO_PARA_RETIRO`. Su contenido es solo el identificador, el estado y un texto breve, sin datos del cliente. Cada pedido usa su número como identificador de notificación, de modo que un aviso posterior reemplaza al anterior. Los avisos se publican en el canal `pedidos`; desde API 26 se crean los canales `pedidos` y `sistema`.
- **Permiso `POST_NOTIFICATIONS`.** Desde Android 13 el detalle lo solicita en contexto, al pulsar una transición. La transición se envía con cualquier respuesta: si el permiso se deniega, el cambio se persiste y solo se omite el aviso. `AvisosLocales.permitidas` comprueba el permiso y `areNotificationsEnabled`.
- **Apertura del historial.** Al pulsar el aviso, un `PendingIntent` inmutable abre el historial mediante un Intent explícito hacia `EnlaceExternoActivity` con `veterinariaapp://pedidos`, sin extras. Reutiliza así la navegación validada en Fase 4B.
- **Repeticiones (L10).** Recibir varias veces el Intent de navegación solo muestra el historial, sin escrituras ni avisos. La recreación de la Activity no repite solicitudes, porque el cambio solo se solicita con un botón.

## Broadcast Receiver

- **Evento.** `ACTION_POWER_CONNECTED`, un broadcast protegido que solo emite el sistema.
- **Registro.** Desde Android 8.0 este broadcast implícito no se entrega a receptores declarados en el manifiesto. Por eso `VeterinariaApplication.onCreate` lo registra dinámicamente con `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`.
- **Cuándo recibe eventos.** Mientras exista el proceso de la aplicación, en primer o segundo plano. Si el sistema finaliza el proceso, no recibe eventos hasta que la aplicación vuelva a iniciarse.
- **Comportamiento.** Valida la acción, publica el aviso «Alimentación conectada» en el canal `sistema` si el permiso lo permite y no accede a repositorios ni a datos comerciales.

## Resultados

| Comprobación | Resultado |
|---|---|
| Compilación debug y Kotlin de release; Android Lint | Código de retorno 0; Lint con 0 errores y 8 advertencias, de las mismas categorías que la línea base |
| Pruebas unitarias | 136 de 136 (130 heredadas; nuevas: P01 a P05 en `EstadoPedidoTest` y U36 en `DetallePedidoViewModelTest`) |
| Instrumentadas, Pixel 6 API 35 (suite completa) | 91 de 91 (83 heredadas y 8 nuevas) |
| Instrumentadas, Medium Phone API 37.0 (selección de Fase 5) | 16 de 16: `AvisosFase5Test`, `EstadoPedidoRoomTest`, `MigracionRoomTest` y `DetallePedidoActivityTest` |
| Procedimiento ADB, API 37 | 28 de 28 |
| Procedimiento ADB, API 35 (segundo intento) | 27 de 28; ver la incidencia I2 |

Pruebas instrumentadas nuevas:

| Id | Prueba | Comportamiento |
|---|---|---|
| G26 | `MigracionRoomTest.migraDeLaVersion2ALa3...` | Migración 2 a 3 con datos y cita: tablas idénticas salvo la columna nueva, pedidos `CONFIRMADO` y transición posterior persistida |
| G27 a G29 | `EstadoPedidoRoomTest` | Avance persistido tras reabrir y con importes intactos; rechazos sin cambios ni revisión nueva; cancelación que repone existencias una sola vez |
| A39 y A40 | `AvisosFase5Test.laTransicionDesdeElDetalle...` | Botón del detalle, Service y aviso de `EN_PREPARACION` y de `LISTO_PARA_RETIRO`, sin datos personales; la recreación no genera avisos |
| A41 | `AvisosFase5Test.lasSolicitudesNoPermitidas...` | Transición no permitida, pedido inexistente o acción ajena sin cambios ni avisos; dos solicitudes iguales aplican una sola transición |
| A42 | `AvisosFase5Test.elReceptorValidaLaAccion...` | Acciones no admitidas ignoradas; aviso ante `ACTION_POWER_CONNECTED` sin cambios en los datos |
| A43 | `AvisosFase5Test.unaAplicacionNoPuedeSimular...` | Una aplicación sin privilegios no puede emitir el broadcast protegido (`SecurityException`) |

El procedimiento ADB acredita lo que no puede comprobarse desde el proceso de prueba:

- La transición se completa con la aplicación en segundo plano: el Service seguía activo tras pulsar Inicio, el aviso apareció después y el Service se detuvo al terminar.
- El aviso abre el historial con una sola `MainActivity`.
- Con el permiso denegado, la transición se persiste sin aviso y sin errores.
- Un evento real de alimentación (`adb emu power ac off` seguido de `on`), con la aplicación en segundo plano, produce el aviso sin cambiar los datos.

Para la comprobación en segundo plano se usó un APK compilado con `-PdemostrarProgreso=true`. En ese APK, el Service espera 1,8 s antes de escribir. SHA-256 del APK: `d37de2ebecabb458e95bb49139a7b79d513dd9d704dc147596505f3bbe3853d0`.

Cambios a pruebas heredadas, sin debilitar sus aserciones:

- G25 migra ahora de la versión 1 a la vigente, se contrasta con `3.json` y compara las tablas sin la columna nueva, que verifica aparte.
- `DetallePedidoActivityTest.verificarPed001` desplaza la lista hasta el encabezado antes de comprobarlo, porque la tarjeta de estado alarga el detalle y la lista restaurada conserva su desplazamiento.

## Incidencias

| Id | Incidencia | Tratamiento |
|---|---|---|
| I1 | En la segunda ejecución completa en API 35, el watchdog finalizó `system_server`: el WindowManager quedó bloqueado 66 s. La ejecución se interrumpió con «System has crashed» tras 57 pruebas. | Fallo del emulador, del mismo tipo que I4 de Fase 4B. Se usó el único reinicio del AVD y la repetición aprobó 91 de 91. |
| I2 | En API 35 falló «Una sola MainActivity tras la notificación». `preparar` de Fase 3 crea la tarea con `am start -n`, sin acción; con esa raíz el sistema apila otra `MainActivity` (L8, Fase 4B). El primer intento además se interrumpió por el mismo motivo. | Defecto del procedimiento, no de la aplicación. El script se corrigió para iniciar la tarea desde el ícono (`Navegacion.iniciar_en_frio`). Agotados los dos intentos en API 35, la comprobación se acreditó en API 37 (28 de 28). |
| I3 | Lint informó `UseKtx` en `AvisosLocales` (`Uri.parse`). | Se sustituyó por `toUri()`, que es equivalente, antes del commit productivo. Las pruebas instrumentadas y el APK del procedimiento se generaron justo antes de ese cambio; no se repitieron porque el cambio no afecta su validez. |

## Reproducción

Requisitos y comandos generales: los de la [reproducción de Fase 4](../fase-4/README.md#reproducción).

```powershell
.\gradlew.bat :datos:test :utilidades:test :app:testDebugUnitTest :app:lintDebug :app:compileReleaseKotlin
```

```powershell
$env:ANDROID_SERIAL = "emulator-5554"; .\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
.\gradlew.bat :app:assembleDebug -PdemostrarProgreso=true
```

```powershell
python docs/semana-8/herramientas/servicio_fase5.py --adb <adb> --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

El procedimiento ADB tiene estos efectos sobre el emulador:

- Borra los datos de la aplicación y registra datos ficticios.
- Concede y revoca `POST_NOTIFICATIONS`.
- Desconecta y reconecta la alimentación del emulador.
- Requiere el lanzador predeterminado.

Debe ejecutarse con un límite de tiempo externo, según la [guía de herramientas](../herramientas/README.md).

## Evidencias

[`evidencias/`](evidencias/) contiene:

- Las capturas del procedimiento en API 37, revisadas visualmente.
- Los informes XML de las pruebas instrumentadas.
- Los resultados JSON del procedimiento en ambos dispositivos.
- Un [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) que se excluye a sí mismo.

Los registros completos de Gradle, Logcat y los intentos descartados se conservaron fuera del repositorio, conforme a la política documental vigente.

| Captura | Acredita |
|---|---|
| [01](evidencias/capturas/01-detalle-confirmado-api37.png) | Detalle con estado Confirmado y controles de transición |
| [02](evidencias/capturas/02-aviso-en-preparacion-en-segundo-plano-api37.png) | Aviso del Service publicado con la aplicación en segundo plano |
| [03](evidencias/capturas/03-historial-desde-la-notificacion-api37.png) | Historial abierto desde el aviso, con el estado actualizado |
| [04](evidencias/capturas/04-dialogo-permiso-notificaciones-api37.png) | Solicitud contextual de `POST_NOTIFICATIONS` |
| [05](evidencias/capturas/05-listo-para-retiro-sin-permiso-api37.png) | Transición persistida con el permiso denegado |
| [06](evidencias/capturas/06-aviso-alimentacion-conectada-api37.png) | Aviso del receptor ante el evento real de alimentación |

## Limitaciones

- Con `START_NOT_STICKY`, si el sistema finaliza el proceso antes de confirmar la transacción, la solicitud no se aplica y el usuario debe repetirla. Ningún cambio queda a medias, porque la transacción es atómica.
- El receptor solo recibe eventos mientras existe el proceso de la aplicación (registro dinámico).
- Si la Activity se recrea mientras se muestra el diálogo de permiso, la transición pendiente no se envía y el usuario debe pulsarla de nuevo.
- La denegación del permiso no se prueba de forma instrumentada, porque revocarlo finaliza el proceso de la prueba. La acredita el procedimiento ADB en ambos dispositivos.
- La regresión externa completa de Fases 3, 4 y 4B no se repitió. Queda reservada para Fase 8.

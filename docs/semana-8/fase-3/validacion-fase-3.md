# Validación de Fase 3

Resultados de las comprobaciones formales del 10/12/2026 (hora de Chile continental, UTC−03:00) sobre el commit `417324bd7102f195d18dca1bf1fcc7ecc51a893c`, árbol `81a2fe27cff091f1cb61974d9d6919bd53246d91`, rama `semana-8`. Durante la secuencia formal el código productivo, las pruebas, el procedimiento externo y la configuración Gradle correspondían a ese commit; los únicos archivos no confirmados eran las evidencias que la propia secuencia generaba. Los artefactos están en [`evidencias/`](evidencias/README.md).

## Entorno

| Elemento | Valor |
|---|---|
| Sistema anfitrión | Windows 11, Git Bash para la ejecución de los comandos |
| Gradle / AGP / Kotlin del proyecto | Gradle 9.6.0 (Wrapper), AGP 9.5.3, Kotlin 2.2.10 (el registro `00-version.txt` indica Kotlin 2.3.21, que corresponde al runtime de Gradle) |
| JDK | Lanzador 21.0.12; demonio compatible con Java 25 según `gradle/gradle-daemon-jvm.properties` |
| SDK | compileSdk y targetSdk 37, minSdk 23 (sin cambios) |
| AVD 1 | `Pixel_6_API_35`: Android 15, API 35, `google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.043/12960925:userdebug/dev-keys` |
| AVD 2 | `Medium_Phone_API_37.0`: Android 17, API 37, `google/sdk_gphone64_x86_64/emu64xa:17/CE2A.260420.051.A2/16418371:user/release-keys` |
| Inicio de los emuladores | `emulator -avd <AVD> -no-snapshot -read-only -no-boot-anim -no-audio`, uno a la vez, como `emulator-5554`; detenidos con `adb emu kill`. No se modificó la configuración de los AVD. |
| Python | Python 3 para el procedimiento externo |

## Secuencia formal

| Paso | Comando | Código de retorno | Duración | Comprobación |
|---|---|---|---|---|
| 00 | `./gradlew --version` | 0 | 1 s | V0 |
| 01 | `./gradlew clean` | 0 | 3 s | — |
| 02 | `./gradlew :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks` | 0 | 24 s | V1 |
| 03 | `./gradlew :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses` | 0 | 5 s | V1 |
| 04 | `./gradlew :app:assembleDebugAndroidTest` | 0 | 7 s | V1 |
| 05 | `./gradlew :app:compileReleaseKotlin :app:processReleaseMainManifest` | 0 | 11 s | V1, V8 |
| 06 | `./gradlew :datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue` | 0 | 4 s | V2 |
| 07 | `./gradlew :app:lintDebug --rerun` | 0 | 35 s | V3 |
| 08 | `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` con API 35 | 0 | 226 s | V4 |
| 09 | `python docs/semana-8/herramientas/validacion_fase3.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>` con API 35 | 0 | 427 s | V5 |
| 10 | Paso 08 con API 37 | 0 | 218 s | V6 |
| 11 | Paso 09 con API 37 | 0 | 423 s | V7 |

Todos los comandos de Gradle se ejecutaron con `--console=plain`. El paso 01 se mantiene, como en Fase 2, porque `--rerun-tasks` sobre un directorio `build/` con estado incremental previo de KSP provocó la incidencia I1 de Fase 2; en esta fase no se reprodujo y no se requirió limpieza adicional. Los registros de cada paso y el [resumen con códigos de retorno](evidencias/registros/gradle/resumen-comandos.txt) se conservan en [`registros/gradle/`](evidencias/registros/gradle/).

## Resultados

### V1. Compilación

APK debug, clases de prueba unitaria, APK instrumentado y Kotlin de release compilados con código de retorno 0. Advertencias del compilador: únicamente las dos advertencias de API deprecada heredadas (`createAndroidComposeRule` en `ClinicaComposeTest.kt:42` y `NavegacionSemana6Test.kt:51`, registradas en `04-apk-instrumentado.txt`). El código y las pruebas de Fase 3 no agregan advertencias.

### V2. Pruebas unitarias

| Módulo | Suites | Casos | Aprobados | Fallidos | Omitidos |
|---|---|---|---|---|---|
| `:datos` | 9 | 55 | 55 | 0 | 0 |
| `:utilidades` | 2 | 7 | 7 | 0 | 0 |
| `:app` | 6 | 44 | 44 | 0 | 0 |
| **Total** | **17** | **106** | **106** | **0** | **0** |

106 = 86 heredadas + 20 nuevas. El detalle por suite está en los XML de [`unitarias/`](evidencias/unitarias/).

### V3. Android Lint

0 errores y 8 advertencias (5 `GradleDependency` y 3 `NewerVersionAvailable`), las mismas de la línea base y de Fase 2 ([H8](../hallazgos.md#h8)). El código de Fase 3 no agrega problemas de Lint. XML en [`lint/`](evidencias/lint/lint-results-debug.xml).

### V4 y V6. Pruebas instrumentadas

| Suite | Casos | Pixel 6 API 35 | Medium Phone API 37.0 |
|---|---|---|---|
| `ClinicaComposeTest` (heredada) | 9 | 9 aprobados | 9 aprobados |
| `NavegacionSemana6Test` (heredada) | 10 | 10 aprobados | 10 aprobados |
| `PersistenciaInterfazTest` (heredada) | 2 | 2 aprobados | 2 aprobados |
| `persistencia.PersistenciaRoomTest` (heredada) | 16 | 16 aprobados | 16 aprobados |
| `persistencia.ContratoRepositoriosTest` (heredada) | 1 | 1 aprobado | 1 aprobado |
| `DetallePedidoActivityTest` | 7 | 7 aprobados | 7 aprobados |
| `EnlaceExternoTest` | 4 | 4 aprobados | 4 aprobados |
| `DetallePedidoInterfazTest` | 6 | 6 aprobados | 6 aprobados |
| `persistencia.ConsultaPedidoRoomTest` | 1 | 1 aprobado | 1 aprobado |
| **Total** | **56** | **56 aprobados** | **56 aprobados** |

Sin fallos, errores ni omisiones en ningún dispositivo. Los XML, `device-info.pb`, el código de salida y 56 registros de Logcat por dispositivo están en [`instrumentadas/`](evidencias/instrumentadas/).

### V5 y V7. Procedimiento externo y ciclo de vida

| Dispositivo | Comprobaciones | PID antes de `am kill` | PID tras `am kill` | PID tras el reinicio | Activity tras el reinicio |
|---|---|---|---|---|---|
| Pixel 6 API 35 | 62 aprobadas de 62 | 13710 | ninguno | 15358 | `MainActivity` (`LaunchState: COLD`) |
| Medium Phone API 37.0 | 62 aprobadas de 62 | 6953 | ninguno | 8857 | `MainActivity` (`LaunchState: COLD`) |

Resultados relevantes, idénticos en ambos dispositivos:

- **Resolución (E01):** `cmd package query-activities` devuelve una sola Activity, `cl.duoc.veterinariaapp/.MainActivity`, para `veterinariaapp://pedidos`; `veterinariaapp://clientes` no resuelve ninguna Activity de la aplicación.
- **Enlace (E02, E03):** con la aplicación detenida, `am start` informa `LaunchState: COLD` y muestra el historial. Con la aplicación abierta informa «intent has been delivered to currently running top-most instance», muestra el historial y la pila contiene una sola `MainActivity`.
- **Entradas no autorizadas (E04):** las tres URI no autorizadas, acompañadas de los extras `EXTRA_ID_PEDIDO=PED-001` y `accion=vaciar_carrito`, muestran «Enlace no admitido» y no abren el detalle; `veterinariaapp://clientes` termina con `Error: Activity not started, unable to resolve Intent`.
- **Activity no exportada (E05):** `am start -n cl.duoc.veterinariaapp/.DetallePedidoActivity` termina con `java.lang.SecurityException: Permission Denial: starting Intent ... from null (pid=..., uid=2000) not exported from uid ...` y código de retorno 255.
- **Selector real (E08):** se abre `com.android.intentresolver/.ChooserActivityLauncher` con el título «Sharing text» y la vista previa del resumen; la cancelación con retroceso vuelve a `DetallePedidoActivity`. No se eligió ninguna aplicación.
- **Recreación frente a muerte del proceso:** las recreaciones por rotación, tema oscuro y escala de fuente conservaron el PID y el pedido (E09). Tras `am kill` no quedó ningún proceso del paquete y el nuevo inicio creó otro PID; el pedido, la selección y el carrito se recuperaron desde Room (E11, E12).
- **Ausencia de mutaciones (E06, E08, E12):** el contenido de las tablas `productos`, `clientes`, `pedidos`, `lineas_pedido`, `carrito` y `sesion` es idéntico antes y después de todas las solicitudes externas, del selector y del reinicio. Importes persistidos: tasa `0.19`, subtotal 34.000, descuento 3.200, IVA 5.852 y total 36.652.
- **Observación L1:** con `DetallePedidoActivity` en la cima, el enlace se entrega a la tarea pero la Activity visible sigue siendo el detalle (captura `13-enlace-con-detalle-en-la-cima`). Ver [limitaciones](diseno-actividades-intents.md#limitaciones-conocidas).
- Los ajustes de rotación, modo nocturno y escala de fuente se restablecieron a sus valores iniciales.

El procedimiento se ejecuta con el usuario `shell` de ADB (uid 2000), que no es una aplicación de terceros: dispone de permisos adicionales (por ejemplo, `pm clear`, `run-as` sobre una aplicación depurable o `settings`). Aun así, el sistema le denegó la apertura de la Activity no exportada, de modo que una aplicación sin esos privilegios también la tendría denegada. La imagen API 35 es `userdebug`; no se usó `adb root`.

### V8. Manifiestos combinados

Copias en [`manifiestos/`](evidencias/manifiestos/).

| Elemento | Debug | Release |
|---|---|---|
| `MainActivity` | `exported="true"`, `launchMode="singleTop"`, filtros `MAIN`/`LAUNCHER` y `VIEW` `veterinariaapp://pedidos` | Igual |
| `DetallePedidoActivity` | `exported="false"`, sin Intent Filter | Igual |
| Permisos | Solo `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, generado por AndroidX y ya presente en Fase 2 | Igual |
| `<queries>` | Ninguno | Ninguno |
| Componentes de bibliotecas | `PreviewActivity` y `ComponentActivity` (dependencias de depuración, exportadas), `InitializationProvider`, `MultiInstanceInvalidationService`, `ProfileInstallReceiver` | Sin las dos Activities de depuración |

Respecto de Fase 2, los únicos cambios son el modo `singleTop`, el segundo Intent Filter de `MainActivity` y la declaración de `DetallePedidoActivity` no exportada.

## Ejecuciones exploratorias

Antes de la secuencia formal se ejecutaron compilaciones, pruebas unitarias e instrumentadas y dos ensayos del procedimiento externo en API 35, sobre el código aún no confirmado. Sus resultados no se usan como evidencia de aceptación; solo se registran las incidencias que produjeron cambios.

## Incidencias

| Id | Descripción | Tratamiento |
|---|---|---|
| I1 | En la primera ejecución exploratoria de las pruebas instrumentadas en API 35, `EnlaceExternoTest.conLaAplicacionAbiertaElEnlaceNavegaAlHistorial` falló al cerrar el escenario: `Activity never becomes requested state "[DESTROYED]" (last lifecycle transition = "PAUSED")`. Las otras 55 pruebas se aprobaron. | Se eliminó la llamada a `setIntent` en `onNewIntent`, innecesaria porque la Activity no vuelve a leer su Intent. La suite se aprobó a continuación y en las corridas formales. No se aisló otra causa. |
| I2 | En el primer ensayo del procedimiento externo, con `MainActivity` en modo estándar y abierta en Clientes, un segundo `am start` de `veterinariaapp://pedidos` solo trajo la tarea al frente: el Intent no se procesó y la aplicación siguió en Clientes. | Se adoptó `launchMode="singleTop"` (decisión D04). E03 lo comprueba en ambos dispositivos. |
| I3 | Defectos del propio procedimiento externo durante los ensayos: el panel de ajustes rápidos del emulador quedó desplegado y ocultó la aplicación, y una URI con `&` se interpretó en el shell del dispositivo (`rc=127`). | El procedimiento pliega la barra de estado al comenzar y entrecomilla cada argumento de `am start`. No afectan al código de la aplicación. |

## Reconciliación de H7

El commit `5085fe6` de Fase 2 solo cambió `PersistenciaInterfazTest` a la API v2 (`createEmptyComposeRule`), para no agregar una advertencia nueva; no modificó `ClinicaComposeTest` ni `NavegacionSemana6Test`. El registro de Fase 2 [`04-apk-instrumentado.txt`](../fase-2/evidencias/registros/gradle/04-apk-instrumentado.txt) y el de esta fase conservan las dos advertencias originales. Por lo tanto, H7 continúa pendiente: las advertencias originales no se resolvieron en Fase 2 ni en Fase 3. Las pruebas nuevas de Fase 3 usan la API v2 y no agregan advertencias. No se migraron las pruebas heredadas porque la migración cambia el despachador de pruebas (`StandardTestDispatcher`) y no estaba autorizada como objetivo de la fase.

## Estado de los hallazgos

| Hallazgo | Estado | Fundamento |
|---|---|---|
| [H1](../hallazgos.md#h1) Ausencia de persistencia | Resuelto en Fase 2 | Sin cambios; el detalle lee de Room. |
| [H2](../hallazgos.md#h2) Selección limitada a la Activity | Resuelto en Fase 2 para la selección | Se conserva al pasar entre Activities (A04, A05, E10). |
| [H3](../hallazgos.md#h3) Escrituras en el hilo principal | Resuelto en Fase 2 | La lectura del detalle también se realiza en `Dispatchers.IO`. |
| [H4](../hallazgos.md#h4) Grafo reemplazable en producción | Mitigado en Fase 2 | Sin cambios; las pruebas nuevas usan el mismo mecanismo de reemplazo para pruebas. |
| [H5](../hallazgos.md#h5) Copias de seguridad no declaradas | Resuelto en Fase 2 | Sin cambios (V8). |
| [H6](../hallazgos.md#h6) Listas sin composición diferida | Parcialmente resuelto | El detalle usa `LazyColumn`; el catálogo, el carrito, los clientes y el historial siguen en `Column`. |
| [H7](../hallazgos.md#h7) API de pruebas deprecada | Pendiente sin cambios | Ver reconciliación. |
| [H8](../hallazgos.md#h8) Versiones más recientes disponibles | Pendiente sin cambios | Las mismas 8 advertencias de Lint; no se actualizaron dependencias. |
| [H9](../hallazgos.md#h9) Agenda no implementada | Fuera de alcance | No autorizado en Fase 3. |
| [H10](../hallazgos.md#h10) Ausencia de integración continua | Pendiente | Fuera del alcance de Fase 3. |
| [H11](../hallazgos.md#h11) Directorios vacíos en la raíz | Sin cambios | Requiere revisión manual del operador. |
| [H12](../hallazgos.md#h12) Componentes exportados | Verificado | Única Activity propia exportada: `MainActivity`; `DetallePedidoActivity` no exportada y rechazada desde ADB (V5, V7, V8). |

## Limitaciones de la validación

- Solo se usaron emuladores; no hubo dispositivos físicos.
- El enlace se emitió desde ADB y desde `Instrumentation`, no desde un navegador ni otra aplicación real (limitación L3 del diseño).
- El selector se abrió y canceló; no se compartió con ninguna aplicación de destino.
- No se generó ni probó un APK de release firmado; la variante release se validó por compilación de Kotlin y manifiesto combinado.
- La ventana estrecha, amplia, horizontal y la fuente ampliada al 200 % se comprobaron con `DeviceConfigurationOverride` en pruebas instrumentadas, sin capturas; las capturas cubren la orientación horizontal, el tema oscuro y la fuente al 150 % en los emuladores.

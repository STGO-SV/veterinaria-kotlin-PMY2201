# Validación de Fase 4

Resultados de las comprobaciones formales del 10 y el 11/12/2026 (hora de Chile continental, UTC−03:00), rama `semana-8`. Los artefactos están en [`evidencias/`](evidencias/README.md).

## Commits validados

| Elemento | Commit | Árbol |
|---|---|---|
| Código productivo, pruebas y configuración Gradle | `e0f795e262c6bd7e0f72bb0a91d42dab5dc3515f` | `6b6e4988e5d8649901176e82f07380651860d58a` |
| Procedimientos ADB (`validacion_fase4.py`, `actualizacion_fase4.py`) | `585f29d00fd78176046b9b1e3cb8656ee40b81f4` | `de9acbd110aecda63bdfb2b6e07f00359cb27fa7` |

Los pasos 00 a 07 de la secuencia formal se ejecutaron con HEAD en `e0f795e`. Los commits `84b8cc6`, `3034c7f`, `38ef0e6` y `585f29d`, posteriores, solo modifican los procedimientos ADB de [`herramientas/`](../herramientas/) (incidencias I6, I7 e I9); `git diff --stat e0f795e 585f29d` no muestra otros archivos. Los pasos 08 a 10 y 12 se ejecutaron con HEAD en `38ef0e6`; los pasos 11 (repetido) y 13, con HEAD en `585f29d`. `585f29d` solo cambia la atribución de Logcat en la función `ejecutar` de `validacion_fase4.py`, que `actualizacion_fase4.py` no utiliza, por lo que los pasos 09 y 12 no se ven afectados; el procedimiento externo de API 35 se repitió (paso 13) para que ambos dispositivos se validen con la misma versión. Todos los pasos con dispositivo usan el APK debug compilado en el paso 01 desde `e0f795e` (SHA-256 `bf2d727825f27de5547313706395db28774a56ee48fe91dcf8d52b7edf21c9eb`). Durante toda la secuencia los únicos archivos no confirmados eran los documentos de `docs/semana-8/fase-4/` y los índices de documentación, que no intervienen en la compilación ni en los procedimientos.

## Entorno

| Elemento | Valor |
|---|---|
| Sistema anfitrión | Windows 11, Git Bash para la ejecución de los comandos |
| Gradle / AGP / Kotlin del proyecto | Gradle 9.6.0 (Wrapper), AGP 9.5.3, Kotlin 2.2.10, KSP; Room 2.8.5 (el registro `00-version.txt` indica Kotlin 2.3.21, que corresponde al runtime de Gradle) |
| JDK | Lanzador 21.0.12; demonio compatible con Java 25 según `gradle/gradle-daemon-jvm.properties` |
| SDK | compileSdk y targetSdk 37, minSdk 23 (sin cambios) |
| AVD 1 | `Pixel_6_API_35`: Android 15, API 35, `google/sdk_gphone64_x86_64/emu64xa:15/AE3A.240806.043/12960925:userdebug/dev-keys` |
| AVD 2 | `Medium_Phone_API_37.0`: Android 17, API 37 |
| Zona horaria de los emuladores | `America/Santiago`; idioma del sistema inglés |
| Inicio de los emuladores | `emulator -avd <AVD> -no-snapshot -read-only -no-boot-anim -no-audio`, uno a la vez, como `emulator-5554`; detenidos con `adb emu kill`. No se modificó la configuración de los AVD. |
| Python | Python 3 para los procedimientos ADB |
| APK de referencia de Fase 3 | Compilado desde una extracción independiente del commit `417324b` obtenida con `git archive` (árbol `81a2fe27cff091f1cb61974d9d6919bd53246d91`), sin modificar ramas ni el árbol de trabajo; SHA-256 `2db29d9f4fe1aa1d333785688ec822060e799221181390f8658b75ee6e75c5c8`. No se incorpora al repositorio. |

## Secuencia formal

| Paso | Comando | Código de retorno | Duración | Comprobación |
|---|---|---|---|---|
| 00 | `./gradlew --version` | 0 | 2 s | V0 |
| 01 | `./gradlew :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks` | 0 | 27 s | V1 |
| 02 | `./gradlew :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses --rerun-tasks` | 0 | 13 s | V1 |
| 03 | `./gradlew :app:assembleDebugAndroidTest --rerun-tasks` | 0 | 16 s | V1 |
| 04 | `./gradlew :app:compileReleaseKotlin :app:processReleaseMainManifest --rerun-tasks` | 0 | 9 s | V1, V9 |
| 05 | `./gradlew :datos:test --rerun :utilidades:test --rerun :app:testDebugUnitTest --rerun --continue` | 0 | 4 s | V2 |
| 06 | `./gradlew :app:lintDebug --rerun-tasks` | 0 | 48 s | V3 |
| 07 | `./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` con API 35 | 0 | 564 s | V4 |
| 08 | `python docs/semana-8/herramientas/validacion_fase4.py --adb <adb> --serial emulator-5554 --apk <apk> --salida <directorio>` con API 35 | 0 | 966 s | V5 |
| 09 | `python docs/semana-8/herramientas/actualizacion_fase4.py --adb <adb> --serial emulator-5554 --apk-anterior <apk-fase-3> --apk-nuevo <apk> --salida <directorio>` con API 35 | 0 | 401 s | V6 |
| 10 | Paso 07 con API 37 | 0 | 288 s | V4 |
| 11 | Paso 08 con API 37, repetido con un emulador recién iniciado y los procedimientos de `585f29d` | 0 | 867 s | V5 |
| 12 | Paso 09 con API 37 | 0 | 361 s | V6 |
| 13 | Paso 08 con API 35, repetido con un emulador recién iniciado y los procedimientos de `585f29d` | 0 | 868 s | V5 |

Todos los comandos de Gradle se ejecutaron con `--console=plain`. A diferencia de Fase 3, la compilación y Lint usan `--rerun-tasks` y las pruebas unitarias `--rerun` en cada tarea, porque en una ejecución descartada `--rerun` reutilizó análisis de Lint marcados como actualizados (incidencia I2); con ello no se requirió el paso `clean`. Los pasos 08 de los tres intentos anteriores con código de retorno 1 se conservan como `08-validacion-adb-api-35-descartada-1.txt` a `-3.txt` (incidencias I6 e I7), y el primer intento del paso 11, también con código de retorno 1, como `11-validacion-adb-api-37-descartada-1.txt` (incidencias I8 e I9). El paso 08 definitivo (71 de 71, procedimientos de `38ef0e6`) queda sustituido como evidencia del procedimiento externo de API 35 por el paso 13. Los registros de cada paso y el [resumen con códigos de retorno](evidencias/registros/gradle/resumen-comandos.txt) están en [`registros/gradle/`](evidencias/registros/gradle/).

## Resultados

### V1. Compilación

APK debug, clases de prueba unitaria, APK instrumentado y Kotlin de release compilados con código de retorno 0 (44, 29, 61 y 14 tareas ejecutadas). Los registros 01 a 04 no contienen advertencias del compilador (`w:`) ni errores (`e:`). Las dos advertencias de API deprecada de `createAndroidComposeRule` que Fase 3 registró en `04-apk-instrumentado.txt` ya no aparecen ([H7](#estado-de-los-hallazgos)). El único aviso del registro 01 es el de AGP sobre la biblioteca nativa `libandroidx.graphics.path.so`, que se empaqueta sin reducir y también figura en las fases anteriores.

### V2. Pruebas unitarias

| Módulo | Suites | Casos | Aprobados | Fallidos | Omitidos |
|---|---|---|---|---|---|
| `:datos` | 10 | 71 | 71 | 0 | 0 |
| `:utilidades` | 2 | 7 | 7 | 0 | 0 |
| `:app` | 7 | 52 | 52 | 0 | 0 |
| **Total** | **19** | **130** | **130** | **0** | **0** |

130 = 106 heredadas + 24 nuevas (`AgendaVeterinariaTest`, 16, y `AgendaViewModelTest`, 8). El detalle por suite está en los XML de [`unitarias/`](evidencias/unitarias/).

### V3. Android Lint

0 errores y 8 advertencias (5 `GradleDependency` y 3 `NewerVersionAvailable`), las mismas de la línea base ([H8](../hallazgos.md#h8)). El código de Fase 4 no agrega problemas de Lint después de declarar el idioma de los recursos (incidencia I1). XML en [`lint/`](evidencias/lint/lint-results-debug.xml).

### V4. Pruebas instrumentadas

| Suite | Casos | Pixel 6 API 35 | Medium Phone API 37.0 |
|---|---|---|---|
| `ClinicaComposeTest` (heredada, adaptada) | 9 | 9 aprobados | 9 aprobados |
| `NavegacionSemana6Test` (heredada, adaptada) | 10 | 10 aprobados | 10 aprobados |
| `PersistenciaInterfazTest` (heredada) | 2 | 2 aprobados | 2 aprobados |
| `persistencia.PersistenciaRoomTest` (heredada) | 16 | 16 aprobados | 16 aprobados |
| `persistencia.ContratoRepositoriosTest` (heredada) | 1 | 1 aprobado | 1 aprobado |
| `DetallePedidoActivityTest` (heredada) | 7 | 7 aprobados | 7 aprobados |
| `EnlaceExternoTest` (heredada, adaptada) | 4 | 4 aprobados | 4 aprobados |
| `DetallePedidoInterfazTest` (heredada) | 6 | 6 aprobados | 6 aprobados |
| `persistencia.ConsultaPedidoRoomTest` (heredada) | 1 | 1 aprobado | 1 aprobado |
| `AgendaActivityTest` | 5 | 5 aprobados | 5 aprobados |
| `AgendaInterfazTest` | 7 | 7 aprobados | 7 aprobados |
| `EnlaceAgendaTest` | 4 | 4 aprobados | 4 aprobados |
| `persistencia.AgendaRoomTest` | 6 | 6 aprobados | 6 aprobados |
| `persistencia.MigracionRoomTest` | 1 | 1 aprobado | 1 aprobado |
| **Total** | **79** | **79 aprobados** | **79 aprobados** |

Sin fallos, errores ni omisiones en ningún dispositivo. Las adaptaciones de las pruebas heredadas se describen en el [inventario](pruebas-fase-4.md#pruebas-heredadas). Los XML, `device-info.pb`, el código de salida y 79 registros de Logcat por dispositivo están en [`instrumentadas/`](evidencias/instrumentadas/).

La corrida en API 35 duró 564 s y la de API 37, 288 s. En API 35 el caso más lento fue `ClinicaComposeTest.lasSolicitudesNoAutorizadasSeRechazanSinMutaciones` (62,6 s), y el registro del emulador contiene fallos de `dequeueBuffer` y esperas de `SurfaceSyncGroup` agotadas. En ejecuciones exploratorias con un emulador recién iniciado esos casos heredados tardaron entre 4 y 13 s; en API 37 el caso más lento tardó 23,7 s. Se registra como observación del entorno (incidencia I5): todos los casos se aprobaron y las pruebas no dependen de tiempos de espera fijos.

### V5. Procedimiento externo de agenda

| Dispositivo | Comprobaciones | Órdenes `am kill` | PID antes de finalizar | PID tras finalizar | PID tras el reinicio | Activity restaurada |
|---|---|---|---|---|---|---|
| Pixel 6 API 35 (paso 13) | 71 aprobadas de 71 | 1 | 10473 | ninguno | 10664 | `AgendaActivity`, pila `[AgendaActivity, MainActivity]` |
| Medium Phone API 37.0 (paso 11) | 71 aprobadas de 71 | 1 | 12057 | ninguno | 12277 | `AgendaActivity`, pila `[AgendaActivity, MainActivity]` |

El paso 08 en API 35, con los procedimientos de `38ef0e6`, también obtuvo 71 de 71 (dos órdenes `am kill`, PID 8741 a 8942); su `resultado.json` se conserva en [`ejecuciones-anteriores/`](evidencias/procedimiento-externo/ejecuciones-anteriores/).

El procedimiento ([`validacion_fase4.py`](../herramientas/validacion_fase4.py)) opera la interfaz real con `input` y `uiautomator`. Las comprobaciones se identifican con los elementos F01 a F15 del [inventario](pruebas-fase-4.md#procedimiento-externo-de-agenda). Resultados relevantes, iguales en ambos dispositivos salvo donde se indica:

- **Apertura y estado vacío (F01, F12):** la sección Agenda ofrece «Abrir agenda» y abre `AgendaActivity`, que muestra el estado vacío. La apertura directa con `am start -n cl.duoc.veterinariaapp/.AgendaActivity` termina con `java.lang.SecurityException: Permission Denial ... not exported`.
- **Registro y validación (F03):** el cliente seleccionado se propone como valor inicial; un intento sin mascota muestra el error asociado y no registra nada; se registran tres citas (Toby, Luna, Kira) con los selectores reales de fecha y hora, con los horarios planificados.
- **Rechazo de un intervalo incompatible (F04):** el formulario anticipa «horario ocupado», la confirmación se rechaza con el aviso de superposición junto a los botones, el formulario conserva los datos y no se agrega ninguna cita.
- **Reprogramación, cancelación y atención (F05 a F07):** Luna se reprograma a 45 minutos con nuevo inicio y observaciones conservadas; Kira se cancela tras confirmar; Toby se marca como atendida, tras confirmar, desde su hora de inicio (`espera_atencion_segundos` 0). Los filtros Atendidas y Canceladas muestran cada cita en el historial y los estados persisten en Room.
- **Recreación (F08):** rotación con un borrador abierto, tema oscuro y escala de fuente 1,5 conservan el borrador y las citas sin cambiar de PID.
- **Muerte del proceso (F09, F10):** con la tarea creada desde el Intent del lanzador y la agenda abierta, `am kill` (repetido hasta que no queda proceso, ver I6; una orden bastó en los pasos 11 y 13) deja sin proceso al paquete. Al pulsar el ícono se crea un nuevo PID y se restaura `AgendaActivity` sobre una única `MainActivity`; las tres citas, sus estados, la reprogramación y el historial se recuperan, y la base es idéntica antes y después.
- **Datos comerciales (F11):** las tablas `productos`, `clientes`, `pedidos`, `lineas_pedido`, `carrito` y `sesion` son idénticas a las iniciales; importes de PED-001: tasa `0.19`, subtotal 34.000, descuento 3.200, IVA 5.852 y total 36.652.
- **Enlace `veterinariaapp://pedidos` (F13, F14):** con la agenda visible, el enlace muestra el historial en la misma `MainActivity` (mismo PID), cierra la agenda y `EnlaceExternoActivity` no queda en la pila; un segundo enlace no duplica `MainActivity`; Atrás no regresa a la agenda cerrada; el enlace funciona con la aplicación en segundo plano y con la aplicación detenida (`LaunchState: COLD`). Con `DetallePedidoActivity` visible, el enlace muestra el historial y cierra el detalle: se corrige la limitación L1 de Fase 3. Tras finalizar el proceso con la agenda abierta, el enlace muestra el historial sin agenda ni `MainActivity` duplicada.
- **Entradas no admitidas y ausencia de mutaciones (F15):** `veterinariaapp://pedidos/PED-001` con extras muestra «Enlace no admitido» en `MainActivity` sin cambios en la base; tras todas las solicitudes externas hay tres citas y los datos comerciales no cambian.
- **Logcat:** en API 35, 777 líneas del proceso de la aplicación (UID 10221); en API 37, 763 líneas (UID 10247). En ninguno aparece el nombre del cliente, el correo, las mascotas, el motivo ni las observaciones. En el Logcat completo de API 35 el correo ficticio aparece 4 veces, todas en líneas de `uiautomator` (volcados de jerarquía solicitados por el procedimiento). En el de API 37 el correo y los nombres Toby, Luna, Kira y Milo aparecen una vez cada uno, todas en líneas de `adbd` que registran la orden `input text` del propio procedimiento (incidencia I9). Las líneas externas se conservan en `logcat-apariciones-externas.txt` de cada dispositivo.
- Los ajustes de rotación, modo nocturno y escala de fuente se restablecieron a sus valores iniciales.

Los horarios de las citas dependen de la hora de ejecución y difieren entre dispositivos. Las 21 capturas de cada dispositivo se inspeccionaron visualmente y muestran el estado descrito en su nombre.

Como en Fase 3, el procedimiento se ejecuta con el usuario `shell` de ADB (uid 2000), que tiene permisos que no posee una aplicación de terceros; aun así el sistema le denegó la apertura de `AgendaActivity`. No se usó `adb root`.

### V6. Actualización sobre la instalación de Fase 3

| Dispositivo | Comprobaciones | Esquema antes / después | Fecha de primera instalación conservada | Cita tras finalizar el proceso |
|---|---|---|---|---|
| Pixel 6 API 35 | 26 aprobadas de 26 | 1 / 2 | Sí | Recuperada (interfaz y base) |
| Medium Phone API 37.0 | 26 aprobadas de 26 | 1 / 2 | Sí | Recuperada (interfaz y base) |

El procedimiento ([`actualizacion_fase4.py`](../herramientas/actualizacion_fase4.py)) prepara un entorno controlado: borra los datos del paquete, instala el APK de referencia de Fase 3 y vuelve a borrar sus datos, de modo que la base la crea la versión de Fase 3. Con esa versión registra un cliente ficticio seleccionado, el pedido PED-001 y un carrito pendiente, y comprueba que la sección Agenda está «En desarrollo» y que el esquema es la versión 1 sin tabla `citas`. Después actualiza con `adb install -r` al APK de Fase 4, sin desinstalar ni borrar datos: la fecha de primera instalación se mantiene y solo cambia la de última actualización. Al iniciar, la base está en la versión 2 con la tabla `citas` vacía, las tablas comerciales son idénticas y la interfaz conserva la selección, el carrito y el historial. Se registra una cita (Nala), se finaliza el proceso y la cita se recupera en la interfaz y en la base; por último se confirma PED-002 y PED-001 no cambia.

La preparación borra los datos solo antes de instalar la versión anterior; la actualización evaluada no borra datos ni desinstala. Ambos APK son debug y están firmados con la misma clave de depuración.

### V7. Migración de Room

`MigracionRoomTest` (G25) se aprobó en ambos dispositivos: crea una base de la versión 1 a partir del esquema exportado [`1.json`](../../../app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/1.json), la puebla con datos comerciales, ejecuta `MIGRACION_1_2` y la validación de Room, contrasta tablas, columnas, índices y claves foráneas con [`2.json`](../../../app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/2.json), comprueba los datos comerciales y registra y recupera una cita. Los hashes de identidad son `bfe25e2a57b41ec1ff2d0722013fa7f7` (versión 1, sin cambios respecto de Fase 2) y `c2264fd8ae54da312d132f936ecc1939` (versión 2). La prueba no usa `room-testing` (incidencia I3). La migración sobre una base creada por la aplicación de Fase 3 se comprueba en V6.

### V8. Corrección de la apertura externa (L1 de Fase 3)

| Situación | Resultado | Comprobación |
|---|---|---|
| Agenda visible | Historial en la misma `MainActivity`; agenda cerrada; receptor fuera de la pila | A31; F13 |
| Detalle de pedido visible | Historial; detalle cerrado | A32; F14 |
| URI no admitida con la agenda visible | Aviso «Enlace no admitido»; sin mutaciones | A33; F15 |
| Extras y flags del emisor | No se propagan al Intent reenviado | A34 |
| Aplicación detenida, en segundo plano o con el proceso finalizado | Historial | F13 |

### V9. Manifiestos combinados

Copias en [`manifiestos/`](evidencias/manifiestos/).

| Elemento | Debug | Release |
|---|---|---|
| `MainActivity` | `exported="true"`, `launchMode="singleTop"`, `windowSoftInputMode="adjustResize"`, solo el filtro `MAIN`/`LAUNCHER` | Igual |
| `EnlaceExternoActivity` | `exported="true"`, `Theme.NoDisplay`, `taskAffinity=""`, `noHistory`, `excludeFromRecents`, filtro `VIEW` `veterinariaapp://pedidos` | Igual |
| `DetallePedidoActivity` | `exported="false"`, sin Intent Filter | Igual |
| `AgendaActivity` | `exported="false"`, `windowSoftInputMode="adjustResize"`, sin Intent Filter | Igual |
| Permisos | Solo `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, generado por AndroidX y ya presente en Fase 2 | Igual |
| `<queries>`, Services, Receivers y Providers propios | Ninguno | Ninguno |
| Copias de seguridad | `dataExtractionRules` y `fullBackupContent` de Fase 2, sin cambios | Igual |
| Componentes de bibliotecas | `PreviewActivity` y `ComponentActivity` (dependencias de depuración), `InitializationProvider`, `MultiInstanceInvalidationService`, `ProfileInstallReceiver` | Sin las dos Activities de depuración |

Respecto de Fase 3, el filtro del enlace pasa de `MainActivity` a `EnlaceExternoActivity` y se declara `AgendaActivity` no exportada. No se agregan permisos ni componentes de otro tipo.

## Ejecuciones exploratorias

Antes de la secuencia definitiva se realizaron compilaciones, pruebas y ensayos de los procedimientos sobre código no confirmado y tres secuencias formales que se descartaron al detectarse un defecto (commits `cb8b720`, `696f9a0` y `7e65934`; incidencias I1, I2 y I4). Sus resultados no se usan como evidencia de aceptación; cada secuencia se reinició completa sobre el commit corregido.

Para la incidencia I7 se realizaron reproducciones manuales en API 35 con el APK de `e0f795e`:

- Tarea creada desde el Intent del lanzador (`MAIN`/`LAUNCHER`, flags `0x10200000`), agenda abierta, `am kill` y nuevo inicio desde el lanzador: se restaura `AgendaActivity` sobre una única `MainActivity`.
- Tarea creada con `am start -n` sin acción, o por el enlace con la aplicación detenida, en la misma secuencia: el nuevo inicio desde el lanzador agrega una segunda `MainActivity` sobre la tarea restaurada (`[MainActivity, AgendaActivity, MainActivity]`).

La diferencia depende solo del Intent raíz de la tarea: el sistema restaura la tarea y, como el Intent del ícono no coincide con el Intent raíz, inicia una nueva `MainActivity` según su modo de lanzamiento. Se registra como limitación L8 del [diseño](diseno-agenda.md#limitaciones-conocidas). No se modificó el código productivo, porque evitarlo exige cambiar el modo de lanzamiento de `MainActivity` o su tratamiento del Intent del lanzador, lo que no forma parte del alcance autorizado.

## Incidencias

| Id | Descripción | Tratamiento |
|---|---|---|
| I1 | Secuencia sobre `cb8b720`: Lint informó 9 advertencias, una más que la línea base, de tipo `Typos` («momento» señalado como error ortográfico del inglés en `strings.xml`). | Commit `696f9a0`: `tools:locale="es"` en `strings.xml` (decisión D10). El texto no cambia. Lint vuelve a 8 advertencias. |
| I2 | En la secuencia sobre `696f9a0`, `:app:compileReleaseKotlin` y `:app:lintDebug` con `--rerun` reutilizaron resultados marcados como actualizados. | Se repitieron con `--rerun-tasks` en esa secuencia y en la definitiva. |
| I3 | `room-testing` 2.8.5 (vía `room-migration`) requiere `kotlinx-serialization` 1.8 o posterior, mientras que la configuración resuelve 1.7.3 en las pruebas instrumentadas; `MigrationTestHelper` terminaba con `AbstractMethodError`. | `MigracionRoomTest` crea la base v1 con el SQL de `1.json` y valida la v2 con Room y con `2.json`, sin `room-testing` ni cambios de versiones de dependencias. |
| I4 | Secuencia sobre `696f9a0`, pruebas instrumentadas en API 35: 78 de 79; en `AgendaActivityTest.registraUnaCitaYRechazaUnHorarioIncompatible` el aviso de rechazo quedaba fuera de la vista, en la parte superior del formulario. Al corregirlo (`2dc9ac2`), un ensayo falló porque el encabezado con «Nueva cita» no estaba compuesto tras desplazar la lista (`7e65934`). La secuencia sobre `7e65934` obtuvo 78 de 79: «Horario disponible.» no se mostraba porque el teclado, abierto de forma asíncrona con `adjustResize`, reducía la ventana. | `2dc9ac2` (producto): el aviso de rechazo se muestra junto a los botones del formulario. `7e65934` (prueba): desplazamiento hasta «Nueva cita». `e0f795e` (prueba): cierre del teclado tras escribir. `AgendaActivityTest` y `EnlaceAgendaTest` se repitieron tres veces seguidas (9 de 9 en cada una) antes de reiniciar la secuencia. |
| I5 | Emulador API 35 degradado tras sesiones largas: casos heredados de 65 a 129 s y fallos de `dequeueBuffer` en el registro del emulador. | Observación del entorno. Con un emulador recién iniciado esos casos tardaron entre 4 y 13 s. En la secuencia definitiva todos los casos se aprobaron (V4). |
| I6 | Primer intento del paso 08 (65 de 70): `am kill` no finalizó el proceso (mismo PID 14754), porque solo afecta procesos que el sistema ya considera en segundo plano; además, la pila se leyó cuando la Activity receptora aún estaba presente (F14). | Commit `84b8cc6` (procedimiento): `finalizar_proceso` repite `am kill` hasta que no queda proceso y registra el número de órdenes; `pila_estable` espera a que la pila cumpla la condición. Se agrega a F13 una segunda finalización con la agenda abierta seguida del enlace. |
| I7 | Intentos segundo (69 de 70) y tercero (69 de 71) del paso 08: tras finalizar el proceso, el inicio desde el ícono dejó la pila `[MainActivity, AgendaActivity, MainActivity]`. La tarea había sido creada por `am start -n` sin acción (preparación heredada) o por el enlace con la aplicación detenida. | Comportamiento del sistema descrito en [Ejecuciones exploratorias](#ejecuciones-exploratorias) y registrado como L8. Commits `3034c7f` y `38ef0e6` (procedimiento): la tarea se crea desde el Intent del lanzador antes de F09 y el reinicio usa ese Intent, como lo haría un usuario. No se cambió el código productivo. |
| I8 | Primer intento del paso 11 (API 37), 69 de 71. «F13 El enlace muestra el historial en MainActivity»: el sistema procesó el reenvío (`START ... MainActivity` con `LAUNCH_SINGLE_TOP` y la pila final `[MainActivity]`), pero el hilo principal de la aplicación no dibujó durante unos 22 s (`Skipped 1337 frames`, `Davey! duration=22267ms`, `SurfaceSyncGroup` sin transacción en 1000 ms y `Activity destroy timeout` de `AgendaActivity` a los 20 s), y la comprobación espera el historial 10 s. El enlace consecutivo, emitido tras el bloqueo, mostró el historial. | Ocho reproducciones aisladas en el mismo emulador, con y sin cambios previos de rotación, tema y fuente, mostraron el historial en todos los casos. En el código productivo no se encontraron llamadas bloqueantes en el hilo principal (`runBlocking`, esperas, consultas Room en el hilo principal); la exclusión mutua de la agenda es suspendible. Se clasifica como bloqueo del entorno gráfico del emulador, como I5. El paso 11 se repitió completo con un emulador recién iniciado, sin modificar la espera de la comprobación. |
| I9 | Primer intento del paso 11: «Toda aparición en Logcat proviene de uiautomator» falló. El proceso de la aplicación no registró ningún dato ficticio (0 apariciones), pero fuera de él aparecían una vez cada nombre de mascota y el correo. En Android 17, `adbd` registra cada orden de shell recibida con sus argumentos (`adbd service requested 'shell,...:input text ...'`), incluido el texto que el procedimiento escribe con `input text`; se comprobó con una orden de prueba. En API 35 `adbd` no registra esas órdenes. | Commit `585f29d` (procedimiento): las apariciones en líneas de `adbd` se informan por separado como órdenes ADB del procedimiento, igual que las de `uiautomator`, y las líneas externas con datos ficticios se conservan en `logcat-apariciones-externas.txt`. La comprobación sobre el proceso de la aplicación no cambia. Al cambiar el procedimiento se repitieron los pasos 11 (API 37) y 13 (API 35). |

Los `resultado.json` de los intentos 1 a 4 del paso 08 y del primer intento del paso 11, junto con la captura 17 de este último (Agenda visible tras el enlace, incidencia I8), se conservan en [`procedimiento-externo/ejecuciones-anteriores/`](evidencias/procedimiento-externo/ejecuciones-anteriores/); sus salidas, en los registros de Gradle correspondientes.

## Estado de los hallazgos

| Hallazgo | Estado | Fundamento |
|---|---|---|
| [H1](../hallazgos.md#h1) Ausencia de persistencia | Resuelto en Fase 2 | Las citas también se persisten en Room (G17, G18, F10). |
| [H2](../hallazgos.md#h2) Selección limitada a la Activity | Resuelto en Fase 2 para la selección | La agenda no modifica la selección comercial (U20, A21). |
| [H3](../hallazgos.md#h3) Escrituras en el hilo principal | Resuelto en Fase 2 | Las operaciones de agenda se ejecutan en `Dispatchers.IO` dentro de transacciones. |
| [H4](../hallazgos.md#h4) Grafo reemplazable en producción | Mitigado en Fase 2 | Sin cambios; las pruebas de agenda usan el mismo mecanismo. |
| [H5](../hallazgos.md#h5) Copias de seguridad no declaradas | Resuelto en Fase 2 | Reglas sin cambios; la tabla `citas` está en la misma base (V9). |
| [H6](../hallazgos.md#h6) Listas sin composición diferida | Parcialmente resuelto | La agenda usa `LazyColumn`, como el detalle; el catálogo, el carrito, los clientes y el historial de pedidos siguen en `Column`. |
| [H7](../hallazgos.md#h7) API de pruebas deprecada | Resuelto en Fase 4 | `ClinicaComposeTest` y `NavegacionSemana6Test` usan `createAndroidComposeRule` de la API v2 (commit `60e634c`); el registro `03-apk-instrumentado.txt` no contiene advertencias (V1). |
| [H8](../hallazgos.md#h8) Versiones más recientes disponibles | Pendiente sin cambios | Las mismas 8 advertencias de Lint; no se actualizaron dependencias. |
| [H9](../hallazgos.md#h9) Agenda no implementada | Resuelto en Fase 4 | Agenda con registro, consulta, reprogramación, atención y cancelación persistentes (V2 a V7). |
| [H10](../hallazgos.md#h10) Ausencia de integración continua | Pendiente | Fuera del alcance de Fase 4. |
| [H11](../hallazgos.md#h11) Directorios vacíos en la raíz | Sin cambios | Requiere revisión manual del operador. |
| [H12](../hallazgos.md#h12) Componentes exportados | Verificado | Activities propias exportadas: `MainActivity` (lanzador) y `EnlaceExternoActivity` (enlace, sin interfaz); `DetallePedidoActivity` y `AgendaActivity` no exportadas y rechazadas desde ADB (V5, V9). |

## Limitaciones de la validación

- Solo se usaron emuladores; no hubo dispositivos físicos.
- El enlace se emitió desde ADB y desde `Instrumentation`, no desde un navegador ni otra aplicación real.
- La actualización se comprobó desde la versión 1 del esquema creada por el APK de Fase 3; no existen otras versiones publicadas.
- La atención en la hora de inicio se comprobó con citas cuyo inicio llegó durante la ejecución; las transiciones de horario de `America/Santiago` se comprobaron con reglas de zona en pruebas unitarias (G26, U25), no con el reloj del dispositivo.
- No se generó ni probó un APK de release firmado; la variante release se validó por compilación de Kotlin y manifiesto combinado.
- Las ventanas estrecha y amplia y la fuente al 200 % se comprobaron con `DeviceConfigurationOverride`; las capturas cubren la orientación horizontal, el tema oscuro y la fuente al 150 % en los emuladores.
- La restauración tras la muerte del proceso se comprobó con una tarea creada desde el lanzador; con una tarea creada por otro Intent se aplica L8.

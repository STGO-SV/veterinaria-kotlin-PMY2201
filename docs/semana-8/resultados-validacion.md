# Resultados de validación

Resultados de las comprobaciones ejecutadas el 10/12/2026 sobre el commit `bf11d5a85525f62c056277754859d5153990d675`, en la rama `semana-8`, con el árbol de trabajo limpio. Las horas corresponden a Chile continental (UTC−03:00). Las ubicaciones de los artefactos se detallan en [Evidencias de Fase 1](evidencias/README.md).

## Resumen

| ID | Comprobación | Total | Aprobadas | Fallidas | Omitidas | Código de retorno | Estado |
|---|---|---:|---:|---:|---:|---:|---|
| V1 | Compilación completa | 86 tareas | 86 ejecutadas | 0 | 0 | 0 | Aprobada |
| V2 | Pruebas unitarias | 69 | 69 | 0 | 0 | 0 | Aprobada |
| V3 | Instrumentadas, Pixel 6 API 35 | 19 | 19 | 0 | 0 | 0 | Aprobada |
| V4 | Instrumentadas, Medium Phone API 37.0 | 19 | 19 | 0 | 0 | 0 | Aprobada |
| V5 | Android Lint, debug | 8 incidencias | 0 errores | — | — | 0 | Aprobada con 8 advertencias |
| V6 | Ejecución de la aplicación | 2 dispositivos | 2 | 0 | — | — | Aprobada |

Se ejecutaron 88 casos distintos (69 unitarios y 19 instrumentados) y 107 ejecuciones (69 unitarias y 38 instrumentadas).

## V1. Compilación

- Objetivo: comprobar que el código productivo, la variante debug, las pruebas unitarias, las pruebas instrumentadas y su APK compilan sin errores.
- Comandos: primera compilación incremental ([`02-assembleDebug.txt`](evidencias/registros/gradle/02-assembleDebug.txt) a [`05-compileRelease.txt`](evidencias/registros/gradle/05-compileRelease.txt)) y compilación completa con `--rerun-tasks` ([`10-fullRebuild.txt`](evidencias/registros/gradle/10-fullRebuild.txt)).
- Resultado: `BUILD SUCCESSFUL in 39s`, 86 tareas ejecutadas y ninguna recuperada desde caché. En la primera compilación, los compiladores Kotlin figuraban `UP-TO-DATE`; por ello se repitió con `--rerun-tasks`.
- Advertencias: uso de API deprecada en dos pruebas instrumentadas ([H7](hallazgos.md#h7)).
- Artefactos producidos, no versionados: `app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`.
- Limitación: para release solo se compiló `compileReleaseKotlin`; no se generó ni firmó un APK de release.

## V2. Pruebas unitarias

- Objetivo: ejecutar la totalidad de las pruebas JVM de los tres módulos.
- Comando: `./gradlew :app:testDebugUnitTest --rerun :datos:test --rerun :utilidades:test --rerun --continue` ([`06-unitTests.txt`](evidencias/registros/gradle/06-unitTests.txt)), código de retorno 0.
- Vigencia: la opción `--rerun` forzó la ejecución de las tres tareas de prueba; las marcas de los XML (12:47:38 y 12:47:39) corresponden a esta corrida.

| Módulo | Suite | Casos | Aprobadas | Fallidas | Errores | Omitidas | Duración (s) |
|---|---|---:|---:|---:|---:|---:|---:|
| `:app` | `PresentacionClinicaTest` | 19 | 19 | 0 | 0 | 0 | 0,931 |
| `:datos` | `CalculosHistoricosTest` | 12 | 12 | 0 | 0 | 0 | 0,150 |
| `:datos` | `CompraVeterinariaTest` | 13 | 13 | 0 | 0 | 0 | 0,134 |
| `:datos` | `IdentidadClienteHistoricaTest` | 1 | 1 | 0 | 0 | 0 | 0,011 |
| `:datos` | `PromocionTest` | 7 | 7 | 0 | 0 | 0 | 0,012 |
| `:datos` | `RegistroVeterinarioTest` | 6 | 6 | 0 | 0 | 0 | 0,016 |
| `:datos` | `RepositoriosClinicaTest` | 4 | 4 | 0 | 0 | 0 | 0,147 |
| `:utilidades` | `TelefonosHistoricosTest` | 3 | 3 | 0 | 0 | 0 | 0,090 |
| `:utilidades` | `ValidacionSemana3Test` | 4 | 4 | 0 | 0 | 0 | 0,012 |
| **Total** | **9 suites** | **69** | **69** | **0** | **0** | **0** | |

## V3 y V4. Pruebas instrumentadas

- Objetivo: ejecutar las 19 pruebas instrumentadas en cada entorno de referencia, por separado.
- Condiciones iniciales: un único emulador en ejecución, arranque completo (`sys.boot_completed=1`), iniciado con `-no-snapshot -read-only`.
- Comando: `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false`.

| ID | Dispositivo | Android (API) | Suite | Casos | Aprobadas | Fallidas | Omitidas | Duración (s) | Marca del XML |
|---|---|---|---|---:|---:|---:|---:|---:|---|
| V3 | `Pixel_6_API_35` | 15 (35) | `ClinicaComposeTest` | 9 | 9 | 0 | 0 | 52,345 | 12:50:04 |
| V3 | `Pixel_6_API_35` | 15 (35) | `NavegacionSemana6Test` | 10 | 10 | 0 | 0 | 21,356 | 12:50:04 |
| V4 | `Medium_Phone_API_37.0` | 17 (37) | `ClinicaComposeTest` | 9 | 9 | 0 | 0 | 89,867 | 13:03:42 |
| V4 | `Medium_Phone_API_37.0` | 17 (37) | `NavegacionSemana6Test` | 10 | 10 | 0 | 0 | 36,652 | 13:03:42 |

- Identificación del dispositivo: el registro de Gradle indica `Running tests on devices: Pixel_6_API_35(AVD) - 15` y `Medium_Phone_API_37.0(AVD) - 17`; los XML registran `device=emulator-5554`, y `device-info.pb` contiene el nombre del AVD.
- Duración total de la tarea: 95 s en API 35 y 149 s en API 37; `test-result-exit-code.txt` contiene `0` en ambos casos.
- Logcat: se conservan 19 registros por dispositivo; ninguno contiene `FATAL EXCEPTION`.

## V5. Android Lint

- Comando: `./gradlew :app:lintDebug --rerun --continue` ([`07-lint.txt`](evidencias/registros/gradle/07-lint.txt)), código de retorno 0.
- Resultado: 0 errores y 8 advertencias, todas en `gradle/libs.versions.toml`.

| Identificador | Severidad | Cantidad | Descripción | Impacto |
|---|---|---:|---|---|
| `GradleDependency` | Warning | 5 | Versiones más recientes de `lifecycle-runtime-compose`, `lifecycle-runtime-ktx`, `lifecycle-viewmodel`, `kotlin-test` y `compose-bom` | Bajo, mantenimiento |
| `NewerVersionAvailable` | Warning | 3 | Versiones más recientes de `kotlinx-coroutines-android`, `kotlinx-coroutines-core` y del plugin `org.jetbrains.kotlin.plugin.compose` | Bajo, mantenimiento |

No se agregaron supresiones, anotaciones ni baselines.

## V6. Ejecución de la aplicación

Procedimiento repetido en cada emulador:

1. `adb install -r app-debug.apk` (resultado `Success`).
2. `adb shell am start -W -n cl.duoc.veterinariaapp/.MainActivity`: estado `ok`, arranque `COLD`, `TotalTime` de 3461 ms en API 35 y 3456 ms en API 37.
3. Comprobación de `topResumedActivity` y del proceso con `pidof`.
4. Navegación con `adb shell input tap` por Productos, Carrito, Pedidos, Agenda y Clientes, con volcado de la jerarquía de interfaz tras cada pulsación. En cada sección aparecieron sus textos propios: «Catálogo de productos», «Revisar pedido», «Historial de pedidos», «En desarrollo» y «Registrar cliente».
5. El proceso conservó el mismo identificador al final del recorrido. `logcat -b crash` no contenía entradas y el proceso de la aplicación no registró mensajes de nivel error.

No se introdujeron datos en la aplicación.

## Comparación con la referencia histórica

| Indicador | Referencia histórica (Semana 7) | Fase 1 | Diferencia |
|---|---:|---:|---|
| Pruebas unitarias aprobadas | 69 | 69 | Ninguna |
| Instrumentadas API 35 | 19 | 19 | Ninguna |
| Instrumentadas API 37 | 19 | 19 | Ninguna |
| Casos distintos | 88 | 88 | Ninguna |
| Ejecuciones aprobadas | 107 | 107 | Ninguna |
| Android Lint | 0 errores, 8 advertencias | 0 errores, 8 advertencias | Mismos identificadores; las versiones sugeridas dependen de las publicaciones vigentes en cada ejecución |

Los informes históricos se conservan en [`docs/evidencias/semana-7/pruebas/`](../evidencias/semana-7/pruebas/README.md).

## Limitaciones

- No se realizó una regresión manual completa. V6 se limitó al arranque, la navegación entre secciones y la revisión de Logcat.
- No se generó un APK de release ni se inspeccionó su manifiesto combinado.
- Los registros de Gradle y del emulador se conservan como copias derivadas con rutas locales sustituidas ([detalle](evidencias/README.md#tratamiento-de-los-artefactos)).

## Artefactos no disponibles

Los siguientes registros existieron solo como salida de consola durante la sesión de auditoría y no se guardaron en archivos. No se reconstruyeron:

- Salida de los comandos Git y de inspección del entorno.
- Volcados de la jerarquía de interfaz tomados tras cada pulsación de V6 (se conservan solo los volcados iniciales de cada dispositivo).
- Extracto de Logcat de V6; solo se registró el conteo de entradas de error y de fallos.
- Archivos `test-result.pb` de las corridas instrumentadas: existen fuera del repositorio, pero no se incorporaron porque contienen rutas absolutas del equipo en formato binario y su información está en los XML.

## Dictamen

**Línea base validada.** Las comprobaciones esenciales V1 a V6 se ejecutaron sobre el commit de referencia y fueron aprobadas, con resultados separados por dispositivo. Los hallazgos [H1](hallazgos.md#h1) y [H2](hallazgos.md#h2) no invalidan la línea base, pero condicionan el diseño de las ampliaciones.

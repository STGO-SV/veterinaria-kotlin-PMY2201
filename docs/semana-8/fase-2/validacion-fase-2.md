# Validación de Fase 2

Resultados de las comprobaciones ejecutadas el 10/12/2026 sobre el commit `5085fe65f65a673b360943a6fcfae345952b0f3e`, rama `semana-8`. Las horas corresponden a Chile continental (UTC−03:00). Las ubicaciones de los artefactos se detallan en [Evidencias de Fase 2](evidencias/README.md). Los resultados de Fase 1 se conservan en [Resultados de validación](../resultados-validacion.md).

## Entorno

| Elemento | Valor |
|---|---|
| Sistema anfitrión | Windows 11, Git Bash para las invocaciones |
| Gradle | Wrapper 9.6.0; JVM de inicio 21.0.12; demonio compatible con Java 25 según `gradle/gradle-daemon-jvm.properties` ([`00-version.txt`](evidencias/registros/gradle/00-version.txt)) |
| Android Gradle Plugin | 9.5.3, Kotlin integrado 2.2.10 |
| Room y KSP | Room 2.8.5, KSP 2.3.15 |
| AVD | `Pixel_6_API_35` (Android 15, API 35) y `Medium_Phone_API_37.0` (Android 17, API 37) |
| Arranque de los emuladores | `emulator -avd <AVD> -no-snapshot -read-only -no-boot-anim -no-audio`, un emulador por vez, como `emulator-5554` |
| Procedimiento de supervivencia | Python 3 y `adb` de `platform-tools` del SDK local |

No se instalaron herramientas globales ni se actualizó el SDK. La opción `-read-only` impide que el emulador modifique la configuración persistente de los AVD; ambos emuladores se detuvieron con `adb emu kill` al terminar su corrida.

## Resumen

| ID | Comprobación | Total | Aprobadas | Fallidas | Omitidas | Código de retorno | Estado |
|---|---|---:|---:|---:|---:|---:|---|
| V1 | Compilación debug, pruebas unitarias y APK instrumentado | 3 invocaciones | 3 | 0 | 0 | 0 | Aprobada |
| V2 | Compilación Kotlin de release y manifiesto de release | 1 invocación | 1 | 0 | 0 | 0 | Aprobada |
| V3 | Pruebas unitarias | 86 | 86 | 0 | 0 | 0 | Aprobada |
| V4 | Android Lint, debug | 8 incidencias | 0 errores | — | — | 0 | Aprobada con 8 advertencias, iguales a la línea base |
| V5 | Instrumentadas, Pixel 6 API 35 | 38 | 38 | 0 | 0 | 0 | Aprobada |
| V6 | Instrumentadas, Medium Phone API 37.0 | 38 | 38 | 0 | 0 | 0 | Aprobada |
| V7 | Supervivencia al proceso, API 35 | 22 comprobaciones | 22 | 0 | 0 | 0 | Aprobada |
| V8 | Supervivencia al proceso, API 37 | 22 comprobaciones | 22 | 0 | 0 | 0 | Aprobada |
| V9 | Manifiestos combinados debug y release | 2 | 2 | 0 | — | — | Conforme |
| V10 | Integridad de evidencias | Ver [sección](#integridad-de-evidencias) | | | | | |

Se ejecutaron 124 casos distintos (86 unitarios y 38 instrumentados) y 162 ejecuciones de pruebas (86 unitarias y 76 instrumentadas). De ellos, 88 casos y 107 ejecuciones corresponden a pruebas heredadas de la línea base, y 36 casos y 55 ejecuciones a pruebas nuevas. Ninguna prueba fue omitida ni bloqueada.

## Secuencia ejecutada

Todas las invocaciones se ejecutaron desde la raíz del repositorio. El [resumen de comandos](evidencias/registros/gradle/resumen-comandos.txt) registra para cada paso el comando, el código de retorno, la duración y la hora de término.

| Paso | Comando | Código de retorno |
|---|---|---:|
| 00 | `./gradlew --version` | 0 |
| 01 | `./gradlew clean` | 0 |
| 02 | `./gradlew :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks` | 0 |
| 03 | `./gradlew :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses` | 0 |
| 04 | `./gradlew :app:assembleDebugAndroidTest` | 0 |
| 05 | `./gradlew :app:compileReleaseKotlin :app:processReleaseMainManifest` | 0 |
| 06 | `./gradlew :datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue` | 0 |
| 07 | `./gradlew :app:lintDebug --rerun` | 0 |
| 08 | `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` con API 35 | 0 |
| 09 | `python docs/semana-8/herramientas/supervivencia_proceso.py --adb <adb> --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>` con API 35 | 0 |
| 10 | Igual que 08, con API 37 | 0 |
| 11 | Igual que 09, con API 37 | 0 |

Los informes de cada dispositivo se copiaron antes de iniciar el emulador siguiente.

## V1 y V2. Compilación

- Objetivo: comprobar que el código productivo, la variante debug, las pruebas unitarias, las pruebas instrumentadas, su APK y el código Kotlin de release compilan sin errores.
- Resultado: la compilación con `--rerun-tasks` posterior a `clean` ejecutó 44 tareas en 32 s ([`02-compilacion.txt`](evidencias/registros/gradle/02-compilacion.txt)); los pasos 03 a 05 terminaron con `BUILD SUCCESSFUL`.
- Room: KSP generó `BaseDatosClinica_Impl` y `ClinicaDao_Impl`; el esquema exportado `app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/1.json` no cambió respecto del versionado.
- Advertencias del compilador: las dos advertencias de API deprecada heredadas en `ClinicaComposeTest` y `NavegacionSemana6Test` ([H7](../hallazgos.md#h7)). Las pruebas nuevas no agregan advertencias: `PersistenciaInterfazTest` usa la API v2 de `createEmptyComposeRule` (commit `5085fe6`).
- Artefactos producidos, no versionados: `app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`.
- Limitación: para release se compiló el código Kotlin y se generó el manifiesto combinado; no se generó ni firmó un APK de release.

### Commits intermedios

Antes de la secuencia formal se comprobó cada commit intermedio sobre una extracción independiente obtenida con `git archive`, con `local.properties` copiado: `a512878` ejecutó `:app:assembleDebug` y `1633b50` ejecutó `:app:testDebugUnitTest :datos:test :utilidades:test :app:assembleDebugAndroidTest`, ambos con código de retorno 0. Sus registros no se conservaron porque se ubicaban en el directorio temporal que se reinició al comenzar la secuencia formal; esta comprobación se informa sin evidencia preservada.

## V3. Pruebas unitarias

- Comando: paso 06 ([`06-pruebas-unitarias.txt`](evidencias/registros/gradle/06-pruebas-unitarias.txt)), código de retorno 0. La opción `--rerun` forzó la ejecución de las tres tareas de prueba; las marcas de los XML (18:05:28 y 18:05:29 UTC) corresponden a esta corrida.

| Módulo | Suite | Origen | Casos | Aprobadas | Fallidas | Errores | Omitidas | Duración (s) |
|---|---|---|---:|---:|---:|---:|---:|---:|
| `:app` | `PresentacionClinicaTest` | Heredada, adaptada | 19 | 19 | 0 | 0 | 0 | 0,130 |
| `:app` | `AlmacenamientoViewModelTest` | Nueva | 5 | 5 | 0 | 0 | 0 | 0,266 |
| `:app` | `MapeoPersistenciaTest` | Nueva | 4 | 4 | 0 | 0 | 0 | 0,013 |
| `:datos` | `CalculosHistoricosTest` | Heredada | 12 | 12 | 0 | 0 | 0 | 0,123 |
| `:datos` | `CompraVeterinariaTest` | Heredada | 13 | 13 | 0 | 0 | 0 | 0,140 |
| `:datos` | `IdentidadClienteHistoricaTest` | Heredada | 1 | 1 | 0 | 0 | 0 | 0,013 |
| `:datos` | `PromocionTest` | Heredada | 7 | 7 | 0 | 0 | 0 | 0,018 |
| `:datos` | `RegistroVeterinarioTest` | Heredada | 6 | 6 | 0 | 0 | 0 | 0,017 |
| `:datos` | `RepositoriosClinicaTest` | Heredada | 4 | 4 | 0 | 0 | 0 | 0,129 |
| `:datos` | `ReglasCompartidasTest` | Nueva | 6 | 6 | 0 | 0 | 0 | 0,015 |
| `:datos` | `SeleccionClienteTest` | Nueva | 2 | 2 | 0 | 0 | 0 | 0,004 |
| `:utilidades` | `TelefonosHistoricosTest` | Heredada | 3 | 3 | 0 | 0 | 0 | 0,084 |
| `:utilidades` | `ValidacionSemana3Test` | Heredada | 4 | 4 | 0 | 0 | 0 | 0,012 |
| **Total** | **13 suites** | | **86** | **86** | **0** | **0** | **0** | |

Las 69 pruebas unitarias heredadas resultan aprobadas; las 17 nuevas también.

## V4. Android Lint

- Comando: paso 07 ([`07-lint.txt`](evidencias/registros/gradle/07-lint.txt)), código de retorno 0.
- Resultado: 0 errores y 8 advertencias: cinco `GradleDependency` y tres `NewerVersionAvailable`, sobre las mismas dependencias que en la línea base ([H8](../hallazgos.md#h8)). Room y KSP no generan advertencias de versión.
- Comparación con la línea base: el XML original es idéntico byte a byte al de Fase 1 (mismo SHA-256 original, ver [Evidencias](evidencias/README.md#tratamiento-de-los-artefactos)). No hay advertencias nuevas.
- Durante el desarrollo, Lint advirtió `DataExtractionRules` cuando el manifiesto declaraba solo `dataExtractionRules`, porque con `minSdk` 23 también se requiere `fullBackupContent`. Se resolvió con [`reglas_copia_seguridad.xml`](../../../app/src/main/res/xml/reglas_copia_seguridad.xml) antes del commit `a512878`.

## V5 y V6. Pruebas instrumentadas

- Condiciones iniciales: un único emulador en ejecución, arranque completo (`sys.boot_completed=1`), iniciado con `-no-snapshot -read-only`.
- Comando: pasos 08 y 10. El registro de Gradle indica `Running tests on devices: Pixel_6_API_35(AVD) - 15` y `Medium_Phone_API_37.0(AVD) - 17`; `test-result-exit-code.txt` contiene `0` en ambos casos.

| ID | Dispositivo | Android (API) | Suite | Origen | Casos | Aprobadas | Fallidas | Omitidas | Duración (s) |
|---|---|---|---|---|---:|---:|---:|---:|---:|
| V5 | `Pixel_6_API_35` | 15 (35) | `ClinicaComposeTest` | Heredada, adaptada | 9 | 9 | 0 | 0 | 58,832 |
| V5 | `Pixel_6_API_35` | 15 (35) | `NavegacionSemana6Test` | Heredada, adaptada | 10 | 10 | 0 | 0 | 27,015 |
| V5 | `Pixel_6_API_35` | 15 (35) | `PersistenciaInterfazTest` | Nueva | 2 | 2 | 0 | 0 | 16,609 |
| V5 | `Pixel_6_API_35` | 15 (35) | `ContratoRepositoriosTest` | Nueva | 1 | 1 | 0 | 0 | 0,394 |
| V5 | `Pixel_6_API_35` | 15 (35) | `PersistenciaRoomTest` | Nueva | 16 | 16 | 0 | 0 | 1,374 |
| V6 | `Medium_Phone_API_37.0` | 17 (37) | `ClinicaComposeTest` | Heredada, adaptada | 9 | 9 | 0 | 0 | 89,143 |
| V6 | `Medium_Phone_API_37.0` | 17 (37) | `NavegacionSemana6Test` | Heredada, adaptada | 10 | 10 | 0 | 0 | 34,668 |
| V6 | `Medium_Phone_API_37.0` | 17 (37) | `PersistenciaInterfazTest` | Nueva | 2 | 2 | 0 | 0 | 23,120 |
| V6 | `Medium_Phone_API_37.0` | 17 (37) | `ContratoRepositoriosTest` | Nueva | 1 | 1 | 0 | 0 | 0,154 |
| V6 | `Medium_Phone_API_37.0` | 17 (37) | `PersistenciaRoomTest` | Nueva | 16 | 16 | 0 | 0 | 1,386 |

- Duración total de la tarea: 117 s en API 35 y 174 s en API 37.
- Los registros de Logcat de cada caso no contienen los datos ficticios de las pruebas: el código productivo no escribe en Logcat.

## Supervivencia a la finalización del proceso

### Objetivo y condiciones

Comprobar con la configuración productiva (APK debug, `veterinaria.db`, sin latencia de demostración) que los datos comerciales, el carrito y la selección de cliente sobreviven a la finalización efectiva del proceso Android, no solo a la recreación de la Activity ni a la reapertura de Room. El procedimiento está automatizado en [`supervivencia_proceso.py`](../herramientas/supervivencia_proceso.py) mediante `adb` y `uiautomator`, y registra cada comando con su código de retorno en `comandos.txt`.

Condiciones: el APK se instala con `adb install -r` y los datos de la aplicación se borran con `pm clear` solo al comienzo, para partir de un estado conocido. **No se borran datos entre la finalización y el reinicio.**

### Procedimiento

| Paso solicitado | Acción del procedimiento |
|---|---|
| 1 | `am start -W -n cl.duoc.veterinariaapp/.MainActivity` y lectura del PID con `pidof` |
| 2 y 3 | Registro de `Cliente Ficticio Fase2` (`cliente.ficticio@example.cl`) y selección en la lista |
| 4 y 5 | Incorporación de «Antiparasitario (gatos y perros)», confirmación de PED-001 y captura del historial |
| 6 | Incorporación de «Pelota con cascabel para perros» al carrito pendiente y captura |
| 7 | `input keyevent KEYCODE_HOME` y `am kill cl.duoc.veterinariaapp` (finalización de un proceso en segundo plano, como lo haría el sistema por falta de memoria) |
| 8 | `pidof` vacío y ningún proceso del paquete en `ps -A` |
| 9 y 10 | Nuevo `am start -W` y comprobación de un PID distinto |
| 11 a 15 | Lectura de la interfaz en Clientes, Pedidos y Carrito, con capturas |
| 16 | Copia de la base mediante `run-as` a un directorio temporal del anfitrión, consulta con `sqlite3` y comparación con la copia obtenida antes de la finalización |

### Resultados

| Dato | API 35 | API 37 |
|---|---|---|
| Inicio y fin | 15:08:22 a 15:11:41 | 15:15:52 a 15:19:09 |
| PID inicial | 16420 | 5088 |
| PID tras `am kill` | ninguno | ninguno |
| PID tras el reinicio | 17588 | 6393 |
| Cliente recuperado y seleccionado | Sí | Sí |
| Pedido PED-001 | Subtotal 5.900, descuento 0, IVA 1.121, total 7.021, tasa `0.19` | Idéntico |
| Existencias | Antiparasitario 9 (de 10), Pelota 15, demás sin cambios | Idéntico |
| Carrito pendiente | Pelota con cascabel para perros, 1 unidad | Idéntico |
| Productos, clientes, pedidos, líneas | 5, 1, 1, 1 (sin duplicados) | Idéntico |
| Base antes y después | Idéntica en todas las tablas consultadas | Idéntica |
| Comprobaciones | 22 aprobadas de 22 | 22 aprobadas de 22 |

Evidencias: [`supervivencia/pixel-6-api-35/`](evidencias/supervivencia/pixel-6-api-35/) y [`supervivencia/medium-phone-api-37/`](evidencias/supervivencia/medium-phone-api-37/), con `resultado.json`, `comandos.txt` y cinco capturas por dispositivo verificadas visualmente.

### Reproducción

Con un único emulador iniciado y el APK debug generado:

```powershell
python docs/semana-8/herramientas/supervivencia_proceso.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

Si `adb` no está en `PATH`, se indica con `--adb`. El procedimiento termina con código 0 solo si todas las comprobaciones resultan aprobadas.

### Limitaciones

- `am kill` finaliza el proceso en segundo plano de forma equivalente a una finalización por el sistema; no se probó `am force-stop`, que además detiene componentes, ni un reinicio del dispositivo.
- La verificación se ejecutó sobre la variante debug, necesaria para `run-as`; la variante release comparte el código y el manifiesto de la aplicación, salvo las actividades de herramientas de depuración.
- La automatización depende de textos visibles de la interfaz; un cambio de textos requiere actualizar el procedimiento.

## V9. Manifiestos combinados

| Elemento | Debug | Release |
|---|---|---|
| `android:allowBackup` | `false` | `false` |
| `android:dataExtractionRules` | `@xml/reglas_extraccion_datos` | `@xml/reglas_extraccion_datos` |
| `android:fullBackupContent` | `@xml/reglas_copia_seguridad` | `@xml/reglas_copia_seguridad` |
| Permisos | Solo `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` de AndroidX, igual que en la línea base | Igual |
| `MainActivity` | Exportada, requerida por `MAIN`/`LAUNCHER` | Igual |
| `PreviewActivity`, `ComponentActivity` de AndroidX | Exportadas por dependencias de depuración y pruebas | Ausentes |
| `InitializationProvider` | No exportado | Igual |
| `ProfileInstallReceiver` | Exportado, protegido por `android.permission.DUMP` | Igual |
| `androidx.room.MultiInstanceInvalidationService` | Nuevo, aportado por Room, no exportado | Igual |

El servicio de Room solo se utiliza si se activa la invalidación entre procesos (`enableMultiInstanceInvalidation`), que la aplicación no usa. No se agregaron permisos, Content Providers, Broadcast Receivers, Services propios ni componentes exportados. Con la variante release se completa la verificación recomendada en [H12](../hallazgos.md#h12).

## Integridad de evidencias

El [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) contiene las rutas relativas de todos los artefactos del directorio de evidencias, salvo su índice y el propio manifiesto. Se verificó en el árbol de trabajo y sobre una extracción independiente del commit documental obtenida con `git archive`. El resultado se informa en el [README de Fase 2](README.md#integridad).

## Incidencias

| ID | Incidencia | Tratamiento |
|---|---|---|
| I1 | La primera secuencia formal, sobre `b2294bf`, falló en `:app:kspDebugKotlin` con `Number of loaded files in snapshots differs` al usar `--rerun-tasks` sobre un directorio `build/` con estado incremental de KSP previo. Fallaron los pasos que dependían de esa tarea. | Tras `./gradlew clean`, la misma compilación con `--rerun-tasks` terminó correctamente. La secuencia formal se repitió desde el principio con un paso de limpieza. Los registros se conservan en [`incidencia-ksp/`](evidencias/registros/gradle/incidencia-ksp/). No afecta al código. |
| I2 | La segunda secuencia formal, sobre `b2294bf`, mostró una advertencia de API deprecada nueva en `PersistenciaInterfazTest`. | Se reemplazó por la API v2 en el commit `5085fe6`, se ejecutó la suite en API 35 y se repitió la secuencia formal completa sobre ese commit. Los registros de esa segunda secuencia no se incorporaron porque corresponden a un estado superado. |
| I3 | Durante el ajuste del procedimiento de supervivencia, ensayos preliminares fallaron al seleccionar el cliente porque el texto del campo Nombre coincidía con la fila de la lista y el teclado en pantalla interceptaba gestos. | Se ajustó el procedimiento para ocultar el teclado y excluir campos editables. Los ensayos preliminares no constituyen evidencia y no se conservaron. |
| I4 | La primera ejecución exploratoria en API 35, antes de los commits, detectó un fallo en `PersistenciaInterfazTest` porque dos productos mostraban «Existencias disponibles: 6». | Se corrigió la aserción para contar exactamente dos nodos antes del commit `b2294bf`. |

## Estado de los hallazgos

| Hallazgo | Estado | Fundamento |
|---|---|---|
| [H1](../hallazgos.md#h1) Ausencia de persistencia | Resuelto | Room productivo; V7 y V8. |
| [H2](../hallazgos.md#h2) Selección limitada a la Activity | Resuelto para la selección de cliente | Tabla `sesion` compartida por el grafo de aplicación. El borrador de los formularios continúa en el ViewModel, como estado de formulario. |
| [H3](../hallazgos.md#h3) Escrituras en el hilo principal | Resuelto | Las operaciones del repositorio se ejecutan en `Dispatchers.IO`; `AlmacenamientoViewModelTest`. |
| [H4](../hallazgos.md#h4) Grafo reemplazable en producción | Mitigado | El grafo productivo se crea de forma diferida y no se reemplaza; el reemplazo solo se usa en pruebas y está marcado con `@VisibleForTesting`. La propiedad sigue siendo modificable. |
| [H5](../hallazgos.md#h5) Copias de seguridad no declaradas | Resuelto | V9. |
| [H6](../hallazgos.md#h6) Listas sin composición diferida | Pendiente | Fuera del alcance de Fase 2. |
| [H7](../hallazgos.md#h7) API de pruebas deprecada | Pendiente sin cambios | Las dos advertencias heredadas se mantienen; las pruebas nuevas no agregan advertencias. |
| [H8](../hallazgos.md#h8) Versiones más recientes disponibles | Pendiente sin cambios | Las mismas 8 advertencias; no se actualizaron dependencias existentes. |
| [H9](../hallazgos.md#h9) Agenda no implementada | Fuera de alcance | No autorizado en Fase 2. |
| [H10](../hallazgos.md#h10) Ausencia de integración continua | Pendiente | Fuera del alcance de Fase 2. |
| [H11](../hallazgos.md#h11) Directorios vacíos en la raíz | Sin cambios | Requiere revisión manual del operador. |
| [H12](../hallazgos.md#h12) Componentes exportados | Verificado | Manifiesto de release revisado en V9. |

## Riesgos y limitaciones

- La base de datos local no está cifrada. Su protección depende del almacenamiento privado de la aplicación y del aislamiento del sistema; en un dispositivo con acceso de superusuario, o mediante `run-as` en la variante debug, el archivo es legible. Ver [Diseño de la persistencia](diseno-persistencia.md#política-de-copias-de-seguridad-y-protección).
- Los datos en memoria de versiones anteriores de la aplicación no se migran: la base comienza con el catálogo inicial.
- El esquema está en la versión 1. Una modificación futura requerirá una migración explícita, porque no se habilitó la migración destructiva.
- La marca `@Promocionable` depende de la clase del producto y no se persiste; la configuración productiva no define promociones, como en la línea base. Ver [Limitaciones conocidas](diseno-persistencia.md#limitaciones-conocidas).
- Las pruebas instrumentadas y la supervivencia se ejecutaron en emuladores x86_64; no se verificó un dispositivo físico.
- No se generó ni firmó un APK de release.

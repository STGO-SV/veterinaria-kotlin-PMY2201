# Semana 8, Fase 4: Agenda veterinaria y gestión persistente de citas

Este directorio documenta la incorporación de una agenda veterinaria en una Activity propia, `AgendaActivity`, con registro, consulta, reprogramación, atención y cancelación de citas persistidas en Room, reglas de disponibilidad para una sola capacidad de atención y una migración del esquema de la versión 1 a la 2 que conserva los datos comerciales. La fase corrige además la apertura del historial mediante `veterinariaapp://pedidos` cuando otra Activity propia está visible (limitación L1 de Fase 3) y resuelve el hallazgo H7. No agrega Services, Broadcast Receivers, Content Providers, notificaciones, `AlarmManager`, WorkManager, sincronización remota ni autenticación; solo deja documentados los puntos de consulta para recordatorios futuros.

## Referencias Git

| Elemento | Valor |
|---|---|
| Rama | `semana-8`, solo local; no se publicó |
| Commit de partida | `66a6ddfa1ad157b3131debf23bae8ac47f968a85` (documentación de Fase 3), árbol `f6767b17d2b6ebeebe7957044be94d9d528cb2fa` |
| Commit productivo validado | `e0f795e262c6bd7e0f72bb0a91d42dab5dc3515f`, árbol `6b6e4988e5d8649901176e82f07380651860d58a` |
| Procedimientos ADB validados | `585f29d00fd78176046b9b1e3cb8656ee40b81f4`, árbol `de9acbd110aecda63bdfb2b6e07f00359cb27fa7` (solo cambia `herramientas/` respecto de `e0f795e`) |
| Documentación y evidencias | Commit posterior, que solo agrega este directorio y actualiza los índices |

| Commit | Contenido |
|---|---|
| `60e634c` | Reglas de pruebas Compose de `ClinicaComposeTest` y `NavegacionSemana6Test` en la API v2 (H7) |
| `08db72d` | Dominio y reglas de la agenda en `:datos` (`Cita`, `ReglasAgenda`, contratos `ConsultaAgenda` y `RepositorioAgenda`, implementación en memoria) y sus pruebas unitarias |
| `56554d5` | Entidad y consultas Room de citas, migración 1 → 2, esquema `2.json` y repositorio persistente transaccional |
| `e04f754` | `AgendaActivity`, `AgendaViewModel`, `PantallaAgenda`, acceso desde la sección Agenda, receptor `EnlaceExternoActivity` para el enlace y adaptación justificada de pruebas heredadas |
| `cb8b720` | Pruebas unitarias, instrumentadas, de migración y de integración nuevas; procedimientos [`validacion_fase4.py`](../herramientas/validacion_fase4.py) y [`actualizacion_fase4.py`](../herramientas/actualizacion_fase4.py) |
| `696f9a0` | `tools:locale="es"` en los recursos de texto (Lint) |
| `2dc9ac2` | Aviso de rechazo del formulario junto a sus botones |
| `7e65934`, `e0f795e` | Estabilidad de `AgendaActivityTest` (desplazamiento hasta «Nueva cita» y cierre del teclado) |
| `84b8cc6`, `3034c7f`, `38ef0e6` | Procedimientos ADB: finalización efectiva del proceso, lectura estable de la pila y tarea creada desde el lanzador |
| `585f29d` | Procedimiento ADB: atribución a las órdenes ADB de los textos que `adbd` registra en Logcat en Android 17 |

## Resultado

| Comprobación | Resultado |
|---|---|
| Compilación debug, pruebas, APK instrumentado y Kotlin de release | Código de retorno 0 en todas las invocaciones; sin advertencias del compilador (las dos de H7 se eliminaron) |
| Pruebas unitarias | 130 aprobadas de 130, en 19 suites (106 heredadas y 24 nuevas) |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 79 aprobadas de 79 (56 heredadas y 23 nuevas) |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 79 aprobadas de 79 |
| Procedimiento externo de agenda (F01 a F15) | 71 aprobadas de 71 en Pixel 6 API 35 y 71 de 71 en Medium Phone API 37.0 |
| Actualización real sobre una instalación de Fase 3 | 26 aprobadas de 26 en cada dispositivo; esquema 1 → 2 sin desinstalar ni borrar datos |
| Android Lint, debug | 0 errores, 8 advertencias, idénticas a la línea base |
| Manifiestos combinados | Activities propias exportadas: `MainActivity` (lanzador) y `EnlaceExternoActivity` (enlace, sin interfaz); `AgendaActivity` y `DetallePedidoActivity` no exportadas; sin permisos, `<queries>`, Services, Receivers ni Providers propios nuevos |

En total, 306 casos o comprobaciones distintos (130 unitarios, 79 instrumentados, 71 del procedimiento externo y 26 de la actualización) y 482 ejecuciones en la secuencia definitiva (130 + 79 × 2 + 71 × 2 + 26 × 2), todas aprobadas. El primer intento del procedimiento externo en API 37 obtuvo 69 de 71 por un bloqueo gráfico del emulador y por el registro de órdenes de `adbd`; se corrigió el procedimiento y se repitió en ambos dispositivos. El detalle, las incidencias (I1 a I9) y las limitaciones están en [Validación de Fase 4](validacion-fase-4.md).

**Dictamen: Fase 4 implementada y validada.** Todas las comprobaciones de la secuencia formal se aprobaron en ambos emuladores. Las limitaciones de la validación (solo emuladores, enlace emitido desde ADB, sin APK de release firmado) y la limitación L8 se describen en los documentos enlazados.

## Documentos

| Documento | Contenido |
|---|---|
| [Diseño de la agenda](diseno-agenda.md) | Contexto, arquitectura, modelo de dominio, ciclo de vida de las citas, reglas de negocio, representación temporal, esquema Room y diagrama de entidades, migración, contratos, concurrencia, `AgendaActivity`, corrección de L1, componentes exportados, preparación para notificaciones, decisiones, seguridad y limitaciones. |
| [Inventario de pruebas](pruebas-fase-4.md) | Adaptaciones de pruebas heredadas, pruebas unitarias e instrumentadas nuevas (G01 a G26, U19 a U26, A21 a A34) y procedimientos ADB (F01 a F15 y actualización). |
| [Validación](validacion-fase-4.md) | Commits validados, entorno, secuencia formal, resultados por dispositivo, migración, manifiestos, ejecuciones exploratorias, incidencias, estado de los hallazgos y limitaciones. |
| [Trazabilidad](trazabilidad-fase-4.md) | Requerimientos F4-R01 a F4-R24, criterios, implementación, pruebas, evidencias y commits. |
| [Evidencias](evidencias/README.md) | Artefactos preservados, procedencia, tratamiento, capturas y manifiesto SHA-256. |
| [Procedimiento externo de agenda](../herramientas/validacion_fase4.py) | Automatización ADB de la agenda, del enlace externo y del ciclo de vida. |
| [Procedimiento de actualización](../herramientas/actualizacion_fase4.py) | Actualización con `adb install -r` sobre la instalación de Fase 3. |
| [Políticas de documentación](../../politicas-documentacion.md) | Criterios permanentes aplicados a esta documentación. |

## Reproducción

Requisitos: los indicados en el [entorno verificado de Fase 1](../entorno.md) (JDK compatible con Java 25 para el demonio de Gradle, SDK con la plataforma API 37 y los AVD de referencia) y Python 3 para los procedimientos ADB. Desde la raíz del repositorio, en PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks
.\gradlew.bat :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses --rerun-tasks
.\gradlew.bat :app:assembleDebugAndroidTest --rerun-tasks
.\gradlew.bat :app:compileReleaseKotlin :app:processReleaseMainManifest --rerun-tasks
.\gradlew.bat :datos:test --rerun :utilidades:test --rerun :app:testDebugUnitTest --rerun --continue
.\gradlew.bat :app:lintDebug --rerun-tasks
```

Con un único emulador iniciado (`emulator -avd Pixel_6_API_35 -no-snapshot -read-only`, y luego `Medium_Phone_API_37.0`), en la zona horaria `America/Santiago`, para cada uno:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
python docs/semana-8/herramientas/validacion_fase4.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

Para la comprobación de actualización se necesita un APK de Fase 3. Puede generarse sin modificar el árbol de trabajo a partir de una extracción independiente:

```powershell
git archive --format=zip -o fase3.zip 417324b
```

Se descomprime en un directorio aparte, se copia `local.properties` y se ejecuta `.\gradlew.bat :app:assembleDebug` en ese directorio. Luego:

```powershell
python docs/semana-8/herramientas/actualizacion_fase4.py --serial emulator-5554 --apk-anterior <apk-fase-3> --apk-nuevo app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

Ambos procedimientos borran los datos de la aplicación en el emulador (`pm clear`), registran datos ficticios y modifican temporalmente la rotación, el modo nocturno y la escala de fuente, que restablecen al terminar. El de actualización instala primero la versión de Fase 3 y luego actualiza con `adb install -r`. Si `adb` no está en el `PATH`, debe indicarse con `--adb`. Los informes de `app/build/outputs/androidTest-results/connected/debug/` deben copiarse antes de ejecutar las pruebas en el siguiente emulador. Las citas de los procedimientos se planifican a partir de la hora del emulador, y la atención de una cita espera, si es necesario, a que llegue su hora de inicio.

## Integridad

El [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) de las evidencias se verificó en el árbol de trabajo y sobre una extracción independiente del commit documental obtenida con `git archive`, sin diferencias. El procedimiento de verificación se describe en [Evidencias](evidencias/README.md#verificación-del-manifiesto).

## Actualización posterior

La limitación L8 registrada en esta fase se diagnosticó y corrigió en [Fase 4B](../fase-4b/README.md) (commit productivo `4d8b6da`). Los documentos, resultados y evidencias de este directorio corresponden al commit `e0f795e` y se conservan sin cambios como registro histórico.

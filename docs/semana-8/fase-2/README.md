# Semana 8, Fase 2: persistencia local y estado compartido

Este directorio documenta la incorporación de Room como almacenamiento productivo de VeterinariaApp, la ejecución transaccional de las operaciones comerciales y el traslado de la selección de cliente a un estado compartido y persistente. La fase no agrega Activities, Services, Content Providers, Broadcast Receivers, notificaciones, enlaces profundos, sincronización remota ni autenticación, y no cambia el diseño de la interfaz.

## Referencias Git

| Elemento | Valor |
|---|---|
| Rama | `semana-8`, solo local; no se publicó |
| Commit de partida | `bcd504dd92bff50176b2be3aaf0d5e3f8e4000b5` (documentación de Fase 1) |
| Commit productivo de referencia de Fase 1 | `bf11d5a85525f62c056277754859d5153990d675` |
| Commit validado | `5085fe65f65a673b360943a6fcfae345952b0f3e`, árbol `0f25c32e24945817a2d4d9a78680644130dd8011` |
| Documentación y evidencias | Commit posterior al validado, que solo agrega documentos, evidencias y el procedimiento de supervivencia |

| Commit | Contenido |
|---|---|
| `a512878` | Infraestructura Room: dependencias, entidades, DAO, base de datos, esquema exportado y política de copias de seguridad |
| `1633b50` | Repositorio persistente, operaciones transaccionales, reglas compartidas, estado compartido, ViewModels fuera del hilo principal y adaptación de pruebas heredadas |
| `b2294bf` | Pruebas nuevas unitarias, de integración con Room y de interfaz |
| `5085fe6` | API v2 de reglas Compose en la prueba nueva de interfaz |

## Resultado

| Comprobación | Resultado |
|---|---|
| Compilación debug, pruebas, APK instrumentado y Kotlin de release | Código de retorno 0 en todas las invocaciones |
| Pruebas unitarias | 86 aprobadas de 86, en 13 suites (69 heredadas y 17 nuevas) |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 38 aprobadas de 38 (19 heredadas y 19 nuevas) |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 38 aprobadas de 38 |
| Supervivencia a la finalización del proceso | 22 comprobaciones aprobadas de 22 en API 35 y en API 37 |
| Android Lint, debug | 0 errores, 8 advertencias, idénticas a la línea base |
| Manifiestos combinados | Sin permisos ni componentes exportados nuevos; copias de seguridad deshabilitadas |

En total, 124 casos distintos y 162 ejecuciones aprobadas, sin omisiones ni bloqueos. El detalle, las incidencias y las limitaciones están en [Validación de Fase 2](validacion-fase-2.md).

**Dictamen: Fase 2 implementada y validada.** Todas las comprobaciones esenciales se ejecutaron y resultaron aprobadas. Las limitaciones registradas (base local sin cifrado, ausencia de APK de release firmado, verificación solo en emuladores y hallazgos H6 a H11 fuera del alcance) no impiden los criterios de aceptación de la fase.

## Documentos

| Documento | Contenido |
|---|---|
| [Diseño de la persistencia](diseno-persistencia.md) | Contexto, decisiones, arquitectura, flujos, transacciones, concurrencia, estado compartido, inicialización, copias de seguridad, ciclo de vida y limitaciones. |
| [Esquema de base de datos](esquema-base-datos.md) | Diagrama de entidades y relaciones, tablas, identidad, precisión monetaria e inmutabilidad histórica. |
| [Inventario de pruebas](pruebas-fase-2.md) | Pruebas heredadas, adaptaciones con su equivalencia y pruebas nuevas, incluidos los casos P01 a P18. |
| [Validación](validacion-fase-2.md) | Comandos, resultados por dispositivo, supervivencia al proceso, Lint, manifiestos, incidencias, hallazgos y riesgos. |
| [Trazabilidad](trazabilidad-fase-2.md) | Requerimientos, criterios, implementación, pruebas, evidencias y commits. |
| [Evidencias](evidencias/README.md) | Artefactos preservados, procedencia, tratamiento y manifiesto SHA-256. |
| [Procedimiento de supervivencia](../herramientas/supervivencia_proceso.py) | Automatización ADB de la comprobación de extremo a extremo. |
| [Políticas de documentación](../../politicas-documentacion.md) | Criterios permanentes aplicados a esta documentación. |

## Reproducción

Requisitos: los indicados en el [entorno verificado de Fase 1](../entorno.md) (JDK compatible con Java 25 para el demonio de Gradle, SDK con la plataforma API 37 y los AVD de referencia) y Python 3 para el procedimiento de supervivencia. Desde la raíz del repositorio, en PowerShell:

```powershell
.\gradlew.bat clean
.\gradlew.bat :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks
.\gradlew.bat :app:assembleDebugAndroidTest :app:compileReleaseKotlin
.\gradlew.bat :datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue
.\gradlew.bat :app:lintDebug --rerun
```

Con un único emulador iniciado (`emulator -avd Pixel_6_API_35 -no-snapshot -read-only`, y luego `Medium_Phone_API_37.0`), para cada uno:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
python docs/semana-8/herramientas/supervivencia_proceso.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

Los informes de `app/build/outputs/androidTest-results/connected/debug/` deben copiarse antes de ejecutar las pruebas en el siguiente emulador. Si una compilación con `--rerun-tasks` falla en `kspDebugKotlin` con `Number of loaded files in snapshots differs`, debe ejecutarse antes `clean` (incidencia I1 de la [validación](validacion-fase-2.md#incidencias)).

## Integridad

El [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) de las evidencias se verificó en el árbol de trabajo y sobre una extracción independiente del commit documental obtenida con `git archive`, sin diferencias. El procedimiento de verificación se describe en [Evidencias](evidencias/README.md#verificación-del-manifiesto).

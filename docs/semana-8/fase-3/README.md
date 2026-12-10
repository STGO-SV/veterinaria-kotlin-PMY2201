# Semana 8, Fase 3: Activities, Intents e integración con aplicaciones externas

Este directorio documenta la incorporación de una Activity independiente para el detalle de los pedidos confirmados, la navegación explícita desde el historial, el intercambio de un resumen del pedido mediante un Intent implícito y la apertura del historial desde otras aplicaciones mediante el enlace `veterinariaapp://pedidos`, con validación estricta de las entradas externas. La fase no agrega Services, Broadcast Receivers, Content Providers, notificaciones, WorkManager, agenda, sincronización remota ni autenticación, y no cambia el esquema de Room.

## Referencias Git

| Elemento | Valor |
|---|---|
| Rama | `semana-8`, solo local; no se publicó |
| Commit de partida | `e9f9bb0c670b90794ef1b88c6ab06e1aec03d0cf` (documentación de Fase 2), árbol `7fe89ef6ca67671643e7ad24646db4eea61d9bf7` |
| Commit validado | `417324bd7102f195d18dca1bf1fcc7ecc51a893c`, árbol `81a2fe27cff091f1cb61974d9d6919bd53246d91` |
| Documentación y evidencias | Commit posterior al validado, que solo agrega documentos, evidencias y reglas de `.gitattributes` |

| Commit | Contenido |
|---|---|
| `ed8ba1a` | Consulta de pedidos confirmados por identificador (`RepositorioPedidos`, `numeroDePedido`, consultas Room, tasa histórica en el dominio) y documentación de la unidad monetaria |
| `9b5cf55` | `DetallePedidoActivity` y su ViewModel, Intent explícito, Intent implícito de compartir, Intent Filter con validación y aviso, `singleTop` |
| `417324b` | Pruebas unitarias e instrumentadas nuevas y procedimiento externo [`validacion_fase3.py`](../herramientas/validacion_fase3.py) |

## Resultado

| Comprobación | Resultado |
|---|---|
| Compilación debug, pruebas, APK instrumentado y Kotlin de release | Código de retorno 0 en todas las invocaciones; sin advertencias nuevas del compilador |
| Pruebas unitarias | 106 aprobadas de 106, en 17 suites (86 heredadas y 20 nuevas) |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 56 aprobadas de 56 (38 heredadas y 18 nuevas) |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 56 aprobadas de 56 |
| Procedimiento externo (enlace, entradas no autorizadas, Activity no exportada, selector real, recreación, muerte del proceso, ausencia de mutaciones) | 62 comprobaciones aprobadas de 62 en API 35 y en API 37 |
| Android Lint, debug | 0 errores, 8 advertencias, idénticas a la línea base |
| Manifiestos combinados | Única Activity propia exportada: `MainActivity`; `DetallePedidoActivity` no exportada; sin permisos ni `<queries>` nuevos |

En total, 224 casos o comprobaciones distintos (106 unitarios, 56 instrumentados y 62 comprobaciones del procedimiento externo) y 342 resultados aprobados (106 ejecuciones unitarias, 112 instrumentadas y 124 comprobaciones externas en los dos dispositivos), sin fallos, omisiones ni bloqueos. Las pruebas heredadas no se modificaron. El detalle, las incidencias y las limitaciones están en [Validación de Fase 3](validacion-fase-3.md).

**Dictamen: Fase 3 implementada y validada.** Todas las comprobaciones esenciales se ejecutaron y resultaron aprobadas en ambos dispositivos. Las limitaciones registradas (L1 a L6 del [diseño](diseno-actividades-intents.md#limitaciones-conocidas): enlace con el detalle en la cima, esquema no exclusivo, validación solo en emuladores y sin aplicación de destino real, entre otras) y los hallazgos pendientes H6 (parcial), H7, H8 y H10 no impiden los criterios de aceptación de la fase.

## Documentos

| Documento | Contenido |
|---|---|
| [Diseño de Activities e Intents](diseno-actividades-intents.md) | Contexto, arquitectura, componentes, ciclo de vida, contratos de los Intents, formato compartido, Intent Filter, validación de entradas, componentes exportados, decisiones, seguridad y limitaciones. |
| [Inventario de pruebas](pruebas-fase-3.md) | Pruebas unitarias e instrumentadas nuevas (A01 a A20), procedimiento externo (E01 a E12) y correspondencia con el procedimiento de 18 pasos. |
| [Validación](validacion-fase-3.md) | Entorno, comandos, resultados por dispositivo, manifiestos, incidencias, reconciliación de H7, estado de los hallazgos y limitaciones. |
| [Trazabilidad](trazabilidad-fase-3.md) | Requerimientos F3-R01 a F3-R19, criterios, implementación, pruebas, evidencias y commits. |
| [Evidencias](evidencias/README.md) | Artefactos preservados, procedencia, tratamiento, capturas y manifiesto SHA-256. |
| [Procedimiento externo](../herramientas/validacion_fase3.py) | Automatización ADB de las comprobaciones externas y de ciclo de vida. |
| [Políticas de documentación](../../politicas-documentacion.md) | Criterios permanentes aplicados a esta documentación. |

## Reproducción

Requisitos: los indicados en el [entorno verificado de Fase 1](../entorno.md) (JDK compatible con Java 25 para el demonio de Gradle, SDK con la plataforma API 37 y los AVD de referencia) y Python 3 para el procedimiento externo. Desde la raíz del repositorio, en PowerShell:

```powershell
.\gradlew.bat clean
.\gradlew.bat :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks
.\gradlew.bat :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses
.\gradlew.bat :app:assembleDebugAndroidTest
.\gradlew.bat :app:compileReleaseKotlin :app:processReleaseMainManifest
.\gradlew.bat :datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue
.\gradlew.bat :app:lintDebug --rerun
```

Con un único emulador iniciado (`emulator -avd Pixel_6_API_35 -no-snapshot -read-only`, y luego `Medium_Phone_API_37.0`), para cada uno:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
python docs/semana-8/herramientas/validacion_fase3.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

El procedimiento externo borra los datos de la aplicación en el emulador (`pm clear`) y modifica temporalmente la rotación, el modo nocturno y la escala de fuente, que restablece al terminar. Si `adb` no está en el `PATH`, debe indicarse con `--adb`. Los informes de `app/build/outputs/androidTest-results/connected/debug/` deben copiarse antes de ejecutar las pruebas en el siguiente emulador.

Para comprobar manualmente el enlace con la aplicación instalada:

```powershell
adb shell am start -W -a android.intent.action.VIEW -d veterinariaapp://pedidos
```

## Integridad

El [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) de las evidencias se verificó en el árbol de trabajo y sobre una extracción independiente del commit documental obtenida con `git archive`, sin diferencias. El procedimiento de verificación se describe en [Evidencias](evidencias/README.md#verificación-del-manifiesto).

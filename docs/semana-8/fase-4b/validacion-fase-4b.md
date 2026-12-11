# Validación de Fase 4B

Resultados de las comprobaciones formales del 11/12/2026 (hora de Chile continental, UTC−03:00), rama `semana-8`. Los artefactos están en [`evidencias/`](evidencias/README.md). El inventario de pruebas y procedimientos se describe en [Inventario de pruebas](pruebas-fase-4b.md).

## Commits validados

| Elemento | Commit | Árbol |
|---|---|---|
| Código productivo (corrección de L8) | `4d8b6dad8520e8b41c945645bf7fc8df4fc340e4` | `3e1c306157a2381a69da22d4a269a6d5b3e0f1bf` |
| Pruebas instrumentadas nuevas (A35 a A38) | `40f2efa31557a291c69ee2903e30a4ceb91fd508` | `b9f2bbb6b3f2283b5d8e28f439586fea6b5d55be` |
| Procedimiento de navegación validado (`navegacion_fase4b.py`) | `5a5766c0b061d2f39aa42ade6e1eac657b25fd9a` | `c3c75c2104ef8499b5696f9f23993abe5e11da0e` |

Los commits `b05ddad`, `68f8273` y `5a5766c`, posteriores a `40f2efa`, solo agregan o modifican [`navegacion_fase4b.py`](../herramientas/navegacion_fase4b.py): `git diff --stat 40f2efa 5a5766c` no muestra otros archivos. Por tanto, el código productivo, las pruebas y la configuración Gradle son los mismos en todos los pasos.

| Pasos | HEAD al ejecutar |
|---|---|
| 00 a 07 | `b05ddad` |
| 10 (procedimiento de Fase 4, API 35) | `68f8273` |
| 08, 09, 11 a 14 | `5a5766c` |

`validacion_fase4.py` no cambia entre `68f8273` y `5a5766c`, de modo que el paso 10 es equivalente a una ejecución con `5a5766c`.

Los APK utilizados son los siguientes:

- **APK corregido:** usado en los pasos 07, 09, 10, 11, 13 y 14. Es el APK debug compilado en el paso 01 desde el código de `4d8b6da`, con SHA-256 `8708bffe159eb943394435aac8f98e5ad35a0ae06b87c436057e8d84c0fb60c6`.
- **APK de partida:** usado en los pasos 08 y 12. Se compiló desde el código de Fase 4 (`82fbe81`, cuyo código productivo es el de `e0f795e`). Su SHA-256, `bf2d727825f27de5547313706395db28774a56ee48fe91dcf8d52b7edf21c9eb`, es idéntico al del APK validado en Fase 4.

Ninguno de los dos APK se incorpora al repositorio. Durante toda la secuencia los únicos archivos no confirmados eran los documentos de `docs/semana-8/fase-4b/`, que no intervienen en la compilación ni en los procedimientos.

## Entorno

El entorno es el de [Validación de Fase 4](../fase-4/validacion-fase-4.md#entorno), sin cambios de herramientas, SDK ni AVD:

- Gradle 9.6.0 (Wrapper), AGP 9.5.3, Kotlin 2.2.10, Room 2.8.5; compileSdk y targetSdk 37, minSdk 23.
- `Pixel_6_API_35`: Android 15, API 35.
- `Medium_Phone_API_37.0`: Android 17, API 37, `google/sdk_gphone64_x86_64/emu64xa:17/CE2A.260420.051.A2/16418371:user/release-keys`.
- Zona horaria `America/Santiago`.
- Emuladores iniciados con `emulator -avd <AVD> -no-snapshot -read-only -no-boot-anim -no-audio`, uno a la vez, como `emulator-5554`, y detenidos con `adb emu kill`.

Sesiones de emulador:

| Sesión | Uso |
|---|---|
| API 35, sesión 1 | Diagnóstico, pruebas instrumentadas sin la corrección y comprobación exploratoria de L9, antes de la secuencia formal |
| API 35, sesión 2 | Paso 07 y los intentos 1 y 2 de los pasos 08 a 10 |
| API 35, sesión 3 | Intentos 3 y 4 |
| API 35, sesión 4 | Intento 5 del paso 09 |
| API 37, sesión 1 | Pasos 11 a 14, sin reinicios |

## Secuencia formal

| Paso | Comando | Código de retorno | Duración | Comprobación |
|---|---|---|---|---|
| 00 | `./gradlew --version` | 0 | 1 s | V0 |
| 01 | `./gradlew :app:assembleDebug :datos:assemble :utilidades:assemble --rerun-tasks` | 0 | 39 s | V1 |
| 02 | `./gradlew :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses --rerun-tasks` | 0 | 19 s | V1 |
| 03 | `./gradlew :app:assembleDebugAndroidTest --rerun-tasks` | 0 | 18 s | V1 |
| 04 | `./gradlew :app:compileReleaseKotlin :app:processReleaseMainManifest --rerun-tasks` | 0 | 10 s | V1, V7 |
| 05 | `./gradlew :datos:test --rerun :utilidades:test --rerun :app:testDebugUnitTest --rerun --continue` | 0 | 4 s | V2 |
| 06 | `./gradlew :app:lintDebug --rerun-tasks` | 0 | 45 s | V3 |
| 07 | `./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` con API 35 | 0 | 209 s | V4 |
| 08 | `python docs/semana-8/herramientas/navegacion_fase4b.py --adb <adb> --serial emulator-5554 --apk <apk-de-partida> --salida <directorio>` con API 35 | 1 (esperado) | 1764 s | V5 |
| 09 | Igual que el paso 08, con el APK corregido | 0 | 1600 s | V5 |
| 10 | `python docs/semana-8/herramientas/validacion_fase4.py --adb <adb> --serial emulator-5554 --apk <apk> --salida <directorio>` con API 35 | 0 | 890 s | V6 |
| 11 | Paso 07 con API 37 | 0 | 315 s | V4 |
| 12 | Paso 08 con API 37 | 1 (esperado) | 1774 s | V5 |
| 13 | Paso 09 con API 37 | 0 | 1654 s | V5 |
| 14 | Paso 10 con API 37 | 0 | 897 s | V6 |

Todos los comandos de Gradle se ejecutaron con `--console=plain`, con los mismos argumentos de Fase 4 (`--rerun-tasks` para la compilación y Lint, `--rerun` en cada tarea de pruebas unitarias). No se usó `clean` y ninguna tarea se recuperó de la caché (`FROM-CACHE`). En los pasos con `--rerun-tasks` se ejecutaron todas las tareas con acciones: 44, 29, 61, 14 y 34 en los pasos 01, 02, 03, 04 y 06. Solo aparecen como `UP-TO-DATE` las tareas de ciclo de vida sin acciones, como `preBuild` y `classes`. En el paso 05 se ejecutaron las tres tareas de pruebas con `--rerun`, y las 33 tareas de compilación, ya compiladas en el paso 02, se informaron como actualizadas. En los pasos 07 y 11 se ejecutó `connectedDebugAndroidTest`, y las 79 tareas restantes, que se habían compilado en los pasos 01 y 03 sin cambios posteriores del código, se informaron como actualizadas.

Los pasos 08 y 12 ejecutan el procedimiento con el APK de partida para reproducir L8. Su código de retorno 1 es el resultado esperado: las comprobaciones fallidas son exactamente las que acreditan la duplicación (ver [V5](#v5-procedimiento-de-navegación-n01-a-n20)).

Los intentos descartados de los pasos 08 a 10 en API 35 se describen en [Incidencias](#incidencias). Sus registros se conservan como `<paso>-descartada-<n>.txt`, y el [resumen de comandos](evidencias/registros/gradle/resumen-comandos.txt) conserva sus líneas con los códigos de retorno. Los intentos válidos son los siguientes:

- paso 08: intento 4;
- paso 09: intento 5;
- paso 10: intento 3.

El paso 10 válido se ejecutó con `68f8273`; los cambios posteriores del procedimiento de navegación no lo afectan.

## Resultados

### V1. Compilación

Los pasos 01 a 04 terminaron con código de retorno 0. Los registros no contienen advertencias del compilador Kotlin (`w:`). Las advertencias resueltas en Fase 4 (H7) no reaparecen.

### V2. Pruebas unitarias

130 aprobadas de 130, en 19 suites (7 de `:app`, 10 de `:datos` y 2 de `:utilidades`), sin fallidas ni omitidas. Son las pruebas heredadas de Fase 4 sin modificaciones; la corrección no agrega pruebas unitarias, porque la lógica afectada depende del gestor de tareas del sistema.

### V3. Android Lint

0 errores y 8 advertencias. El XML original tiene el SHA-256 `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c`, idéntico byte a byte al de la línea base y al de Fases 2 a 4. No hay advertencias nuevas.

### V4. Pruebas instrumentadas

| Dispositivo | Suites | Aprobadas | Fallidas | Omitidas |
|---|---|---|---|---|
| Pixel 6 API 35 (Android 15) | 15 | 83 | 0 | 0 |
| Medium Phone API 37.0 (Android 17) | 15 | 83 | 0 | 0 |

Se ejecutaron 79 pruebas heredadas sin modificaciones y las 4 nuevas de `RaizDeTareaTest` (A35 a A38), que se aprobaron en ambos dispositivos. La reproducción de A35 a A37 sin la corrección se describe en [Diagnóstico de L8](diagnostico-l8.md#pruebas-instrumentadas-sin-la-corrección).

### V5. Procedimiento de navegación (N01 a N20)

Comprobaciones aprobadas por escenario. La columna «Prep.» corresponde a la preparación de datos.

| Escenario | Antes, API 35 (paso 08) | Antes, API 37 (paso 12) | Corregido, API 35 (paso 09) | Corregido, API 37 (paso 13) |
|---|---|---|---|---|
| Prep. | 10/10 | 10/10 | 10/10 | 10/10 |
| N01 | 3/3 | 3/3 | 3/3 | 3/3 |
| N02 | **4/5** | **4/5** | 5/5 | 5/5 |
| N03 | 2/2 | 2/2 | 2/2 | 2/2 |
| N04 | 3/3 | 3/3 | 3/3 | 3/3 |
| N05 | 5/5 | 5/5 | 5/5 | 5/5 |
| N06 | 3/3 | 3/3 | 3/3 | 3/3 |
| N07 | 2/2 | 2/2 | 2/2 | 2/2 |
| N08 | 3/3 | 3/3 | 3/3 | 3/3 |
| N09 | 5/5 | 5/5 | 5/5 | 5/5 |
| N10 | 5/5 | 5/5 | 5/5 | 5/5 |
| N11 | 20/20 | 20/20 | 20/20 | 20/20 |
| N12 | 20/20 | 20/20 | 20/20 | 20/20 |
| N13 | **44/48** | **44/48** | 48/48 | 48/48 |
| N14 | **36/44** | **36/44** | 44/44 | 44/44 |
| N15 | 5/5 | 5/5 | 5/5 | 5/5 |
| N16 | 2/2 | 2/2 | 2/2 | 2/2 |
| N17 | 15/15 | 15/15 | 15/15 | 15/15 |
| N18 | **2/12** | **2/12** | 12/12 | 12/12 |
| N19 | **10/15** | **10/15** | 15/15 | 15/15 |
| N20 | 2/2 | 2/2 | 2/2 | 2/2 |
| **Total** | **201/229** | **201/229** | **229/229** | **229/229** |

Las comprobaciones N11 y N12 de la tabla cubren la preparación de cada escenario (pila previa, finalización del proceso y conservación de la tarea). La recuperación se cuenta en N13, N14, N18 y N19.

Con el APK de partida fallan las mismas 28 comprobaciones en ambos dispositivos (comparación literal de los registros):

- **N02:** raíz de la tarea `VIEW`.
- **N13:** destino restaurado en N12 y sus tres repeticiones.
- **N14:** una sola `MainActivity` tras volver, y que un segundo Atrás salga de la aplicación, en N12 y sus repeticiones.
- **N18:** pila sin `MainActivity` duplicada en N11, N12, sus repeticiones y N13-ADB, además del agregado sobre las 54 instantáneas (13 instantáneas con duplicación en cada dispositivo).
- **N19:** formulario restaurado con el borrador en N11, sus repeticiones y N13-ADB.

Con el APK corregido se aprueban las 229 comprobaciones en ambos dispositivos, y ninguna de las 54 instantáneas contiene dos `MainActivity`, ni siquiera contando las que el sistema está cerrando. La interpretación y las pilas observadas se encuentran en [Diagnóstico de L8](diagnostico-l8.md).

#### Resultados por dispositivo

Datos de los escenarios críticos con el APK corregido, según `dumpsys`. La pila se lista de la Activity superior a la inferior.

| Dispositivo | Escenario | Tarea | Intent raíz | PID antes / después | Pila tras pulsar el ícono |
|---|---|---|---|---|---|
| API 35 | N02 | 234 | `MAIN`/`LAUNCHER`, `0x10000000` | No aplica | `MainActivity` |
| API 35 | N11 | 248 | Igual que N02 | 11137 / 11576 | `AgendaActivity`, `MainActivity` |
| API 35 | N12 | 250 | Igual que N02 | 12329 / 12547 | `DetallePedidoActivity`, `MainActivity` |
| API 37 | N02 | 372 | `MAIN`/`LAUNCHER`, `0x10000000` | No aplica | `MainActivity` |
| API 37 | N11 | 386 | Igual que N02 | 31772 / 32274 | `AgendaActivity`, `MainActivity` |
| API 37 | N12 | 388 | Igual que N02 | 1447 / 2095 | `DetallePedidoActivity`, `MainActivity` |

En todos los casos se cumple lo siguiente:

- El proceso se finalizó efectivamente: no quedaron procesos del paquete y el PID posterior es distinto.
- La tarea conservó su identificador.
- Atrás llevó a la única `MainActivity` con contenido, y un segundo Atrás salió de la aplicación.

Las capturas 12 y 14 de cada dispositivo muestran el formulario con el borrador «Bobi» y el detalle de PED-001 restaurados.

#### Repeticiones

N11 y N12 se repitieron tres veces más en cada ejecución (R1 a R3), sin reiniciar el emulador entre repeticiones.

| Ejecución | N11 | N12 | N11-R1 | N12-R1 | N11-R2 | N12-R2 | N11-R3 | N12-R3 |
|---|---|---|---|---|---|---|---|---|
| Antes, API 35 y API 37 | Fallida | Fallida | Fallida | Fallida | Fallida | Fallida | Fallida | Fallida |
| Corregido, API 35 | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada |
| Corregido, API 37 | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada | Aprobada |

Además, N13-ADB repite N11 recuperando con el Intent del ícono emitido por ADB: falló en las dos ejecuciones de partida y se aprobó en las dos corregidas.

Cada escenario crítico se ejecutó, por tanto, cinco veces (N11) o cuatro veces (N12) por dispositivo con el APK corregido, todas aprobadas.

#### Capturas

Se verificó visualmente cada una de las 14 capturas de los pasos 09 y 13, y las capturas 12 y 14 de los pasos 08 y 12. La tabla de capturas está en [Evidencias](evidencias/README.md#capturas-del-procedimiento-de-navegación).

En la captura 01 de API 37 (N01), la sección Clientes aún no había terminado de dibujarse. Sin embargo, la jerarquía de interfaz obtenida a continuación (`01-n01-inicio-desde-icono.xml`) contiene el contenido completo de la sección. La comprobación de N01 se basa en `dumpsys` y en esa jerarquía, no en la captura.

#### Privacidad

El proceso de la aplicación no registró en Logcat ninguno de los datos ficticios en ninguno de los dos dispositivos.

| Dispositivo | Líneas del proceso | Apariciones en el proceso | Apariciones fuera del proceso |
|---|---|---|---|
| API 35 | 1372 | 0 | 16 del correo, todas de `uiautomator` (volcados de la jerarquía) |
| API 37 | 1806 | 0 | 9 en total (el correo, `Rex` y `Bobi`), todas de órdenes `adbd` con el texto que escribe el procedimiento |

Este comportamiento es el mismo que el descrito en la incidencia I9 de [Fase 4](../fase-4/validacion-fase-4.md#incidencias).

### V6. Procedimiento externo de Fase 4 (regresión)

`validacion_fase4.py` (F01 a F15) con el APK corregido: 71 aprobadas de 71 en API 35 (paso 10) y 71 de 71 en API 37 (paso 14). El procedimiento no se modificó respecto de Fase 4. Cubre lo siguiente:

- el flujo completo de la agenda;
- los enlaces con la agenda y el detalle visibles, y con la aplicación detenida;
- la restauración tras la finalización del proceso con la tarea creada desde el lanzador;
- el rechazo de las Activities internas;
- Logcat.

### V7. Manifiestos combinados

Los manifiestos combinados de debug y release son idénticos byte a byte a los de Fase 4 ([V9 de Fase 4](../fase-4/validacion-fase-4.md#v9-manifiestos-combinados)). Se mantiene lo siguiente:

- Activities exportadas: `MainActivity` (lanzador) y `EnlaceExternoActivity` (enlace, sin interfaz).
- `AgendaActivity` y `DetallePedidoActivity` no exportadas.
- Mismo modo de lanzamiento `singleTop` de `MainActivity`.
- Sin `taskAffinity` nuevos.
- Sin permisos, `<queries>`, Services, Receivers ni Providers nuevos.

La corrección no cambia el manifiesto.

## Comprobaciones preservadas

**Actualización desde Fase 3.** No se repitió [`actualizacion_fase4.py`](../herramientas/actualizacion_fase4.py). Su resultado de Fase 4 (26 de 26 en cada dispositivo) se preserva por equivalencia, por dos motivos:

- El procedimiento instala la versión de Fase 3, actualiza con `adb install -r` y comprueba el historial, la agenda, la migración y la restauración desde el lanzador. No usa la URI ni el receptor `EnlaceExternoActivity`.
- El diff productivo respecto de `82fbe81` se limita a `EnlaceExternoActivity.kt` y a un comentario KDoc de `MainActivity.kt`. No toca la base de datos, la migración, el esquema Room ni la ruta del lanzador.

La interacción entre la actualización y las tareas creadas por la versión anterior se trata en la limitación L9 del [diseño](diseno-navegacion.md#limitaciones).

**Migración de Room.** Se revisó `MigracionRoomTest` (G25), que se aprobó en ambos dispositivos dentro de V4. No se detectó ningún defecto, y no se modificaron la migración, el esquema ni sus dependencias.

## Ejecuciones exploratorias

Antes de la secuencia formal se realizaron las siguientes comprobaciones. Ninguna se usa como evidencia de aceptación, salvo como reproducción del defecto.

**Reproducción y diagnóstico de L8 en API 35.** Se hicieron inspecciones manuales de la pila y de las tareas, y se ejecutaron las pruebas instrumentadas sin la corrección. Sus resultados se describen en [Diagnóstico de L8](diagnostico-l8.md).

**Ensayos de `navegacion_fase4b.py` sobre código no confirmado.** Revelaron defectos del propio procedimiento:

- un error de clave en la lectura de datos;
- un criterio incorrecto de inicio en frío;
- un marcador de pantalla inadecuado en N08;
- el criterio del borrador y del listado;
- la lectura de la pila antes de que se estabilizara en N14.

Todos se corrigieron antes del commit `b05ddad`.

**Actualización de una tarea con raíz `VIEW` (L9).** Comprobación en API 35 con el APK de partida y el corregido, cuyo resultado se describe en el [diseño](diseno-navegacion.md#limitaciones). Evidencia en [`exploracion/l9-actualizacion-api-35/`](evidencias/exploracion/l9-actualizacion-api-35/).

## Incidencias

| Id | Descripción | Tratamiento |
|---|---|---|
| I1 | Intento 1 en API 35 (sesión 2, procedimiento de `b05ddad`). Los pasos 08 y 10 fallaron en la preparación («Abrir agenda» no encontrada). El paso 09 obtuvo 213 de 229: fallaron el borrador, el listado y Atrás en N11 y sus repeticiones, aunque las pilas eran correctas y N18 se aprobó. Los deslizamientos con los que el procedimiento cambia de sección, ejecutados mientras la pantalla de inicio del lanzador estaba al frente, desplegaron el panel de notificaciones, que tapaba la aplicación. | Commit `68f8273` (procedimiento): el panel se pliega con `cmd statusbar collapse` antes de cada cambio de sección y tras cada inicio. También se espera que `MainActivity` esté al frente antes de deslizar, y que el teclado se haya mostrado antes de escribir. Además, se guarda una captura de diagnóstico ante una excepción. |
| I2 | Intento 2 en API 35 (sesión 2, `68f8273`). Los tres pasos fallaron en la preparación de datos heredada de Fase 3, antes de cualquier escenario de navegación. Tras escribir el nombre del cliente, la orden con que la preparación oculta el teclado (Atrás) cerró `MainActivity`, y los deslizamientos siguientes desplegaron el panel. El fallo fue idéntico con ambos APK, y el código ejercitado no cambia desde Fase 4. | Se clasifica como estado degradado del emulador. No se modificó la herramienta heredada ni se ampliaron los tiempos de espera. El emulador se reinició una vez (sesión 3) y la preparación funcionó en todos los intentos posteriores. |
| I3 | Intento 3 en API 35 (sesión 3, `68f8273`). El paso 08 obtuvo 201 de 229 (L8 reproducida) y el paso 10, 71 de 71, que se conserva como válido. El paso 09 obtuvo 228 de 229 por un falso fallo de N14 en N12-R3: tras Atrás, `DetallePedidoActivity` seguía en `dumpsys` con `finishing=true` y estado `STOPPING`, y el procedimiento la contó en la pila. | Commit `5a5766c` (procedimiento): la pila excluye los registros que el sistema está cerrando (marcador `f}`). El agregado N18 se endurece: cuenta todas las `MainActivity`, incluidas las que se están cerrando. Se repitieron los pasos 08 y 09. |
| I4 | Intento 4 en API 35 (sesión 3, `5a5766c`). El paso 08 obtuvo 201 de 229 (L8 reproducida) y se conserva como válido. El paso 09 se interrumpió en N12 por un ANR del proceso `system` del emulador: diálogo «Process system isn't responding», y «ANR in system» en Logcat, con 102 % y 111 % de CPU de `system_server` en modo núcleo. Durante el diagnóstico se observaron, sin preservarse como artefacto, unos 211 MB de memoria libre de 2,5 GB en el invitado y 12 GB libres de 32 GB en el anfitrión. | Se clasifica como fallo del entorno, porque el ANR corresponde a `system_server`, no a la aplicación. El emulador se reinició (sesión 4) y el paso 09 se repitió completo (intento 5): 229 de 229. |

Los `resultado.json`, capturas de diagnóstico, volcados y extractos que acreditan cada incidencia se conservan en [`ejecuciones-descartadas/`](evidencias/ejecuciones-descartadas/), y las salidas completas en los registros de Gradle correspondientes.

## Estado de L8

**L8 queda resuelta.** La tarea creada por `veterinariaapp://pedidos` tiene ahora como raíz el Intent del lanzador. Tras finalizar el proceso, el ícono restaura la agenda o el detalle sin agregar una `MainActivity`, en ambos dispositivos y en todas las repeticiones (V5). Las pruebas A35 a A37 lo comprueban con el proceso vivo (V4).

Quedan como limitaciones derivadas L9 (tareas creadas antes de la actualización) y L10 (doble `onNewIntent` cuando `MainActivity` está en la cima), descritas en el [diseño](diseno-navegacion.md#limitaciones).

## Estado de los hallazgos

| Hallazgo | Estado | Fundamento |
|---|---|---|
| [H1](../hallazgos.md#h1) a [H6](../hallazgos.md#h6) | Sin cambios respecto de Fase 4 | La corrección no afecta la persistencia, la selección, los hilos, el grafo de dependencias, las copias de seguridad ni las listas. |
| [H7](../hallazgos.md#h7) API de pruebas deprecada | Sigue resuelto | Las pruebas Compose usan la API v2, y la compilación de pruebas no presenta advertencias (V1). |
| [H8](../hallazgos.md#h8) Versiones más recientes disponibles | Pendiente sin cambios | Las mismas 8 advertencias de Lint (V3). |
| [H9](../hallazgos.md#h9) Agenda no implementada | Sigue resuelto | Agenda completa: 71 de 71 en el procedimiento de Fase 4, y las pruebas instrumentadas de la agenda (A21 a A30) se aprobaron en ambos dispositivos (V4, V6). |
| [H10](../hallazgos.md#h10) Ausencia de integración continua | Pendiente | Fuera del alcance. |
| [H11](../hallazgos.md#h11) Directorios vacíos en la raíz | Sin cambios | Requiere revisión manual del operador. |
| [H12](../hallazgos.md#h12) Componentes exportados | Verificado | Mismos componentes exportados que en Fase 4 (V7). `AgendaActivity` y `DetallePedidoActivity` se rechazan desde ADB (N16, F12). |

## Limitaciones de la validación

- Solo se usaron emuladores; no hubo dispositivos físicos.
- La URI se emitió desde ADB y desde `Instrumentation`, no desde un navegador ni otra aplicación real.
- El ícono se pulsó en el lanzador del sistema de los emuladores. No se probaron lanzadores de terceros, que pueden emitir flags distintos; `filterEquals` no considera los flags.
- La finalización del proceso se provocó con `am kill` sobre la aplicación en segundo plano, que simula la reclamación de memoria por el sistema. No se esperó a una reclamación espontánea.
- No se generó ni probó un APK de release firmado; la variante release se validó por compilación de Kotlin y manifiesto combinado.
- La actualización desde Fase 3 se preserva por equivalencia (ver [Comprobaciones preservadas](#comprobaciones-preservadas)). L9 se comprobó solo de forma exploratoria en API 35.

# Semana 8, Fase 4B: Corrección y estabilización de la navegación Android

Este directorio documenta la corrección de la limitación L8, registrada en Fase 4. Con el código de Fase 4, cuando la tarea de la aplicación se creaba mediante el enlace `veterinariaapp://pedidos` y luego se finalizaba el proceso con la agenda o el detalle de un pedido visibles, el ícono restauraba la tarea y agregaba encima una segunda `MainActivity`.

**Corrección.** Fase 4B reproduce y diagnostica el defecto, y lo corrige en `EnlaceExternoActivity`: la tarea se crea ahora con el mismo Intent del lanzador. La corrección no cambia el manifiesto, el modo de lanzamiento, la URI admitida ni la base de datos.

**Validación.** La matriz de navegación N01 a N20 se valida en dos emuladores, con finalización real del proceso y repeticiones de los escenarios críticos.

No se incorpora funcionalidad nueva ni se inicia Fase 5.

## Referencias Git

| Elemento | Valor |
|---|---|
| Rama | `semana-8`, solo local; no se publicó |
| Commit de partida | `82fbe8101d9f16f515b2c30cbf554f111f229ef7` (documentación de Fase 4), árbol `1f8c2163a61aa045c05b73ab7ebd714ba14f0d35` |
| Commit productivo validado | `4d8b6dad8520e8b41c945645bf7fc8df4fc340e4`, árbol `3e1c306157a2381a69da22d4a269a6d5b3e0f1bf` |
| Pruebas instrumentadas nuevas | `40f2efa31557a291c69ee2903e30a4ceb91fd508`, árbol `b9f2bbb6b3f2283b5d8e28f439586fea6b5d55be` |
| Procedimiento de navegación validado | `5a5766c0b061d2f39aa42ade6e1eac657b25fd9a`, árbol `c3c75c2104ef8499b5696f9f23993abe5e11da0e` (solo cambia `herramientas/navegacion_fase4b.py` respecto de `40f2efa`) |
| Documentación y evidencias | Commit posterior, que solo agrega este directorio y actualiza los índices y la referencia desde Fase 4 |

| Commit | Contenido |
|---|---|
| `4d8b6da` | `EnlaceExternoActivity` envía primero `Intent.makeMainActivity` hacia `MainActivity` y después el reenvío de Fase 4; KDoc en ambas Activities |
| `40f2efa` | `RaizDeTareaTest` (A35 a A38) |
| `b05ddad` | Procedimiento externo [`navegacion_fase4b.py`](../herramientas/navegacion_fase4b.py) (N01 a N20) |
| `68f8273` | Procedimiento: protección ante el panel de notificaciones (incidencia I1) |
| `5a5766c` | Procedimiento: exclusión de las Activities que se están cerrando al leer la pila (incidencia I3) |

## Resultado

| Comprobación | Resultado |
|---|---|
| Compilación debug, pruebas, APK instrumentado y Kotlin de release | Código de retorno 0 en todas las invocaciones; sin advertencias del compilador |
| Pruebas unitarias | 130 aprobadas de 130, en 19 suites (heredadas, sin cambios) |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 83 aprobadas de 83 (79 heredadas y 4 nuevas) |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 83 aprobadas de 83 |
| Navegación N01 a N20 con el APK de partida | 201 de 229 en cada dispositivo: L8 reproducida en todas las recuperaciones de tareas creadas por la URI |
| Navegación N01 a N20 con el APK corregido | 229 de 229 en cada dispositivo; N11 y N12 aprobados en las cuatro ejecuciones de cada uno (original y tres repeticiones), además de N13-ADB |
| Procedimiento externo de Fase 4 (F01 a F15) | 71 de 71 en cada dispositivo |
| Android Lint, debug | 0 errores, 8 advertencias, informe idéntico a la línea base |
| Manifiestos combinados | Idénticos a los de Fase 4 |

En total, la secuencia definitiva comprende:

- **Casos de prueba automatizados distintos:** 213 (130 unitarios y 83 instrumentados).
- **Comprobaciones individuales de los procedimientos externos:** 300 por dispositivo (229 del procedimiento de navegación y 71 del procedimiento de Fase 4). Son aserciones dentro de escenarios, no casos de prueba, y no se suman a los anteriores como unidades equivalentes.
- **Ejecuciones de aceptación:** 896, es decir, 130 + 83 × 2 + 229 × 2 + 71 × 2, todas aprobadas.

**Rectificación (Fase 4C).** La versión anterior de este documento, en el commit `ab0dd17`, declaraba 434 «casos o comprobaciones distintos». Ese valor no correspondía a ninguna deduplicación documentada: la suma aritmética del desglose es 513 y mezcla casos de prueba con comprobaciones individuales. Las cifras de ejecuciones y los resultados no cambian.
- **Reproducción del defecto:** además, las dos ejecuciones con el APK de partida y la ejecución de A35 a A38 sin la corrección.

Durante la secuencia formal en API 35 se descartaron intentos por defectos del procedimiento y por el estado del emulador (incidencias I1 a I4). Los detalles se encuentran en [Validación de Fase 4B](validacion-fase-4b.md).

**L8 queda resuelta.** Quedan como limitaciones derivadas L9 y L10, descritas en el [diseño](diseno-navegacion.md#limitaciones), que el operador aceptó en Fase 4C sin requerir nuevas intervenciones.

**Dictamen: Fase 4B implementada y validada.** Todas las comprobaciones de aceptación de la secuencia formal se aprobaron en ambos emuladores. La actualización desde Fase 3 se preserva por equivalencia, y las limitaciones de la validación se describen en los documentos enlazados.

## Volumen de modificaciones

Cambios desde `82fbe81` hasta `ab0dd17`, según `git diff --numstat` (las líneas de las evidencias se cuentan sobre el contenido, porque `.gitattributes` las marca con `-diff`):

| Categoría | Archivos | Líneas añadidas | Líneas eliminadas | Binarios |
|---|---|---|---|---|
| Código productivo | 2 | 36 | 11 | 0 |
| Código de pruebas | 1 | 184 | 0 | 0 |
| Herramientas de validación | 1 | 603 | 0 | 0 |
| Documentación (incluidos índices y la nota de Fase 4) | 10 | 936 | 1 | 0 |
| Configuración (`.gitattributes`) | 1 | 5 | 0 | 0 |
| Evidencias y registros (incluido el manifiesto) | 677 | 162 584 en 576 archivos de texto | 0 | 101 (PNG) |

## Documentos

| Documento | Contenido |
|---|---|
| [Diagnóstico de L8](diagnostico-l8.md) | Reproducción con el código de Fase 4 en ambos dispositivos, pruebas sin la corrección, causa, causas descartadas y comparación tras la corrección. |
| [Diseño de la navegación](diseno-navegacion.md) | Contexto, causa, alternativas evaluadas, decisión, flujo del enlace, pila esperada, restauración, seguridad, consecuencias, limitaciones L9 y L10, y fuentes. |
| [Inventario de pruebas](pruebas-fase-4b.md) | Pruebas heredadas, A35 a A38, procedimiento N01 a N20 y regresión. |
| [Validación](validacion-fase-4b.md) | Commits validados, entorno, secuencia formal, resultados por dispositivo, repeticiones, comprobaciones preservadas, incidencias, estado de L8 y de los hallazgos, y limitaciones. |
| [Trazabilidad](trazabilidad-fase-4b.md) | Requerimientos F4B-R01 a F4B-R15, criterios, implementación, pruebas, resultados, evidencias y commits. |
| [Evidencias](evidencias/README.md) | Artefactos preservados, procedencia, tratamiento, capturas y manifiesto SHA-256. |
| [Procedimiento de navegación](../herramientas/navegacion_fase4b.py) | Automatización ADB de la matriz N01 a N20. |
| [Políticas de documentación](../../politicas-documentacion.md) | Criterios permanentes aplicados a esta documentación. |

## Reproducción

Requisitos: los indicados en el [entorno verificado de Fase 1](../entorno.md) y Python 3 para los procedimientos ADB. La compilación, las pruebas unitarias, Lint y las pruebas instrumentadas se ejecutan con los mismos comandos de la [reproducción de Fase 4](../fase-4/README.md#reproducción).

Con un único emulador iniciado, en la zona horaria `America/Santiago`:

```powershell
python docs/semana-8/herramientas/navegacion_fase4b.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

```powershell
python docs/semana-8/herramientas/validacion_fase4.py --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

Para reproducir L8 se ejecuta el procedimiento de navegación con un APK compilado desde una extracción independiente del commit de partida, sin modificar el árbol de trabajo:

```powershell
git archive --format=zip -o fase4.zip 82fbe81
```

Se descomprime en un directorio aparte, se copia `local.properties` y se ejecuta `.\gradlew.bat :app:assembleDebug` en ese directorio. Con ese APK, el procedimiento termina con código de retorno 1 y las 28 comprobaciones fallidas descritas en el [diagnóstico](diagnostico-l8.md).

Funcionamiento del procedimiento de navegación:

- Borra los datos de la aplicación en el emulador (`pm clear`) y registra datos ficticios.
- Pulsa el ícono en el lanzador del sistema, por lo que requiere el lanzador predeterminado del emulador.
- Modifica temporalmente la rotación y la restablece al terminar.
- Si `adb` no está en el `PATH`, debe indicarse con `--adb`.

## Integridad

El [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) de las evidencias se verificó en el árbol de trabajo y sobre una extracción independiente del commit documental obtenida con `git archive`, sin diferencias. El procedimiento de verificación se describe en [Evidencias](evidencias/README.md#verificación-del-manifiesto).

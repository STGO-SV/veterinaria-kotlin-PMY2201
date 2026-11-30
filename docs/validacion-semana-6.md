# Validación de la semana 6

PMY2201 · Experiencia 2 · Forma B · VeterinariaApp

## Resultados técnicos definitivos

La validación del **29 de noviembre de 2026** registra **98 ejecuciones aprobadas**. El total comprende 62 unitarias y 18 instrumentadas en cada uno de los dos AVD. Gradle volvió a ejecutar las mismas 62 unitarias, por lo que su repetición se consigna por separado.

| Comprobación | Resultado y evidencia |
|---|---|
| JUnit directo | **62/62**. 16 de `app`, 39 de `datos` y 7 de `utilidades`. |
| Unitarias de Gradle | **62/62**, con cero fallos, errores u omisiones, según los ocho XML de los tres módulos generados entre las 20:28:08 y las 20:28:26. [Informes incluidos](evidencias/semana-6/informes/unit/). |
| Instrumentación | **18/18 en cada AVD**, con cero fallos, errores u omisiones. [XML de Pixel 6 API 35 incluido](evidencias/semana-6/informes/api-35/) · [XML definitivo de Medium Phone API 37 consultable en línea](https://chatgpt.com/library?file_id=libfile_3c80a33e534c819180fd9590a59eb96c&account_id=personal). |
| Ensamblado | Se verificaron `app-debug.apk` y `app-debug-androidTest.apk`. El registro local muestra compilaciones exitosas y la instalación del APK debug en Medium Phone API 37 a las 20:42. |
| Lint | **0 errores, 7 advertencias de versión, 66 comprobaciones adicionales y 47 deshabilitadas**. El informe definitivo se generó a las **20:36:29**, hora de Chile continental. Se mantienen los dos detectores de Lifecycle. [Informes XML, HTML y SARIF](evidencias/semana-6/informes/lint/) · [Justificación de las siete advertencias](#advertencias-de-versión-restantes). |
| Integridad | `git diff --check` exitoso, con avisos habituales de LF/CRLF. El catálogo congelado conserva el SHA-256 `C13B543B32DAFF1F7F6310FF10581D46911528A4520225549427E9A3A23806EF`. |

| Suite | Pixel 6 API 35 | Medium Phone API 37 |
|---|---:|---:|
| `ClinicaComposeTest` (8 casos) | 48,496 s | 66,496 s |
| `NavegacionSemana6Test` (10 casos) | 27,464 s | 43,256 s |
| **Tiempo acumulado** | **75,960 s** | **109,752 s** |

Los totales de tiempo se calcularon a partir de las dos suites de cada XML. El [cierre de 4C](#grupo-4--cierre-del-paso-4c-con-compose-bom-20260900) documenta la configuración congelada y la corrida histórica del 28 de noviembre. Los apartados de saneamiento conservan sus resultados y decisiones en el orden en que ocurrieron.

Las copias distribuibles de lint XML y SARIF usan rutas relativas. Los informes de origen se conservan en el registro local de validación.

## Implementación

- **Animaciones.** `PantallaClinica` usa `AnimatedVisibility`, con `fadeIn` de 250 ms y `fadeOut` de 220 ms. `MutableTransitionState` indica cuándo se puede sustituir la sección saliente. La barra superior queda fuera de la animación. Se guarda el último destino solicitado, se retira el foco al salir y se bloquean las pulsaciones sobre la vista saliente. Las claves por sección preservan scroll, formularios y datos de presentación guardables.
- **Menú.** `MenuSecciones` utiliza `IconButton`, `DropdownMenu` y `DropdownMenuItem`. El menú incluye Clientes, Productos, Carrito, Pedidos y Agenda, con íconos vectoriales y una marca para la sección visible. Las pestañas usan la misma selección de destino.
- **Progreso.** En Clientes se consulta el resumen y en Pedidos se consulta el historial. `ClinicaViewModel` realiza la lectura correspondiente en `Dispatchers.Default` y publica mediante `LiveData`. La UI mantiene el último valor válido, muestra progreso indeterminado y ofrece actualizar o reintentar. Cambiar de operación cancela la anterior. El identificador de solicitud evita que un resultado anterior termine una carga nueva. Si cambian los datos mientras se lee, se descarta esa lectura y se repite sobre la revisión vigente.
- **Compra.** La confirmación conserva la protección contra pulsaciones repetidas y la transacción de inventario de `ClinicaVeterinaria`. Las consultas de progreso son lecturas. El intercambio con el módulo `datos` usa las operaciones sincronizadas ya disponibles.
- **Dependencia.** Se declara `androidx.compose.animation:animation` bajo el BOM de Compose existente, dado que la interfaz usa su API directamente. Se mantienen las versiones de las herramientas.

## Demostración del progreso

En una instalación debug generada con `-PdemostrarProgreso=true`, se suspenden las consultas 1,8 s antes de leer los datos en memoria. Esta pausa de demostración se desactiva al omitir la propiedad o pasar `false`. En release la pausa es cero. Las pruebas controlan el avance mediante corrutinas suspendidas y el reloj de Compose.

## Resultados automatizados de referencia

| Comprobación | Resultado |
|---|---|
| Unitarias existentes | 57 aprobadas, con 7 de `utilidades`, 39 de `datos` y 11 de `app` |
| Unitarias agregadas | 4 aprobadas en `app`. Se cubrieron carga, datos conservados, cancelación, error, reintento y descarte de lecturas antiguas |
| Instrumentadas existentes | 7 aprobadas en `Pixel_6_API_35` |
| Instrumentadas agregadas | 6 aprobadas en `Pixel_6_API_35`. Cubren fundidos, menú, navegación rápida, progreso, conservación de datos y recreación |
| Ensamblado | `assembleDebug` exitoso. Se generó `app-debug.apk` |
| Análisis estático | `lintDebug` exitoso, con 0 errores y 22 advertencias. El informe incluye advertencias de compatibilidad de `fillType` con API 23 y dos comprobaciones de Lifecycle omitidas por incompatibilidad de su extensión de lint |
| Git | `git diff --check` finalizó con código 0. Git avisó de la conversión prevista de LF a CRLF en la copia de trabajo por `core.autocrlf=true` |

Los XML de Gradle registran una línea base de 61 unitarias y 13 instrumentadas aprobadas, con cero fallos y cero omisiones. También se informó una ejecución satisfactoria de las 13 instrumentadas en `Medium_Phone_API_37.0`. El XML instrumental disponible en el proyecto corresponde al Pixel 6 API 35. Estos datos son anteriores al saneamiento técnico descrito a continuación.

La revisión de navegación incorporó un caso con dos solicitudes recibidas en el mismo fotograma para verificar que la sección siga visible aunque el destino final coincida con el inicial.

Las pruebas instrumentadas específicas de animación comparan imágenes renderizadas en momentos controlados. Las pruebas de flujo mantienen el avance automático del reloj. Las comprobaciones de fluidez, escala del sistema y adaptación a la ventana requieren observación directa.

## Saneamiento de Android Lint y validaciones históricas

El HTML y el XML locales del 25 de noviembre de 2026 registran 0 errores y 22 advertencias. El informe agrupa 1 incompatibilidad de una extensión de lint, 7 atributos de vector incompatibles con API 23, 2 avisos sobre el parámetro `modifier`, 1 ícono de lanzamiento ausente y 11 avisos de disponibilidad de versiones.

| Grupo | Cambio y comprobación |
|---|---|
| Lifecycle | Runtime KTX declarado en 2.6.1 y LiveData/ViewModel declarados en 2.9.4 pasan a compartir 2.10.0. La resolución anterior seleccionaba Runtime Android 2.9.4, cuyo registro de lint hacía referencia a `KtLightModifierList#getKotlinOrigin()` y omitía `UnsafeLifecycleWhenUsage` y `RepeatOnLifecycleWrongUsage`. Android documenta 2.10.0 como la versión necesaria para los checks incluidos con AGP 9.5.0-alpha04 o posterior, y `minSdk 23`. Se comprobó que 2.11.1 se publicó como estable. Se eligió 2.10.0 por resolver el problema documentado con el menor salto. Su artefacto Runtime Android declara Kotlin Stdlib 2.0.21 |
| Vectores del menú | Se conserva el `pathData` de los siete recursos. La rasterización de cada geometría a 384 × 384 produjo píxeles idénticos con `evenOdd` y `nonZero`, incluidos los recortes de Agenda, Pedidos y Productos. Se retiró `fillType` para utilizar el relleno predeterminado disponible desde API 23. La comparación se realizó fuera del emulador. No se detectó un AVD API 23 en el equipo |
| Compose | `Campo` recibe `modifier: Modifier = Modifier` como primer parámetro opcional y lo aplica al `OutlinedTextField`. Los campos conservan el ancho disponible y la cantidad conserva su espacio ponderado dentro del carrito |
| Lanzador | Se declaró una huella vectorial verde con recursos legacy normales y redondos, una variante adaptativa desde API 26 y una capa monocromática desde API 33. AAPT2 enlazó el manifiesto con ambas referencias y verificó las variantes del recurso |
| Espresso | Se conservó **3.7.0**. El incidente previo de instrumentación en API 37 se resolvió al actualizar desde 3.5.1, según la validación local informada. El modelo actual de Android Test selecciona 3.7.0. El XML de lint vuelve a mostrar 3.5.1 a partir del análisis principal anterior, mientras el análisis de Android Test se generó después del cambio |

### Evaluación inicial de actualizaciones

| Grupo | Decisión |
|---|---|
| AGP, Gradle y JDK | Se conserva AGP 9.5.1 con Gradle 9.6.0 y JDK 25. El POM local de AGP declara KGP 2.2.10 y la documentación de AGP 9.5 establece Gradle 9.6.0 y JDK 17 como mínimos. La revisión 9.5.2 requiere resolución y validación antes de sustituir la configuración probada |
| Core KTX y Activity Compose | En la evaluación inicial se conservaron las declaraciones 1.10.1 y 1.8.0. El grafo anterior ya resolvía 1.16.0 y 1.8.2. La comprobación de los AAR y de las dependencias transitivas de Core KTX 1.19.1 y Activity Compose 1.13.0 se completó en el grupo 3 |
| AndroidX Test | Se conserva JUnit Ext 1.1.5 con Espresso 3.7.0. JUnit Ext 1.3.0 es estable y pertenece a la misma generación de AndroidX Test que Espresso 3.7.0. El cambio requiere una nueva corrida instrumentada en API 35 y 37 |
| Compose BOM | Se conserva 2026.02.01. El BOM 2026.11.01 contiene Compose 1.13.0, cuya serie elevó `compileSdk` a 37.1. El SDK instalado es 37.0. El cambio requiere verificar la cadena de compilación con 37.1 |
| Kotlin, Kotlin Test y corrutinas | Se conservan Kotlin/Compose Compiler 2.2.10, Kotlin Test 2.2.20 y corrutinas 1.9.0. Kotlin Test es una biblioteca de pruebas y la versión actual ya forma parte de la línea base probada. Coroutines 1.11.0 se publicó con Kotlin 2.2.20. Actualizar a Kotlin/Compose Compiler 2.4.21 requiere verificar conjuntamente el compilador incorporado, sus metadatos y las pruebas de Compose |

[Lifecycle](https://developer.android.com/jetpack/androidx/releases/lifecycle) · [Compatibilidad de lint documentada en Core](https://developer.android.com/jetpack/androidx/releases/core#1.19.1) · [AGP 9.5](https://developer.android.com/build/releases/agp-9-5-0-release-notes) · [AndroidX Test](https://developer.android.com/jetpack/androidx/releases/test) · [Mapa del BOM](https://developer.android.com/develop/ui/compose/bom/bom-mapping?from=2026.09.00&to=2026.11.01) · [Compose UI](https://developer.android.com/jetpack/androidx/releases/compose-ui)

### Comprobación tras el saneamiento

La ejecución del Wrapper por fase quedó bloqueada antes de iniciar por falta de acceso al archivo `.zip.lck` de su caché. Con la distribución ya instalada y una caché temporal se obtuvo la resolución de la línea base anterior. Al resolver el catálogo saneado, Gradle recibió `Permission denied: getsockopt` desde esta sesión al consultar Google Maven.

Con las dependencias almacenadas antes del cambio de Lifecycle, se compilaron directamente los fuentes finales de producción y los 13 casos instrumentados con Kotlin y su complemento de Compose. JUnit ejecutó las 61 unitarias con cero fallos y cero omisiones. También se verificaron la rasterización de los siete vectores, el enlace de recursos con AAPT2 y `git diff --check`.

Una ejecución Gradle de control en una copia temporal, con Lifecycle anterior, aprobó 7 unitarias de `utilidades` y 39 de `datos`. El ensamblado quedó bloqueado por el arranque del daemon de AAPT2. Esa copia también detectó un argumento posicional pendiente en el campo de teléfono. Se corrigió en la rama y se verificó mediante la compilación directa y las 61 unitarias indicadas.

#### Validación local del 25 de noviembre de 2026

| Comprobación | Resultado y evidencia |
|---|---|
| Unitarias | 61/61 aprobadas según los XML de Gradle. 7 de `utilidades`, 39 de `datos` y 15 de `app`, con cero fallos y omisiones |
| Instrumentadas en `Pixel_6_API_35` | Ejecución posterior al saneamiento informada como exitosa. El directorio de resultados contiene el XML de la última ejecución, correspondiente al otro AVD |
| Instrumentadas en `Medium_Phone_API_37.0` | 13/13 aprobadas según el XML de Gradle, con cero fallos y omisiones |
| Ensamblado y Git | APK debug generado y `git diff --check` exitoso |
| Lifecycle y Lint | El modelo de lint confirma Runtime Android **2.10.0**. El informe nuevo registra **0 errores y 11 advertencias**. Ya no aparece `ObsoleteLintCustomCheck`. La activación de los dos detectores no se verificó mediante casos positivos |

En el informe nuevo tampoco aparecen `UnusedAttribute`, `ModifierParameter`, `MissingApplicationIcon` ni el aviso de Espresso 3.5.1. Quedan diez avisos de versiones disponibles (uno de AGP, siete de Gradle y dos del repositorio remoto) y un aviso `MonochromeLauncherIcon` sobre `mipmap-anydpi-v26`. La variante `mipmap-anydpi-v33` contiene la capa monocromática. El aviso señala el recurso alternativo destinado a API 26–32.

#### Normalización de los recursos de lanzamiento

La raíz de recursos del módulo es `app/src/main/res`. La vista **Android** del IDE agrupa ese directorio bajo `app/res`. AAPT2 aceptaba los XML `<vector>` heredados en `mipmap-anydpi`, pero Android Studio los marcaba allí como una estructura ajena a la convención de recursos vectoriales. Se adoptó la estructura del [codelab oficial de Android](https://developer.android.com/codelabs/basic-android-kotlin-compose-training-change-app-icon).

| Versiones | Resolución esperada |
|---|---|
| API 23–25 | PNG normal y redondo en `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi` y `mipmap-xxxhdpi`. Las diez imágenes se rasterizaron a partir de las formas y colores existentes, a 48, 72, 96, 144 y 192 píxeles |
| API 26–32 | Dos recursos adaptativos explícitos en `mipmap-anydpi-v26`. Comparten el fondo verde y la huella vectorial en `drawable/`. El lanzador aplica la máscara del dispositivo |
| API 33 y posteriores | Los mismos recursos adaptativos incluyen `<monochrome>`. Un lanzador compatible puede tematizar la huella |

El manifiesto referencia `@mipmap/ic_veterinaria` y `@mipmap/ic_veterinaria_round`. Las dos referencias tienen las mismas configuraciones y capas adaptativas. La diferencia entre la forma cuadrada de esquinas redondeadas y la circular se conserva en los PNG heredados. Se retiraron el alias redondo y la variante duplicada de API 33. El mínimo continúa en API 23.

AAPT2 compiló y enlazó los recursos. La tabla resultante confirmó ambos identificadores, las cinco densidades PNG por identificador, el XML adaptativo con capa monocromática desde la configuración `anydpi-v26` y `minSdkVersion=23`. Se inspeccionaron visualmente ambas imágenes heredadas de 192 × 192. Los AVD disponibles corresponden a API 35 y 37, por lo que la selección de PNG en API 23–25 se verificó mediante la tabla de recursos.

Tras la corrección, `assembleDebug` y `lintDebug` terminaron con `BUILD SUCCESSFUL` en una copia temporal, con caché aislada y AAPT2 del SDK. Se ejecutaron 53 tareas. El Wrapper de la copia de trabajo seguía sin permiso de escritura sobre su archivo de bloqueo. El recuento de 11 advertencias anterior corresponde al informe previo al cambio. La ejecución temporal verificó el éxito de lint, pero su informe no se pudo recuperar para confirmar un recuento nuevo. `git diff --check` finalizó con código 0.

## Validación incremental del saneamiento

El informe local del 25 de noviembre, posterior a la normalización del lanzador, registra **0 errores y 10 advertencias**. El XML no presenta `MonochromeLauncherIcon`. El HTML enumera `RepeatOnLifecycleWrongUsage` y `UnsafeLifecycleWhenUsage` entre las comprobaciones adicionales. El total pasó de 61 a 63, lo que confirma que ambos detectores volvieron a incorporarse al análisis. Lifecycle **2.10.0** fue el primer salto estable identificado por la documentación de Core para recuperar las comprobaciones incluidas con AGP 9.5 sin subir `minSdk` de 23. Lifecycle **2.11.1** está publicado y corrige la identidad de `LifecycleRegistry.currentStateFlow`, un caso ajeno al estado observable de esta aplicación, basado en `LiveData`.

El control positivo se ejecutó en una copia temporal con AGP 9.5.1 y Lifecycle 2.10.0. Lint detectó **`RepeatOnLifecycleWrongUsage`** al llamar a `repeatOnLifecycle` desde `onStart`, y **`UnsafeLifecycleWhenUsage`** al modificar una vista en `finally` dentro de `whenStarted`. Los restantes errores de esa corrida correspondían al uso de una API restringida en el mismo archivo de control. El archivo se eliminó y se regeneró el informe. `lintDebug` pasó con **0 errores y 2 avisos de versión en modo offline** (Core KTX y Activity Compose). El HTML enumeró ambos detectores y el XML carecía de avisos del lanzador. Los dos avisos offline se basan en el contenido accesible a la caché y no sustituyen el recuento de diez avisos del informe local en línea.

### Declaraciones y resolución

El catálogo y los modelos del 28 de noviembre de 2026 confirman la configuración final del paso 4C.

| Componente | Inicial → final declarado | Resuelto en 4C | Evaluación y validación |
|---|---|---|---|
| AGP | 9.5.1 → 9.5.3 | 9.5.3 | Grupo 1 validado localmente. El APK debug identifica AGP 9.5.3 en sus metadatos |
| AndroidX Test JUnit | 1.1.5 → 1.3.0 | 1.3.0 | Grupo 2 validado localmente con Espresso 3.7.0. El modelo Android Test confirma ambas versiones |
| Espresso | 3.7.0 → 3.7.0 | 3.7.0 | Línea base ya probada en ambos perfiles |
| Core KTX | 1.10.1 → 1.19.1 | 1.19.1 en compilación y ejecución | Primer cambio del grupo 3 validado localmente. Lifecycle Runtime Android se resolvió en 2.10.0 en ambos classpaths |
| Activity Compose | 1.8.0 → 1.13.0 | 1.13.0 en compilación y ejecución | Segundo paso del grupo 3 validado localmente. NavigationEvent y NavigationEvent Compose Android se resolvieron en 1.0.0 |
| Lifecycle Runtime KTX, ViewModel y LiveData | 2.10.0 → 2.10.0 | 2.10.0 | El informe de esta línea base confirma que se incorporaron los dos detectores. La versión cumple la necesidad que motivó el cambio |
| Kotlin y complemento de Compose | 2.2.10 → 2.2.10 | 2.2.10 | La versión de Kotlin que incorpora la línea base de AGP es 2.2.10. Una actualización a 2.4.21 exige verificar conjuntamente KGP, el compilador de Compose y los metadatos de las bibliotecas |
| Kotlin Test | 2.2.20 → 2.2.10 | 2.2.10 en pruebas unitarias | Comparte la referencia de Kotlin. El modelo de Gradle de 4A confirma Stdlib 2.2.10 también en las pruebas unitarias |
| Corrutinas Android | 1.9.0 → 1.10.2 | 1.10.2 | Android y Core JVM en producción y en pruebas. Test JVM en instrumentación |
| Compose BOM | 2026.02.01 → 2026.09.00 | UI, Runtime, Foundation, Animation y UI Test 1.12.1. Material 3 1.4.0 | El POM local del BOM y los modelos de compilación y empaquetado confirman la selección. Los metadatos AAR admiten SDK 37.0 |

Con AGP 9.5.3 se retiró el aviso sobre el parche de AGP. El informe del grupo 1 registró siete avisos `GradleDependency` (Core KTX, AndroidX Test JUnit, Lifecycle Runtime KTX, Lifecycle ViewModel, Lifecycle LiveData, Activity Compose y Compose BOM) y dos `NewerVersionAvailable` (corrutinas y complemento de Compose). Las tres declaraciones de Lifecycle comparten una versión validada. Los avisos de Espresso y del lanzador siguen ausentes.

[AGP 9.5](https://developer.android.com/build/releases/agp-9-5-0-release-notes) · [AndroidX Test](https://developer.android.com/jetpack/androidx/releases/test) · [Core](https://developer.android.com/jetpack/androidx/releases/core#1.19.1) · [Lifecycle](https://developer.android.com/jetpack/androidx/releases/lifecycle) · [Activity](https://developer.android.com/jetpack/androidx/releases/activity) · [KGP](https://kotlinlang.org/docs/gradle-configure-project.html) · [Corrutinas](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.11.0) · [Mapa del BOM de Compose](https://developer.android.com/develop/ui/compose/bom/bom-mapping?from=2026.09.00&to=2026.11.01)

### Validación local del grupo 1 con AGP 9.5.3

El primer intento en el entorno auxiliar quedó bloqueado por permisos del Wrapper y de acceso a Google Maven. La ejecución local del **26 de noviembre de 2026** resolvió el parche y completó su validación.

| Comprobación | Resultado | Evidencia |
|---|---|---|
| Unitarias | **61/61**, 0 fallos, 0 errores y 0 omisiones | XML de Gradle. 7 de `utilidades`, 39 de `datos` y 15 de `app` |
| Instrumentadas en Pixel 6 API 35 | Ejecución exitosa confirmada desde PowerShell | La última corrida sustituyó sus archivos en el directorio de resultados. No se conserva un XML de esta corrida para verificar el recuento exacto |
| Instrumentadas en Medium Phone API 37 | **13/13**, 0 fallos, 0 errores y 0 omisiones | XML del AVD y resumen HTML de pruebas conectadas |
| APK | Debug generado | El archivo `app-metadata.properties` identifica `androidGradlePluginVersion=9.5.3` |
| Lint | **0 errores y 9 advertencias** | XML y HTML. El HTML conserva 63 comprobaciones adicionales y enumera ambos detectores de Lifecycle |
| Git | `git diff --check` exitoso | Avisos de normalización LF/CRLF en la comprobación local |

### Validación del grupo 2 con AndroidX Test JUnit 1.3.0

El modelo Android Test de AGP 9.5.3 registró JUnit Ext 1.1.5, Espresso 3.7.0, Core y Runner de AndroidX Test 1.7.0 y Monitor 1.8.0. Se actualizó únicamente el alias de JUnit Ext a 1.3.0. Se mantuvieron AGP 9.5.3, Espresso 3.7.0 y Lifecycle 2.10.0.

En el primer intento, el Wrapper quedó bloqueado por permisos. Una ejecución auxiliar de `dependencyInsight` llegó al classpath de instrumentación y devolvió `androidx.test.ext:junit:1.3.0 FAILED` por `Permission denied: getsockopt` al acceder a Google Maven. El comando de diagnóstico terminó con código 0, aunque informó un artefacto sin resolver. Las pruebas, el ensamblado y lint del grupo 2 se completaron en la ejecución local descrita a continuación.

La validación local del **26 de noviembre de 2026** confirmó la resolución de AndroidX Test JUnit 1.3.0 y Espresso 3.7.0.

| Comprobación | Resultado | Evidencia |
|---|---|---|
| Unitarias | **61/61**, con cero fallos, errores y omisiones | XML de Gradle. 7 de `utilidades`, 39 de `datos` y 15 de `app` |
| Pixel 6 API 35 | **13/13**, con cero fallos, errores y omisiones | XML de Gradle, preservado en `build/validation/semana-6/grupo-2/` |
| Medium Phone API 37 | Ejecución exitosa confirmada en PowerShell | El directorio de resultados conserva únicamente el XML de Pixel 6. El recuento exacto de esta corrida no se pudo corroborar |
| APK debug | Generado | `app/build/outputs/apk/debug/app-debug.apk` |
| Lint | **0 errores, 8 advertencias** | 6 `GradleDependency` (Core KTX, Activity Compose, BOM y tres de Lifecycle) y 2 `NewerVersionAvailable` (corrutinas y complemento Compose). El HTML conserva 63 comprobaciones adicionales y ambos detectores de Lifecycle. El aviso de JUnit Ext desapareció |
| Git | `git diff --check` exitoso | Avisos de conversión LF/CRLF en la comprobación local |

### Grupo 3 — Primer paso de Core KTX

Core KTX **1.19.1** es el candidato estable más reciente identificado. El POM público de Core 1.19.1 conserva las versiones de Lifecycle y corrutinas ya usadas por el proyecto. En Activity Compose **1.13.0**, el mínimo de la familia es API 23 y los requisitos directos publicados de Core, Kotlin Stdlib, Compose Runtime y Lifecycle quedan cubiertos por el candidato de Core y las versiones actuales del proyecto. El mínimo de compilación efectivo y la selección transitoria de NavigationEvent requieren validación del grafo y de los AAR. La publicación estable y el POM por sí solos no certifican el ensamblado con AGP 9.5.3 y SDK 37.0.

En el primer paso del grupo 3 se aplicó únicamente Core KTX 1.19.1. Core KTX 1.16.0 y Activity Compose 1.8.2 eran las versiones seleccionadas en ejecución antes de ese cambio. Se mantuvo API 23 como mínimo y API 37 para compilación y objetivo.

La primera ejecución del Wrapper quedó bloqueada por el archivo de bloqueo de Gradle. Con la distribución instalada y caché temporal, `dependencyInsight` informó `androidx.core:core-ktx:1.19.1 FAILED` por `Permission denied: getsockopt` al consultar Google Maven. En ese intento, el acceso al repositorio impidió inspeccionar los AAR y ejecutar las pruebas. Las corridas locales posteriores validaron Core KTX y Activity Compose y continuaron con el grupo 4.

[Versiones de Core](https://developer.android.com/jetpack/androidx/releases/core#1.19.1) · [POM de Core](https://mvnrepository.com/artifact/androidx.core/core/1.19.1/dependencies) · [Versiones de Activity](https://developer.android.com/jetpack/androidx/releases/activity) · [POM de Activity Compose](https://mvnrepository.com/artifact/androidx.activity/activity-compose/1.13.0/dependencies)

#### Validación local de Core KTX 1.19.1

El **26 de noviembre de 2026**, el modelo de lint de `app` confirmó Core KTX **1.19.1** tanto en `compile` como en `package`, que corresponden a los classpaths de compilación y ejecución. Activity Compose continuó resuelto en 1.8.0 y 1.8.2, respectivamente. Lifecycle Runtime Android 2.10.0, Compose UI 1.10.4 y Kotlin Stdlib 2.2.10 figuran en ambos classpaths.

| Comprobación | Resultado |
|---|---|
| Unitarias | **61/61** según los XML. 7 de `utilidades`, 39 de `datos` y 15 de `app`, con 0 fallos, 0 errores y 0 omisiones |
| Pixel 6 API 35 y Medium Phone API 37 | Ambas ejecuciones se informaron como exitosas. El único XML de instrumentación disponible coincide en SHA-256 con el de Pixel 6 del grupo 2. Los recuentos de las corridas de Core KTX 1.19.1 no se pudieron auditar |
| Ensamblado | Se generaron los APK debug de la aplicación y de instrumentación |
| Lint | **0 errores y 7 advertencias** en el XML y HTML. Cinco `GradleDependency` (Activity Compose, Compose BOM y tres de Lifecycle) y dos `NewerVersionAvailable` (corrutinas y complemento de Compose). Se conservan las 63 comprobaciones adicionales y ambos detectores de Lifecycle |
| Git | `git diff --check` exitoso |

Se preservaron los informes XML y HTML de lint en `build/validation/semana-6/grupo-3-core-ktx-1.19.1/`. El XML instrumental del grupo 2 se mantiene con su identificación original.

### Grupo 3 — Segundo paso de Activity Compose

Se actualizó únicamente `androidx.activity:activity-compose` de 1.8.0 a **1.13.0**. La versión es estable. La familia Activity adoptó API 23 como mínimo a partir de la serie 1.12. Sus notas sitúan el cambio a `compileSdk` 37.1 en la rama 1.14 en desarrollo.

Los POM de Activity y Activity Compose 1.13.0 declaran Core KTX 1.18.0, Kotlin Stdlib 2.1.20, NavigationEvent 1.0.0 y, para Activity Compose, Compose Runtime 1.7.0 y Lifecycle 2.9.4. Los requisitos directos de Core, Kotlin, Compose y Lifecycle quedan cubiertos por las versiones verificadas del proyecto. La resolución de NavigationEvent y la comprobación completa de metadatos AAR quedan sujetas al build de Gradle 9.6.0 con AGP 9.5.3, `minSdk` 23 y `compileSdk` y `targetSdk` 37. La versión estable 1.12.4 queda como alternativa a evaluar si se demuestra un requisito incompatible de 1.13.0. [POM de Activity](https://mvnrepository.com/artifact/androidx.activity/activity/1.13.0/dependencies) · [POM de Activity Compose](https://mvnrepository.com/artifact/androidx.activity/activity-compose/1.13.0/dependencies) · [Versiones de Activity](https://developer.android.com/jetpack/androidx/releases/activity)

El Wrapper recibió acceso denegado al archivo de bloqueo. Con la distribución instalada y caché temporal, `dependencyInsight` informó `androidx.activity:activity-compose:1.13.0 FAILED` por `Permission denied: getsockopt` en Google Maven. El diagnóstico terminó con código 0 pese a la dependencia sin resolver. La restricción impidió ejecutar el ensamblado, lint y las pruebas de este paso. `git diff --check` pasó.

#### Validación local de Activity Compose 1.13.0

El **27 de noviembre de 2026**, los modelos Gradle de compilación y ejecución confirmaron Activity Compose y Activity **1.13.0**, NavigationEvent Android y NavigationEvent Compose Android **1.0.0**, Core y Core KTX **1.19.1**, y Lifecycle Runtime Android **2.10.0**. Activity KTX **1.13.0** figura en ejecución. Los modelos de instrumentación conservan AndroidX Test JUnit **1.3.0** y Espresso **3.7.0**.

| Comprobación | Resultado |
|---|---|
| Unitarias | **61/61**, con 0 fallos, 0 errores y 0 omisiones. 7 de `utilidades`, 39 de `datos` y 15 de `app` |
| Pixel 6 API 35 y Medium Phone API 37 | Ambas ejecuciones se informaron como exitosas. El único XML disponible es idéntico en SHA-256 al XML de Pixel 6 del grupo 2 y anterior al ensamblado de esta etapa. Los recuentos exactos de las nuevas corridas no se pudieron corroborar |
| APK | Se generaron los APK debug de aplicación e instrumentación con AGP 9.5.3 |
| Lint | **0 errores y 6 advertencias**. Cuatro `GradleDependency` (tres de Lifecycle y el BOM) y dos `NewerVersionAvailable` (corrutinas y complemento de Compose). El aviso de Activity Compose desapareció. El HTML registra **65 comprobaciones adicionales**, con ambos detectores de Lifecycle |
| Git | `git diff --check` exitoso |

Los informes de lint XML y HTML se preservaron en `build/validation/semana-6/grupo-3-activity-compose-1.13.0/`.

### Grupo 4 — Paso 4A de Kotlin y Kotlin Test

El POM local de AGP 9.5.3 solicita KGP **2.2.10** en ejecución. AGP integra Kotlin en el módulo Android y usa esa versión como valor predeterminado en la serie 9.5. El complemento de Compose presente en la cadena tiene versión **2.2.10** y el POM local de `kotlin-build-tools-impl:2.2.10` enlaza `kotlin-compiler-embeddable:2.2.10`. Esa cadena sustenta la identificación del compilador del grupo 3. No se obtuvo una traza nueva del classpath efectivo del compilador en esta sesión.

| Componente | Declarado tras 4A | Resuelto en el grupo 3 |
|---|---|---|
| Kotlin y complemento de Compose | 2.2.10 / 2.2.10 | Cadena de AGP 9.5.3 y Compose del grupo 3 |
| Kotlin Stdlib | Transmisión desde KGP y bibliotecas | 2.2.10 en producción e instrumentación. 2.2.20 en unitarias |
| Kotlin Test | 2.2.10 mediante la referencia compartida `kotlin` | 2.2.20 en unitarias |
| Corrutinas Android | 1.9.0 | 1.9.0 |
| Compose BOM | 2026.02.01 | UI, Runtime, Foundation, Animation y pruebas Compose 1.10.4. Material 3 1.4.0 |

KGP 2.4.21 admite Gradle 9.6.0, pero la tabla de JetBrains documenta soporte completo de AGP hasta 9.3.1. La integración Kotlin de AGP permite una versión explícita más nueva, de modo que ese límite no demuestra incompatibilidad. Se conservó el compilador validado y se alineó únicamente Kotlin Test a **2.2.10** para que solicite Stdlib de la misma versión. El destino JVM continúa en 11 con JDK 25. El ajuste no impone reglas de resolución ni modifica los SDK.

La ejecución auxiliar inicial quedó bloqueada por una posible conexión externa incidental señalada por la revisión automática. La validación local posterior del 27 de noviembre de 2026 completó el paso 4A.

| Comprobación | Resultado corroborado |
|---|---|
| Pruebas unitarias | **61/61**. 7 en `utilidades`, 39 en `datos` y 15 en `app`. Cero fallos, errores y omisiones |
| Pixel 6 API 35, 15:18 | **13/13**. 8 de `ClinicaComposeTest` y 5 de `NavegacionSemana6Test`. Cero fallos, errores y omisiones. 63,984 s acumulados por suite |
| Medium Phone API 37, 15:24 | **13/13**. 8 de `ClinicaComposeTest` y 5 de `NavegacionSemana6Test`. Cero fallos, errores y omisiones. 80,030 s acumulados por suite |
| Ensamblado | APK debug de aplicación y de instrumentación generados |
| Lint | **0 errores y 7 advertencias**. Cinco `GradleDependency` por Lifecycle (tres), Kotlin Test y Compose BOM. Dos `NewerVersionAvailable` por corrutinas y el complemento de Compose. Se mantienen las 65 comprobaciones adicionales, incluidos ambos detectores de Lifecycle |
| Git | `git diff --check` exitoso, con avisos de conversión LF/CRLF |

| Classpath de `app` | Kotlin Test | Kotlin Stdlib |
|---|---|---|
| `debugCompileClasspath` | Ausente | 2.2.10 |
| `debugRuntimeClasspath` | Ausente | 2.2.10 |
| `debugUnitTestRuntimeClasspath` | 2.2.10 | 2.2.10 |
| `debugAndroidTestRuntimeClasspath` | Ausente | 2.2.10 |

La resolución se corroboró en los segmentos `compile` y `package` de los modelos de dependencias generados por Gradle. En `build/validation/semana-6/grupo-4a-kotlin-2.2.10/` se preservaron los modelos, lint XML y HTML y los XML instrumentados en `api-35/` y `api-37/`. El XML de API 37 bajo `app/build` coincide en SHA-256 con la copia preservada.

[Kotlin integrado en AGP](https://developer.android.com/build/migrate-to-built-in-kotlin) · [Matriz KGP](https://kotlinlang.org/docs/gradle-configure-project.html) · [POM de Kotlin Test 2.2.10](https://mvnrepository.com/artifact/org.jetbrains.kotlin/kotlin-test/2.2.10/dependencies) · [Corrutinas 1.11.0](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.11.0) · [Requisitos de Compose](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler#compilesdk_and_android_gradle_plugin_compatibility) · [BOM estable publicado](https://mvnrepository.com/artifact/androidx.compose/compose-bom/versions)

### Grupo 4 - Paso 4B de corrutinas

Se declaró **1.10.2** en el catálogo. Fue la versión estable evaluada que mantuvo la alineación de 4A. Los artefactos Android y Core JVM de 1.10.2 solicitan Kotlin Stdlib **2.1.0**, por debajo de la **2.2.10** seleccionada por el proyecto. Core JVM de **1.11.0** solicita **2.2.20** y elevaría el mínimo solicitado para la biblioteca estándar. En 4A, Compose UI Test aportaba `kotlinx-coroutines-test-jvm` **1.9.0** por vía transitiva. La validación de 4B confirmó la selección conjunta de Android, Core JVM y Test JVM en 1.10.2.

La ejecución local del 27 de noviembre de 2026 validó Coroutines **1.10.2**.

| Comprobación | Resultado |
|---|---|
| Unitarias | **61/61** aprobadas. 7 de `utilidades`, 39 de `datos` y 15 de `app`. Incluyen carga, reintento, cancelación y descarte de una lectura obsoleta |
| Pixel 6 API 35, 15:48 | **13/13** aprobadas. Clínica 8/8 en 47,592 s, navegación 5/5 en 15,947 s. Total de 63,539 s |
| Medium Phone API 37, 15:54 | **13/13** aprobadas. Clínica 8/8 en 55,441 s, navegación 5/5 en 17,151 s. Total de 72,592 s |
| Fallos, errores y omisiones | **0** en unitarias e instrumentadas |
| Metadatos AAR | Se localizaron 73 AAR en el grafo debug. De ellos, 56 incluyen metadatos y 17 carecen del archivo. Los máximos declarados en los metadatos fueron `minCompileSdk=37`, extensión 0 y AGP 9.1.0. No se recuperó una traza individual de la tarea local. El ensamblado de ambos APK corrobora el paso de sus comprobaciones de metadatos |
| APK | `app-debug.apk` y `app-debug-androidTest.apk` generados a las 15:53. Se archivaron sus hashes y los metadatos de salida |
| Lint | **0 errores y 7 advertencias**. Cinco `GradleDependency` por Lifecycle (tres), Kotlin Test y BOM. Dos `NewerVersionAvailable` por Coroutines y el complemento de Compose. Se conservan las 65 comprobaciones adicionales, incluidos `RepeatOnLifecycleWrongUsage` y `UnsafeLifecycleWhenUsage` |
| Git | `git diff --check` exitoso. Se observaron avisos de conversión LF/CRLF |

| Classpath de `app` | Coroutines Android y Core JVM | Coroutines Test JVM | Kotlin Stdlib |
|---|---|---|---|
| `debugCompileClasspath` | 1.10.2 | Ausente | 2.2.10 |
| `debugRuntimeClasspath` | 1.10.2 | Ausente | 2.2.10 |
| `debugUnitTestRuntimeClasspath` | 1.10.2 | Ausente | 2.2.10 |
| `debugAndroidTestRuntimeClasspath` | 1.10.2 | 1.10.2 | 2.2.10 |

La resolución se comprobó en los modelos Gradle de lint. Kotlin Test permaneció en 2.2.10 en las unitarias. En `build/validation/semana-6/grupo-4b-coroutines-1.10.2/` se conservaron ambos XML instrumentados en carpetas independientes, los XML de unitarias por módulo, lint en XML y HTML, los modelos de dependencias, el inventario AAR y la evidencia de ensamblado.

[Cambios de Coroutines](https://github.com/Kotlin/kotlinx.coroutines/blob/master/CHANGES.md) · [Dependencias de Android 1.10.2](https://mvnrepository.com/artifact/org.jetbrains.kotlinx/kotlinx-coroutines-android/1.10.2/dependencies) · [POM de Core JVM 1.11.0](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.11.0)

### Grupo 4 — Cierre del paso 4C con Compose BOM 2026.09.00

El **28 de noviembre de 2026** se cumplieron los criterios de aceptación de los pasos 4A, 4B y 4C. Se dio por concluido el saneamiento técnico y se congeló para la entrega la configuración de dependencias validada en `gradle/libs.versions.toml`, con Gradle 9.6.0, AGP 9.5.3, JDK 25 para Gradle, `compileSdk` y `targetSdk` 37 y `minSdk` 23.

| Comprobación | Resultado verificado |
|---|---|
| Unitarias | **61/61** aprobadas en ocho XML de Gradle. 7 de `utilidades`, 39 de `datos` y 15 de `app` |
| Pixel 6 API 35, 15:41 | **13/13** aprobadas. `ClinicaComposeTest` 8/8 en 50,261 s y `NavegacionSemana6Test` 5/5 en 15,202 s. Total acumulado de 65,463 s |
| Medium Phone API 37, 15:50 | **13/13** aprobadas. `ClinicaComposeTest` 8/8 en 57,258 s y `NavegacionSemana6Test` 5/5 en 17,028 s. Total acumulado de 74,286 s |
| Fallos, errores y omisiones | **0** en los XML de unitarias y de ambos AVD. Los tiempos instrumentados se sumaron a partir de las dos suites de cada XML |
| Metadatos AAR | Se inspeccionaron los 64 AAR distintos de los modelos de compilación y empaquetado de debug, unitarias e instrumentación. 54 aportan metadatos y 10 carecen del archivo. Los máximos declarados fueron `minCompileSdk=37`, `minCompileMinorSdk=0`, extensión 0 y `minAndroidGradlePluginVersion=9.1.0`. Los requisitos son compatibles con SDK 37.0 y AGP 9.5.3. La traza local de las 15:38 registra `BUILD SUCCESSFUL` para el conjunto que incluyó `:app:checkDebugAarMetadata` y `:app:checkDebugAndroidTestAarMetadata` |
| Ensamblado | Se inspeccionaron `app-debug.apk` y `app-debug-androidTest.apk`, ambos generados a las 15:49. Los dos contienen manifiesto y archivos DEX. El APK de la aplicación identifica AGP 9.5.3. Se archivaron los metadatos de salida y los hashes SHA-256 de ambos APK |
| Lint | **0 errores y 7 advertencias**. Cinco `GradleDependency` y dos `NewerVersionAvailable`, todos por disponibilidad de versiones |
| Detectores de Lifecycle | El HTML lista **66 comprobaciones adicionales**, incluidas `RepeatOnLifecycleWrongUsage` y `UnsafeLifecycleWhenUsage`. El XML carece de `ObsoleteLintCustomCheck`. Los controles positivos registrados durante el saneamiento demostraron que ambos detectores informan infracciones |
| Git | `git diff --check` terminó con código 0 y avisos LF/CRLF. `semana-5` y la referencia local `origin/semana-5` siguen en `1c28b1f50b311ad959a00826603f8b8dc04d79ba`, con árboles idénticos. Los cambios de la semana 6 están en la copia de trabajo de `semana-6`. La consulta directa a GitHub se vio bloqueada por la resolución DNS de esta sesión |

Las horas de la tabla corresponden a Chile continental. El registro local histórico de 4C conserva los XML instrumentados en `api-35/` y `api-37/`, los XML unitarios por módulo, lint en XML y HTML, los modelos de dependencias, el POM del BOM, el inventario de metadatos AAR, los extractos de Gradle y la evidencia de ambos APK. El XML de API 37 se cotejó byte a byte con el resultado de Gradle de esa corrida.

#### Resolución final

Los modelos de lint de la corrida registran los grafos de compilación y empaquetado de debug, unitarias e instrumentación. El POM local de `compose-bom:2026.09.00` fija las versiones de Compose observadas en ellos.

| Componentes | Versiones finales verificadas |
|---|---|
| Kotlin y complemento de Compose | 2.2.10 en el catálogo. Stdlib 2.2.10 en los tres modelos. Kotlin Test 2.2.10 en unitarias |
| Coroutines | Android y Core JVM 1.10.2 en los tres modelos. Test JVM 1.10.2 en instrumentación |
| Compose | BOM declarado 2026.09.00. UI, Runtime, Foundation y Animation 1.12.1, con UI Test 1.12.1 en instrumentación y Material 3 1.4.0 |
| AndroidX | Core KTX 1.19.1, Activity Compose 1.13.0, Lifecycle Runtime KTX, ViewModel y LiveData 2.10.0, con NavigationEvent Android y NavigationEvent Compose Android 1.0.0 por vía transitiva |
| Pruebas Android y JVM | JUnit 4.13.2. En instrumentación, AndroidX Test JUnit 1.3.0 y Espresso 3.7.0 |
| Desugaring | `desugar_jdk_libs` 2.1.5 declarado en `coreLibraryDesugaring` |

#### Advertencias de versión restantes

| Detector | Dependencia y versión sugerida | Justificación para conservar la versión validada |
|---|---|---|
| `GradleDependency` (3) | Lifecycle LiveData, Runtime KTX y ViewModel **2.10.0 → 2.11.1** | 2.10.0 recupera los dos detectores y es compatible con `minSdk` 23. La corrección de identidad de `LifecycleRegistry.currentStateFlow` de 2.11.1 no interviene en el estado de la aplicación, que usa LiveData |
| `GradleDependency` (1) | Kotlin Test **2.2.10 → 2.2.20** | La versión validada comparte la referencia del complemento de Compose y mantiene Kotlin Test y Stdlib en 2.2.10 en el classpath unitario |
| `GradleDependency` (1) | Compose BOM **2026.09.00 → 2026.11.01** | El BOM validado cubre SDK 37.0. El BOM sugerido incorpora Compose 1.13.0, que requiere SDK 37.1 |
| `NewerVersionAvailable` (1) | Coroutines Android **1.10.2 → 1.11.0** | Core JVM 1.11.0 solicita Kotlin Stdlib 2.2.20. Mantener 1.10.2 conserva la alineación verificada entre Android, Core JVM, Test JVM y Stdlib 2.2.10 |
| `NewerVersionAvailable` (1) | Complemento de Compose **2.2.10 → 2.4.21** | El complemento 2.2.10 está alineado con el KGP incorporado por AGP 9.5.3. El salto requiere validar juntos KGP, el compilador de Compose y los metadatos de Kotlin |

[Lifecycle](https://developer.android.com/jetpack/androidx/releases/lifecycle) · [Core y compatibilidad de lint](https://developer.android.com/jetpack/androidx/releases/core#1.19.1) · [Mapa del BOM](https://developer.android.com/develop/ui/compose/bom/bom-mapping?from=2026.09.00&to=2026.11.01) · [Requisitos de SDK de Compose](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler#compilesdk_and_android_gradle_plugin_compatibility) · [POM de Coroutines Core JVM 1.11.0](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.11.0)

## Adaptación responsiva del 29 de noviembre de 2026

En Medium Phone API 37 en vertical, la fila desplazable exigía al menos 450 dp para cinco pestañas de 90 dp. El perfil de 1080 × 2400 px a 420 dpi ofrece nominalmente 411 × 914 dp. En horizontal, la columna centrada seguía limitada a 640 dp, frente a un ancho nominal de 914 dp.

- **Navegación.** `PantallaClinica.kt` mide el ancho útil de la fila y las etiquetas con la tipografía y escala activas. Usa `PrimaryTabRow` si caben las cinco y `PrimaryScrollableTabRow` en caso contrario. El relleno lateral es de 8 dp por lado y el objetivo táctil mantiene un mínimo de 48 dp. Ambas filas conservan `Tab`, la selección, la respuesta visual y la función de navegación compartida con el menú. Los márgenes laterales seguros se consumen antes de medir.
- **Contenido.** A partir de aproximadamente **816 dp útiles** después de los márgenes del sistema, la pantalla reserva 16 dp de margen por lado, 240 dp para el resumen, 24 dp de separación y al menos 520 dp para la sección activa. El panel principal crece hasta 640 dp. Con menos ancho, se mantiene el orden vertical de progreso, resumen y sección. Se reposicionan los mismos nodos dentro de un único desplazamiento vertical, bajo el mismo `AnimatedVisibility` y `SaveableStateProvider`. Así se mantienen el estado de los campos y la consulta asociada a la sección sin que el ancho sea una clave de reinicio. El ajuste por teclado se conserva.
- **Regresión.** `ClinicaComposeTest` conserva el recorrido de compra y el acceso a Agenda para ambas filas. `NavegacionSemana6Test` comprueba cinco etiquetas visibles sin recorte a escala normal, acceso al deslizar a 300 dp, fuente ampliada, sincronización de menú y pestañas, colocación lateral, borrador, carrito, cliente seleccionado y pedido expandido. Las pruebas de progreso verifican que un cambio de ancho conserve la carga y que cada consulta se solicite una sola vez en ese recorrido. Los fundidos tienen comprobaciones para ambas distribuciones. El redimensionamiento automatizado modifica el espacio en dp en una misma composición. La prueba de giro real y teclado se realiza en los AVD.

| Comprobación de esta revisión | Resultado |
|---|---|
| Fase A | Compilaron por separado la app y las pruebas de navegación con Kotlin y el complemento de Compose de la configuración congelada. El ajuste de las cinco etiquetas en los dos AVD requiere ejecutar las pruebas instrumentadas. |
| Compilación de fuentes después de la fase B | Compilaron las fuentes Kotlin de app y pruebas unitarias e instrumentadas. |
| JUnit directo | **62/62**. 16 de app compiladas en esta intervención y 39 de datos y 7 de utilidades ejecutadas desde las clases locales de esos módulos. |
| Gradle `test`, `assembleDebug`, `lintDebug` | El Wrapper se detuvo al abrir el bloqueo de su caché. Con la distribución instalada y una caché aislada, Gradle no pudo conectarse a su daemon. Los resultados de lint y ensamblado del 28 de noviembre corresponden a 4C. |
| Instrumentación API 35 y 37 durante la implementación | El Wrapper se detuvo antes de ejecutar la tarea y ADB no pudo iniciar su servidor en esa sesión. Las corridas locales posteriores figuran en la corrección de regresiones y en los resultados definitivos. |
| Git | `git diff --check` pasó con los avisos de conversión LF/CRLF. Se verificó que el catálogo congelado conserva el mismo SHA-256. |

### Ejecución local y preservación por AVD

Desde la raíz del proyecto, en PowerShell local, ejecutar con JDK 25 y el SDK ya configurados.

```powershell
.\gradlew.bat test assembleDebug lintDebug
git diff --check
```

Abrir solamente **Pixel 6 API 35** en vertical y con escala de fuente normal. Ejecutar el bloque con `$api = '35'`. Después, cerrar ese AVD, iniciar **Medium Phone API 37** también en vertical y repetir con `$api = '37'`. El directorio de resultados conectados se reutiliza entre ejecuciones.

```powershell
$api = '35'
$adb = if ($env:ANDROID_HOME) {
    Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
} else {
    (Get-Command adb.exe -ErrorAction Stop).Source
}
& $adb devices -l
$apiActiva = & $adb shell getprop ro.build.version.sdk
if ($LASTEXITCODE -or "$apiActiva".Trim() -ne $api) { throw "Se esperaba un solo AVD con API $api" }
$inicio = Get-Date
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
$codigo = $LASTEXITCODE
$informes = @(Get-ChildItem app/build/outputs/androidTest-results/connected/debug -Recurse -File -Filter 'TEST*.xml' |
    Where-Object LastWriteTime -ge $inicio)
if ($informes.Count) {
    $destino = New-Item -ItemType Directory -Force "build/validation/semana-6/adaptacion-responsiva/api-$api"
    $informes | Copy-Item -Destination $destino.FullName
}
if ($codigo) { throw "La instrumentación de API $api terminó con código $codigo" }
if (!$informes.Count) { throw "No se generaron XML nuevos para API $api" }
```

En ambos AVD, verificar las cinco pestañas y la ausencia de recortes con escala normal. En API 37, probar horizontal con un borrador y el teclado visible, volver a vertical y verificar el borrador, la sección, el cliente, el carrito y el historial. Repetir Agenda con fuente ampliada y verificar que se pueda alcanzar por desplazamiento y por menú.

## Corrección de regresiones de la adaptación responsiva

La primera corrida local del **29 de noviembre** en Medium Phone API 37 registró **16/18** aprobadas, dos fallos, cero errores y cero omisiones. El [XML original](evidencias/semana-6/informes/primera-corrida-api-37/) se preservó antes de repetir las comprobaciones. Su SHA-256 es `7151238D90B919A104D647FCCAF8E37DF0CCD5AFEC27F8B0CC3552CD398B6D5E`. Los XML unitarios locales de esa versión registraron **62/62** y el XML de lint, **0 errores y 7 advertencias de versión** (cinco `GradleDependency` y dos `NewerVersionAvailable`).

| Hallazgo | Causa y corrección |
|---|---|
| Historial. `performScrollTo()` falla en la pestaña Pedidos. | El objeto era la pestaña de la barra superior. Con `PrimaryTabRow` ya está a la vista y no tiene un ancestro con acción semántica de desplazamiento. La prueba arrastraba una premisa de la fila anterior. Ahora busca la pestaña por su etiqueta de prueba, se desplaza solo si no está visible y comprueba visibilidad y selección al pulsar. Se conservaron el desplazamiento del contenido y todas las comprobaciones de historial, importes, stock, carrito y recreación. El fallo de la pestaña por sí solo no indica una pérdida de accesibilidad del contenido. |
| Pestañas. La aserción de Clientes informa desborde al consultar el texto simple. | Se verificó en Foundation 1.12.1 que la acción semántica de `Text(String)` reconstruye un `MultiParagraph` a partir de las restricciones previas y lo combina con el tamaño del layout original. El XML agrupaba en un solo mensaje la ausencia de resultado y el desborde, por lo que no permite confirmar truncamiento visual. Las etiquetas usan ahora `Text(AnnotatedString)`, cuya acción devuelve el resultado real del layout en caché. La medición previa y el texto renderizado usan el mismo estilo de una línea y sin ajuste automático. La prueba requiere escala 1, dimensiones táctiles de 48 dp, ancho suficiente, una sola línea completa dentro de la celda y ausencia de desborde y elipsis. Registra el tamaño efectivo por etiqueta en logcat con la etiqueta `PestanasClinicaTest`. |

Material 3 reparte el ancho disponible de la fila fija en cinco celdas iguales. El `Tab` de contenido personalizado aplica únicamente el relleno explícito de 8 dp por lado al texto. Para 1080 px útiles a 420 dpi, el cálculo nominal da **216 px por celda (~82 dp)** y **174 px de ancho textual (~66 dp)**. El ancho real se mide después de los márgenes seguros. El XML fallido carece de medidas de los glifos, por lo que la confirmación del ajuste real y el registro de esas medidas corresponden a la nueva corrida en los AVD.

### Avisos de compilación y empaquetado

| Aviso observado en el registro local | Tratamiento |
|---|---|
| `createAndroidComposeRule` obsoleto en las dos clases de pruebas | Se mantiene la API actual. La migración a v2 cambiaría la planificación de corrutinas y queda fuera de esta corrección. |
| `libandroidx.graphics.path.so` | Gradle informó que no pudo eliminar símbolos y empaquetó la biblioteca tal como estaba. |
| `sun.misc.Unsafe::arrayBaseOffset` | El JDK identificó `com.google.protobuf.UnsafeUtil` de protobuf-java 3.25.5 como origen. |

Los tres avisos se archivaron por separado en el registro local. Los informes de lint de la primera corrida y de la definitiva registran las mismas siete advertencias de versión.

### Verificación de la corrección

Se compilaron directamente las fuentes Kotlin de la aplicación y de ambas clases instrumentadas. JUnit directo aprobó **62/62** unitarias. En la ejecución local posterior, **los dos casos corregidos aprobaron en ambos AVD** y la instrumentación alcanzó **18/18 por AVD**. La primera corrida se conserva en `2026-11-29-primera-corrida/`.

El logcat de la corrida definitiva de Pixel 6 registra celdas de **216 × 126 px**, equivalentes aproximadamente a **82 × 48 dp**, con **174 px** de ancho útil por etiqueta. Las cinco etiquetas se renderizaron en una línea, con escala de fuente 1×. La más ancha, «Productos», ocupó **169 px**.

## Validación manual definitiva

| Comprobación observada en Medium Phone API 37 | Resultado |
|---|---|
| Orientación vertical con fuente normal | Las cinco pestañas se visualizaron completas. |
| Orientación horizontal | Se observaron dos paneles, con el resumen lateral y la sección activa en el panel principal. |
| Menú en horizontal | Se accedió a las cinco opciones, con sus íconos y la marca de selección. [Captura horizontal](evidencias/semana-6/s6-09-configuracion-alternativa.png). |
| Escala máxima de fuente del sistema | La navegación se adaptó a la escala ampliada. |
| Formulario con teclado virtual abierto | El formulario conservó el desplazamiento y permitió visualizar sus campos. |
| Tres escalas de animación del sistema desactivadas | La navegación siguió funcionando correctamente. |
| Restablecimiento de ajustes | Se restauraron los valores originales de fuente y de las tres escalas de animación. |

En orientación horizontal, con la escala máxima de fuente del sistema y el teclado virtual desplegado, el espacio vertical disponible se reduce considerablemente. No obstante, el formulario conserva su capacidad de desplazamiento y permite visualizar sus campos. Se registra como limitación de usabilidad.

La conservación de borrador, carrito, cliente y pedido expandido se acredita con las pruebas automatizadas de redimensionamiento o recreación. La validación manual consignada no abarca la conservación del borrador durante un giro.

## Correspondencia con la pauta

La [matriz final de cumplimiento](contraste-pauta-semana-6.md#matriz-final-de-cumplimiento) vincula los seis criterios con la implementación, los resultados y las capturas inspeccionadas.

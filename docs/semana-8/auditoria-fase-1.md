# Informe de auditoría de Fase 1

## Objetivo y alcance

La Fase 1 de la Semana 8 tuvo carácter exclusivamente diagnóstico: establecer una línea base técnica y funcional verificable antes de introducir nuevas funcionalidades. Durante la fase no se modificó código productivo, pruebas, dependencias, manifiestos, configuración Gradle ni recursos, y no se crearon commits. La única escritura autorizada fue la creación de la rama local `semana-8`.

Este informe consolida los resultados de la fase. Los detalles se documentan en:

- [Arquitectura de partida](arquitectura-partida.md)
- [Inventario funcional](inventario-funcional.md)
- [Inventario de pruebas](inventario-pruebas.md)
- [Hallazgos](hallazgos.md)
- [Entorno verificado](entorno.md)
- [Resultados de validación](resultados-validacion.md)

## Estado del repositorio

| Elemento | Estado inicial | Estado al cierre de Fase 1 |
|---|---|---|
| Rama | `main` | `semana-8` (local, creada desde `main`) |
| HEAD | `bf11d5a85525f62c056277754859d5153990d675` | Sin cambios |
| Árbol Git | `8b832ce23a5ccf3808f91dcad27720d06bffbec6` | Sin cambios |
| Árbol de trabajo | Limpio | Limpio, sin archivos no rastreados |
| `origin` | `https://github.com/STGO-SV/veterinaria-kotlin-PMY2201.git` | Sin cambios |

- Ramas locales y remotas: `main`, `semana-5`, `semana-6` y `semana-7`, cada una con su referencia remota; `origin/HEAD` apunta a `origin/main`.
- `git ls-remote origin` confirmó que las referencias remotas coinciden con las locales. `git fetch --dry-run` no informó cambios.
- `semana-7` es ancestro de `main` y `git rev-list --left-right --count main...semana-7` devuelve `0 0`: `main` incorpora exactamente el estado final de `semana-7`.
- No existen etiquetas, entradas de stash ni worktrees adicionales.
- Historial lineal de siete commits, desde `0607ceb` (Semana 5) hasta `bf11d5a` (04/12/2026).
- Se cumplieron las condiciones para crear `semana-8` (rama `main` existente, árbol limpio, sin divergencias, rama inexistente). Se creó con `git switch -c semana-8 main` y no se publicó.

## Configuración y dependencias

| Elemento | Valor |
|---|---|
| Gradle Wrapper | 9.6.0 |
| Android Gradle Plugin | 9.5.3 |
| Kotlin y compilador Compose | 2.2.10 |
| Compose BOM | 2026.09.00 (resuelve Compose UI 1.12.1 y Material 3 1.4.0) |
| Activity Compose | 1.13.0 |
| Lifecycle (runtime-ktx, viewmodel, runtime-compose) | 2.10.0 |
| Coroutines | 1.10.2 |
| Core KTX | 1.19.1 |
| Desugaring | `desugar_jdk_libs` 2.1.5 |
| Pruebas | JUnit 4.13.2, Kotlin Test 2.2.10, AndroidX Test JUnit 1.3.0, Espresso 3.7.0, Compose UI Test JUnit4 |
| `compileSdk` / `targetSdk` / `minSdk` | 37 / 37 / 23 |
| Bytecode | Java 11 en los tres módulos |
| `applicationId` y `namespace` | `cl.duoc.veterinariaapp` |
| Módulos | `:app`, `:datos`, `:utilidades` |
| Navegación, persistencia, WorkManager, inyección | No se declaran dependencias de Navigation, Room, DataStore, WorkManager ni Hilt |
| `buildConfigField` | `LATENCIA_DEMO_MS`, activado con `-PdemostrarProgreso=true` |
| `gradle.properties` | `org.gradle.configuration-cache=true`, `-Xmx2048m` |
| CI/CD | No existe |

Las versiones se tomaron de `gradle/libs.versions.toml`, de `app/build.gradle.kts` y de la resolución efectiva (`gradlew buildEnvironment` y `:app:dependencies --configuration debugRuntimeClasspath`). No se detectaron dependencias redundantes ni conflictos de resolución; las advertencias de versiones se registran en [H8](hallazgos.md#h8).

## Componentes nativos Android

| Componente | Implementación actual | Preparación para ampliaciones |
|---|---|---|
| Activity | Una Activity propia, `MainActivity`: entrada `MAIN`/`LAUNCHER`, `exported=true`, modo de lanzamiento estándar, `windowSoftInputMode=adjustResize`, `enableEdgeToEdge()` | La sesión está en `Application` y es compartible entre Activities; la selección de cliente no lo es ([H2](hallazgos.md#h2)) |
| Service | No existen Services, Foreground Services, servicios vinculados, WorkManager, notificaciones ni canales | Implementación desde cero |
| Content Provider | Ninguno propio. `androidx.startup.InitializationProvider` aportado por bibliotecas, no exportado. Sin FileProvider | `:datos` es independiente de Android; sin persistencia no hay datos duraderos que exponer ([H1](hallazgos.md#h1)) |
| Broadcast Receiver | Ninguno propio. `androidx.profileinstaller.ProfileInstallReceiver` aportado por bibliotecas, exportado y protegido por `android.permission.DUMP`. Sin registros dinámicos | Implementación desde cero |
| Intents | Solo el filtro `MAIN`/`LAUNCHER`. No hay Intents explícitos o implícitos, `PendingIntent`, deep links ni recepción de datos externos | Implementación desde cero, con validación de entradas |

La fuente es el manifiesto de `app/src/main` y el manifiesto combinado de la variante debug. El código productivo no contiene referencias a `Intent`, `PendingIntent`, `Service`, `BroadcastReceiver`, `ContentProvider` ni `NotificationManager`.

## Interfaz de usuario

- Material 3 con esquemas de color claro y oscuro definidos en `PantallaClinica.kt`; el tema XML hereda de `android:Theme.Material.Light.NoActionBar`.
- Componentes usados: `Scaffold`, `Surface`, `Card`, `Column`, `Row`, `Box`, `BoxWithConstraints`, `Layout` personalizado, `Text`, `Button`, `OutlinedButton`, `TextButton`, `OutlinedTextField`, `RadioButton`, `PrimaryTabRow`, `PrimaryScrollableTabRow`, `DropdownMenu`, `AlertDialog` y `LinearProgressIndicator`. No se usan `LazyColumn`, `LazyRow` ni `Image`.
- Responsividad: `DistribucionClinica` cambia a dos paneles cuando el ancho disponible alcanza aproximadamente 784 dp; las pestañas pasan a desplazables cuando no caben; se aplican insets de `safeDrawing` e `imePadding`.
- Accesibilidad: encabezados semánticos, `liveRegion` en mensajes y resumen, descripciones en botones de producto, `selectableGroup` en la selección de clientes, altura mínima de 48 dp en pestañas y textos en `strings.xml`.
- Preservación de estado: `rememberSaveable`, `rememberSaveableStateHolder` y estado en ViewModels; cubierta por pruebas de recreación, rotación y redimensionamiento.
- Separación: los composables reciben estado y callbacks; la lógica de negocio reside en ViewModels y en `:datos`.
- Observaciones: listas sin composición diferida ([H6](hallazgos.md#h6)); `PantallaClinica.kt` concentra 513 líneas.

No se rediseñó la interfaz.

## Persistencia y estado compartido

| Aspecto | Situación observada |
|---|---|
| Almacenamiento | Exclusivamente en memoria, en `ClinicaVeterinaria` |
| Tras cerrar la Activity | Los datos se conservan mientras el proceso siga vivo |
| Tras finalizar el proceso | Se pierden todos los datos |
| Repositorio compartido | Una instancia creada en `VeterinariaApplication` e inyectada mediante la fábrica |
| Sincronización de ViewModels | Recolección de `revision: StateFlow<Long>` y relectura del contrato |
| Cambios de configuración | Estado conservado por ViewModels y `rememberSaveable` |
| Consistencia transaccional | `confirmarPedido` se ejecuta dentro del monitor de la sesión y valida antes de mutar |

Riesgos ante múltiples Activities: duplicación de ViewModels y de la selección de cliente, observadores de `revision` por cada Activity activa, pérdida de la selección al cambiar de Activity y bloqueo de la interfaz si otros componentes retienen el monitor ([H2](hallazgos.md#h2), [H3](hallazgos.md#h3)). No se identificó duplicación de repositorios, porque la instancia es única por proceso.

## Seguridad

| Aspecto | Resultado |
|---|---|
| Permisos | Solo el permiso de firma `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` agregado por AndroidX; no se declara `INTERNET` |
| Componentes exportados | Ver [H12](hallazgos.md#h12) |
| Configuración de red y tráfico no cifrado | No aplica; no hay acceso a red |
| Almacenamiento de información sensible | No existe almacenamiento persistente |
| Credenciales en el código | No se encontraron |
| Registros con datos personales | No se usa `android.util.Log` ni `println` en código productivo |
| Copias de seguridad | Ver [H5](hallazgos.md#h5) |
| Entradas externas | No se reciben |
| Archivos locales | `local.properties`, `.idea/`, `.gradle/`, `.kotlin/` y `build/` excluidos por `.gitignore` |

## Documentación existente

- `README.md` y `docs/arquitectura-mvvm.md` coinciden con el código del commit auditado. El encabezado del README identifica la Semana 7.
- Los 84 enlaces relativos de `README.md`, `docs/*.md` y los índices de evidencias resuelven a archivos existentes. No se encontraron rutas absolutas del equipo.
- Los informes de Semana 5, 6 y 7 se conservan como documentación histórica.
- Será necesario actualizar el README y la documentación de arquitectura cuando se incorporen nuevos componentes; el README aún no enlaza este directorio.

## Preparación para futuras ampliaciones

Esta sección contiene inferencias técnicas y recomendaciones; no son decisiones autorizadas.

- **Reutilizable:** la sesión con alcance de proceso, los contratos de repositorio, el mecanismo `revision`, el módulo `:datos` independiente de Android y la infraestructura de pruebas Compose.
- **Dependencias entre ampliaciones:** un Content Provider y un Service con utilidad real dependen de una fuente de datos duradera ([H1](hallazgos.md#h1)); múltiples Activities dependen de resolver el alcance de la selección de cliente ([H2](hallazgos.md#h2)).
- **Restricciones de plataforma a considerar:** permiso `POST_NOTIFICATIONS` en tiempo de ejecución desde API 33; canales de notificación desde API 26 (el `minSdk` es 23); declaración de `foregroundServiceType` para Foreground Services en versiones recientes; limitaciones de receivers declarados en el manifiesto para broadcasts implícitos desde API 26; indicación obligatoria de `RECEIVER_EXPORTED` o `RECEIVER_NOT_EXPORTED` al registrar receivers dinámicos con `targetSdk` 34 o superior. Estas restricciones deberán contrastarse con la documentación oficial de Android al diseñar cada componente.
- **Riesgos de seguridad:** exposición de correo y teléfono de clientes mediante un Content Provider; datos no validados recibidos por Intents implícitos o enlaces externos.
- **Riesgos de regresión:** las 19 pruebas instrumentadas suponen una única Activity; la sustitución de dependencias en pruebas depende de `VeterinariaApplication.dependencias`.
- **Pruebas previsiblemente necesarias:** navegación por Intents explícitos, envío y recepción de Intents implícitos, apertura por enlaces con datos válidos e inválidos, consultas al Content Provider con y sin permiso, ciclo de vida del Service, recepción de broadcasts y conservación de datos tras finalizar el proceso.

## Registro de comandos

Los comandos de Gradle se ejecutaron desde la raíz del repositorio. El registro original de sus códigos de retorno y duraciones se conserva en [`resumen-comandos.txt`](evidencias/registros/gradle/resumen-comandos.txt).

| Comando | Código | Duración | Registro |
|---|---:|---:|---|
| `git status`, `git remote -v`, `git branch -a -vv`, `git log --graph --all` | 0 | — | Salida de consola |
| `git fetch --dry-run origin`, `git ls-remote origin` | 0 | — | Salida de consola |
| `git merge-base --is-ancestor semana-7 main`, `git rev-list --left-right --count` | 0 | — | Salida de consola |
| `git switch -c semana-8 main` | 0 | — | Salida de consola |
| `./gradlew --version` | 0 | 2 s | [`00-version.txt`](evidencias/registros/gradle/00-version.txt) |
| `./gradlew :app:tasks --all` | 0 | 45 s | [`01-tasks.txt`](evidencias/registros/gradle/01-tasks.txt) |
| `./gradlew :app:assembleDebug :datos:assemble :utilidades:assemble` | 0 | 25 s | [`02-assembleDebug.txt`](evidencias/registros/gradle/02-assembleDebug.txt) |
| `./gradlew :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses` | 0 | 3 s | [`03-compileTests.txt`](evidencias/registros/gradle/03-compileTests.txt) |
| `./gradlew :app:assembleDebugAndroidTest` | 0 | 5 s | [`04-androidTestApk.txt`](evidencias/registros/gradle/04-androidTestApk.txt) |
| `./gradlew :app:compileReleaseKotlin` | 0 | 25 s | [`05-compileRelease.txt`](evidencias/registros/gradle/05-compileRelease.txt) |
| `./gradlew :app:testDebugUnitTest --rerun :datos:test --rerun :utilidades:test --rerun --continue` | 0 | 7 s | [`06-unitTests.txt`](evidencias/registros/gradle/06-unitTests.txt) |
| `./gradlew :app:lintDebug --rerun --continue` | 0 | 45 s | [`07-lint.txt`](evidencias/registros/gradle/07-lint.txt) |
| `emulator -avd Pixel_6_API_35 -no-snapshot -read-only -no-boot-anim -no-audio` | 0 | Arranque en unos 30 s | [`emulador-pixel-6-api-35.txt`](evidencias/registros/emulador/emulador-pixel-6-api-35.txt) |
| `./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` (API 35) | 0 | 95 s | [`08-connected35.txt`](evidencias/registros/gradle/08-connected35.txt) |
| `adb install -r`, `am start -W`, `input tap`, `uiautomator dump`, `screencap`, `logcat` (API 35) | 0 | — | [Ejecución API 35](evidencias/README.md) |
| `emulator -avd Medium_Phone_API_37.0 -no-snapshot -read-only -no-boot-anim -no-audio` | 0 | Arranque en unos 52 s | [`emulador-medium-phone-api-37.txt`](evidencias/registros/emulador/emulador-medium-phone-api-37.txt) |
| `./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false` (API 37) | 0 | 149 s | [`09-connected37.txt`](evidencias/registros/gradle/09-connected37.txt) |
| `adb install -r`, `am start -W`, `input tap`, `uiautomator dump`, `screencap`, `logcat` (API 37) | 0 | — | [Ejecución API 37](evidencias/README.md) |
| `adb emu kill` (después de cada dispositivo) | 0 | — | Salida de consola |
| `./gradlew … --rerun-tasks` (compilación completa) | 0 | 40 s | [`10-fullRebuild.txt`](evidencias/registros/gradle/10-fullRebuild.txt) |
| `./gradlew buildEnvironment`, `./gradlew :app:dependencies --configuration debugRuntimeClasspath` | 0 | — | Salida de consola |

Los registros marcados como «Salida de consola» no se guardaron en archivos ([artefactos no disponibles](resultados-validacion.md#artefactos-no-disponibles)).

## Integridad al cierre de Fase 1

`git status --short`, `git diff --stat`, `git diff --check` y `git diff --cached --stat` no produjeron salida. HEAD y el árbol coincidieron con los valores iniciales, la rama activa era `semana-8` y `git ls-remote` no mostraba esa rama en el remoto. No se crearon commits, no se publicaron cambios y los archivos generados quedaron en directorios `build/` excluidos del control de versiones.

## Dictamen

**Línea base validada**, con el fundamento expuesto en [Resultados de validación](resultados-validacion.md#dictamen).

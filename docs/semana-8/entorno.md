# Entorno verificado

Configuración comprobada el 10/12/2026 durante la Fase 1. Las rutas propias del equipo se expresan mediante variables de entorno.

## Herramientas

| Componente | Versión o configuración verificada | Origen de la comprobación |
|---|---|---|
| Sistema operativo | Windows 11 Home 10.0.26300 | `cmd /c ver`, `gradlew --version` |
| Shell | GNU bash 5.3 (Git Bash) | `bash --version` |
| Git | 2.56.1.windows.2, `core.autocrlf=true` en la configuración del sistema | `git --version`, `git config` |
| JDK del lanzador de Gradle | OpenJDK 21.0.12 (Microsoft) en `JAVA_HOME` | `java -version` |
| JVM del daemon de Gradle | Toolchain Java 25 definida en `gradle/gradle-daemon-jvm.properties`; Adoptium 25.0.3 ya presente en la caché de Gradle | `gradlew --version` |
| Gradle Wrapper | 9.6.0, con `distributionSha256Sum` | [`00-version.txt`](evidencias/registros/gradle/00-version.txt) |
| Android Gradle Plugin | 9.5.3 | `gradlew buildEnvironment` |
| Kotlin Gradle Plugin y compilador Compose | 2.2.10 | `gradlew buildEnvironment` |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk`, configurado en `local.properties` (no versionado) | Inspección de directorios |
| Plataforma y build-tools | android-37.0; build-tools 36.0.0 | Inspección de directorios |
| Platform Tools (ADB) | ADB 1.0.41, versión 37.0.3 | `adb version` |
| Android Emulator | 37.3.10.0 | `emulator -version` |
| Imágenes de sistema | android-35 `google_apis` x86_64; android-37.0 `google_apis_playstore` x86_64 | Inspección de directorios |
| Command-line tools | No instaladas (`sdkmanager` y `avdmanager` no disponibles) | Inspección de directorios |
| Android Studio | 2026.2.2 instalado | `product-info.json` |

`adb` y `emulator` no están en `PATH`; se invocaron con su ruta dentro del SDK.

## Dispositivos virtuales

| AVD | Android | API | Imagen | Pantalla | Uso en Fase 1 |
|---|---|---:|---|---|---|
| `Pixel_6_API_35` | 15 | 35 | `google_apis`, x86_64 | 1080 × 2400, 420 dpi | Pruebas instrumentadas y ejecución |
| `Medium_Phone_API_37.0` | 17 | 37 | `google_apis_playstore`, x86_64 | 1080 × 2400, 420 dpi | Pruebas instrumentadas y ejecución |

No había dispositivos físicos conectados. Ambos emuladores se ejecutaron por separado con el número de serie `emulator-5554`; la identidad del AVD se comprobó con `adb emu avd name` y consta en los informes XML y en `device-info.pb`.

## Capacidades comprobadas

Todas las operaciones siguientes se ejecutaron de forma autónoma, sin intervención del operador: comandos Git, tareas Gradle, compilación, pruebas unitarias, pruebas instrumentadas, Android Lint, comandos ADB, inicio y detención de emuladores, instalación de APK, capturas de pantalla, volcado de la jerarquía de interfaz y consulta de Logcat.

## Procedimiento de reproducción

Desde la raíz del repositorio, con el SDK configurado en `local.properties`:

```bash
./gradlew :app:assembleDebug :app:compileDebugUnitTestKotlin :datos:testClasses :utilidades:testClasses :app:assembleDebugAndroidTest :app:compileReleaseKotlin --rerun-tasks
./gradlew :app:testDebugUnitTest --rerun :datos:test --rerun :utilidades:test --rerun --continue
./gradlew :app:lintDebug --rerun --continue
```

Cada emulador se inició sin cargar ni guardar instantáneas y en modo de solo lectura, para no alterar los datos persistentes del AVD:

```bash
"$LOCALAPPDATA/Android/Sdk/emulator/emulator" -avd Pixel_6_API_35 -no-snapshot -read-only -no-boot-anim -no-audio
```

Una vez que `adb shell getprop sys.boot_completed` devolvió `1`:

```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

El mismo procedimiento se repitió con `Medium_Phone_API_37.0`, después de detener el primer emulador con `adb emu kill`. Los informes de `app/build/outputs/androidTest-results/connected/debug/` se copiaron entre ambas corridas, porque cada ejecución reemplaza el contenido de ese directorio.

En Git Bash, los comandos `adb shell` con rutas del dispositivo requieren `MSYS_NO_PATHCONV=1` para evitar la conversión automática de rutas.

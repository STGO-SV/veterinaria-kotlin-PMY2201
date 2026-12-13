# Contenido previsto del entregable ZIP

Este documento define qué archivos y directorios integrarán el ZIP académico. El ZIP todavía no se genera. Todas las rutas son relativas a la raíz del proyecto, y la selección parte de los archivos versionados en Git.

## Se incluye

| Ruta | Contenido |
|---|---|
| `README.md` | Punto de entrada para la evaluación |
| `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Configuración Gradle del proyecto |
| `gradlew`, `gradlew.bat`, `gradle/` | Gradle Wrapper (incluido `gradle-wrapper.jar`), catálogo de versiones y JVM del daemon |
| `.gitattributes`, `.gitignore` | Normalización de finales de línea y exclusiones habituales |
| `app/build.gradle.kts`, `app/src/` | Aplicación: código, recursos Android, manifiesto, pruebas unitarias (`test`) e instrumentadas (`androidTest`) |
| `app/schemas/` | Esquemas Room 1, 2 y 3, necesarios para las pruebas de migración |
| `datos/` | Módulo JVM de dominio, con sus pruebas |
| `utilidades/` | Módulo JVM de validación y formato, con sus pruebas |
| `consumidor-pedidos/` | Aplicación auxiliar de prueba del Content Provider |
| `docs/entrega/` | Documentación académica consolidada, evidencias seleccionadas (incluidas las del dispositivo físico, `evidencias/telefono-android/`) y su manifiesto |
| `docs/semana-8/herramientas/` (`*.py` y `README.md`) | Procedimientos ADB necesarios para reproducir la integración externa y sus dependencias locales |

## Se excluye

| Ruta o patrón | Motivo |
|---|---|
| Archivos locales de instrucciones y configuración de herramientas de desarrollo | No forman parte del proyecto y están excluidos del control de versiones |
| `.git/` | Historial del repositorio, disponible en Git |
| `local.properties`, `.idea/`, `*.iml` | Configuración local del equipo; Android Studio regenera `local.properties` con la ruta del SDK |
| `.gradle/`, `.kotlin/`, `build/` y `*/build/` | Cachés y salidas de compilación |
| `__pycache__/` | Caché de Python |
| `docs/semana-8/` (salvo `herramientas/`) | Archivo de auditoría de las Fases 1 a 8: informes por fase, registros completos, diagnósticos, ejecuciones descartadas y evidencias originales. Las evidencias pertinentes están copiadas en `docs/entrega/evidencias/` |
| `docs/evidencias/`, `docs/*.md` fuera de `docs/entrega/` | Documentación y evidencias de Semanas 5 a 7, superadas por la versión final |
| Credenciales, claves privadas o almacenes de claves | No existen en el repositorio; la firma de depuración es local de cada equipo |
| Pautas o rúbricas institucionales | No se versionan ni se redistribuyen |

## Condiciones verificadas

- Los archivos incluidos permiten compilar y probar el proyecto con la configuración ordinaria del SDK de Android. Ningún archivo Gradle hace referencia a `docs/`.
- Los enlaces del README principal y de `docs/entrega/` apuntan solo a rutas incluidas.
- Los procedimientos de `docs/semana-8/herramientas/` importan únicamente módulos de la misma carpeta y de la biblioteca estándar de Python.
- `docs/entrega/evidencias/manifiesto-sha256.txt` permite verificar la integridad de las evidencias seleccionadas después de la extracción.

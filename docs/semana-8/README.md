# Semana 8: línea base técnica

Este directorio documenta la auditoría técnica de la Fase 1 de la Semana 8 y la línea base sobre la que se desarrollarán las ampliaciones posteriores. La fase fue exclusivamente diagnóstica: no se modificó código productivo, pruebas, dependencias, manifiestos ni configuración Gradle.

## Referencia

| Elemento | Valor |
|---|---|
| Rama | `semana-8`, creada localmente desde `main` |
| Commit productivo auditado | `bf11d5a85525f62c056277754859d5153990d675` |
| Árbol Git auditado | `8b832ce23a5ccf3808f91dcad27720d06bffbec6` |
| Relación con iteraciones anteriores | `main`, `semana-7` y `origin/main` apuntaban al mismo commit, sin divergencias |
| Fecha de las ejecuciones | 10/12/2026, entre 12:45 y 13:06, hora de Chile continental (UTC−03:00) |

Los documentos de esta carpeta son vigentes para la línea base indicada. La documentación de iteraciones anteriores, en [`docs/`](../) y [`docs/evidencias/`](../evidencias/), se conserva sin cambios como registro histórico.

## Resultado

| Comprobación | Resultado |
|---|---|
| Compilación completa (`--rerun-tasks`) | 86 tareas ejecutadas, código de retorno 0 |
| Pruebas unitarias | 69 aprobadas de 69, en 11 suites |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 19 aprobadas de 19 |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 19 aprobadas de 19 |
| Android Lint, variante debug | 0 errores, 8 advertencias |
| Ejecución de la aplicación en ambos emuladores | Arranque correcto, cinco secciones navegadas, sin excepciones en Logcat |

**Dictamen: línea base validada.** El fundamento y las limitaciones se encuentran en [Resultados de validación](resultados-validacion.md).

## Documentos

| Documento | Contenido |
|---|---|
| [Informe de auditoría de Fase 1](auditoria-fase-1.md) | Alcance, estado del repositorio, configuración, componentes Android, interfaz, persistencia, seguridad, documentación, preparación para ampliaciones y registro de comandos. |
| [Arquitectura de partida](arquitectura-partida.md) | Módulos, capas, contratos, ViewModels, flujo de estado y diagrama. |
| [Inventario funcional](inventario-funcional.md) | Funcionalidades existentes, componentes y estado de implementación. |
| [Inventario de pruebas](inventario-pruebas.md) | Suites, casos y clasificación de las pruebas existentes. |
| [Hallazgos](hallazgos.md) | Hallazgos H1 a H12 con evidencia, severidad y recomendación. |
| [Entorno verificado](entorno.md) | Herramientas, versiones, capacidades y procedimiento de reproducción. |
| [Resultados de validación](resultados-validacion.md) | Resultados por comprobación y dispositivo, limitaciones y artefactos no disponibles. |
| [Evidencias de Fase 1](evidencias/README.md) | Índice de artefactos preservados, procedencia, tratamiento y manifiesto SHA-256. |

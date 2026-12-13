# Semana 8: línea base técnica

Este directorio documenta la auditoría técnica de la Fase 1 de la Semana 8 y la línea base sobre la que se desarrollarán las ampliaciones posteriores. La Fase 2, que incorpora la persistencia local con Room, se documenta en [`fase-2/`](fase-2/README.md), la Fase 3, que incorpora Activities e Intents, en [`fase-3/`](fase-3/README.md), la Fase 4, que incorpora la agenda veterinaria, en [`fase-4/`](fase-4/README.md), la Fase 4B, que corrige la navegación entre tareas, en [`fase-4b/`](fase-4b/README.md), la Fase 5, que incorpora el Service de avisos de pedidos y el receptor de alimentación, en [`fase-5/`](fase-5/README.md), la Fase 6, que incorpora el Content Provider de pedidos, en [`fase-6/`](fase-6/README.md), la Fase 7, que completa los requisitos de interfaz, en [`fase-7/`](fase-7/README.md), y la Fase 8, que valida el producto terminado, en [`fase-8/`](fase-8/README.md); el contenido de esta página y de los documentos de Fase 1 se conserva como registro histórico de la línea base. La fase fue exclusivamente diagnóstica: no se modificó código productivo, pruebas, dependencias, manifiestos ni configuración Gradle.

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
| Pruebas unitarias | 69 aprobadas de 69, en 9 suites[^suites] |
| Pruebas instrumentadas, Pixel 6 API 35 (Android 15) | 19 aprobadas de 19 |
| Pruebas instrumentadas, Medium Phone API 37.0 (Android 17) | 19 aprobadas de 19 |
| Android Lint, variante debug | 0 errores, 8 advertencias |
| Ejecución de la aplicación en ambos emuladores | Arranque correcto, cinco secciones navegadas, sin excepciones en Logcat |

**Dictamen: línea base validada.** El fundamento y las limitaciones se encuentran en [Resultados de validación](resultados-validacion.md).

[^suites]: Corrección documental registrada en Fase 2: el texto original indicaba «11 suites». Los informes XML preservados corresponden a 9 suites unitarias; 11 es el total de suites si se suman las 2 instrumentadas, como consta en [Resultados de validación](resultados-validacion.md) y en el [Inventario de pruebas](inventario-pruebas.md). El resultado de 69 pruebas aprobadas no cambia.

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

## Fases posteriores

| Fase | Documento | Contenido |
|---|---|---|
| Fase 2 | [Persistencia local y estado compartido](fase-2/README.md) | Diseño, esquema, pruebas, validación, trazabilidad y evidencias de la incorporación de Room. |
| Fase 3 | [Activities, Intents e integración externa](fase-3/README.md) | Activity de detalle de pedidos, Intents explícito e implícito, enlace `veterinariaapp://pedidos`, validación de entradas externas, pruebas, validación y evidencias. |
| Fase 4 | [Agenda veterinaria y gestión persistente de citas](fase-4/README.md) | `AgendaActivity`, dominio y reglas de citas, persistencia y migración Room, corrección del enlace externo con otra Activity visible, resolución de H7, pruebas, validación, actualización desde Fase 3 y evidencias. |
| Fase 4B | [Corrección y estabilización de la navegación Android](fase-4b/README.md) | Diagnóstico y corrección de L8 (`MainActivity` duplicada al volver desde el ícono a una tarea creada por el enlace), pruebas A35 a A38, matriz de navegación N01 a N20 en ambos emuladores, validación y evidencias. |
| Fase 5 | [Service, notificaciones de pedidos y Broadcast Receiver](fase-5/README.md) | Estados de pedidos, `ServicioEstadoPedidos`, avisos locales con `POST_NOTIFICATIONS`, `ReceptorAlimentacion` y validación en ambos emuladores. |
| Fase 6 | [Content Provider e intercambio seguro de información](fase-6/README.md) | `ProveedorPedidos`, permiso `LEER_PEDIDOS` de nivel `signature` y consulta desde aplicaciones con identidad distinta. |
| Fase 7 | [Interfaz de usuario y responsividad](fase-7/README.md) | Brechas de interfaz resueltas: `Image` del logotipo, descripción, validación en tiempo real e historial en `LazyColumn`. |
| Fase 8 | [Validación integral del producto terminado](fase-8/README.md) | 102 instrumentadas por dispositivo, integración externa 38 de 38 en API 35 y resolución de I2 de Fase 5. |

# Validación de Semana 7 — VeterinariaApp

PMY2201 · Experiencia 3 · Forma B · Revisión documental del 4 de diciembre de 2026

## Resumen ejecutivo

La revisión productiva `e706d2c` separa las vistas Compose, tres ViewModels y un modelo Kotlin/JVM con repositorios específicos. Los XML de Gradle respaldan **88 casos automatizados distintos y 107 ejecuciones aprobadas**. Se incorporan nueve XML unitarios, dos instrumentados y uno de Android Lint, junto al manifiesto con su procedencia y SHA-256. Quince capturas documentan la arquitectura, el registro, la compra y el modo de demostración. Se añaden evidencias de orientación, tipografía y navegación en respuesta a la retroalimentación de Semana 6.

## Matriz de cumplimiento de Forma B

La tabla es una autoevaluación técnica de la pauta de Duoc UC. CL equivale a «Completamente logrado» y L a «Logrado».

| Criterio | Cumplimiento verificable | Respaldo directo | Nivel |
|---|---|---|---|
| 1. Identificación y organización MVVM | Tres módulos y responsabilidades distintas para modelo, vistas y ViewModels. | [settings.gradle.kts](../settings.gradle.kts) · [Arquitectura](arquitectura-mvvm.md) · [E01](evidencias/semana-7/estructura-modular.png), [E02a](evidencias/semana-7/viewmodel-app.png) y [E02b](evidencias/semana-7/viewmodel-datos.png). | **CL** |
| 2. Modelo, repositorios y SRP | El dominio encapsula stock, carrito, pedidos y reglas monetarias en una sesión independiente de Compose. | [Contratos](../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/repositorio/RepositoriosClinica.kt) · [Pruebas de compra](../datos/src/test/kotlin/cl/duoc/veterinariaapp/datos/CompraVeterinariaTest.kt) · [XML de compra](evidencias/semana-7/pruebas/unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml). | **CL** |
| 3. ViewModels, estados y eventos | Estados inmutables, acciones, cancelación y relectura coherente con la revisión. | [MainViewModel](../app/src/main/java/cl/duoc/veterinariaapp/MainViewModel.kt), [RegistroViewModel](../app/src/main/java/cl/duoc/veterinariaapp/RegistroViewModel.kt) y [ConsultaViewModel](../app/src/main/java/cl/duoc/veterinariaapp/ConsultaViewModel.kt) · [Pruebas de presentación](../app/src/test/java/cl/duoc/veterinariaapp/PresentacionClinicaTest.kt). | **CL** |
| 4. Vistas Compose y KISS | Vistas conectadas a estados y acciones, con navegación adaptativa y formatos de presentación. | [Ruta Compose](../app/src/main/java/cl/duoc/veterinariaapp/PantallaClinica.kt) · [Pruebas de navegación y progreso](../app/src/androidTest/java/cl/duoc/veterinariaapp/NavegacionSemana6Test.kt) · [E05](evidencias/semana-7/cliente-registrado.png) y [E11](evidencias/semana-7/historial-pedido.png). | **CL** |
| 5. SOLID y KISS globales | Inyección por constructor, contratos por consumidor y factoría manual sobre una sola sesión. | [Composición](../app/src/main/java/cl/duoc/veterinariaapp/VeterinariaApplication.kt) · [Pruebas de repositorios](../datos/src/test/kotlin/cl/duoc/veterinariaapp/datos/RepositoriosClinicaTest.kt). | **CL** |
| 6. Integración y funcionamiento | Registro, cotización, confirmación, stock, historial y resumen. Se comprobaron además orientación, recreación, navegación, fundidos, escala de fuente y progreso en pruebas automatizadas. | [Pruebas Compose](../app/src/androidTest/java/cl/duoc/veterinariaapp/ClinicaComposeTest.kt) · [XML Pixel 6 API 35](evidencias/semana-7/pruebas/instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml) y [XML Medium Phone API 37](evidencias/semana-7/pruebas/instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml) · [E09](evidencias/semana-7/pedido-confirmado.png) y [E10](evidencias/semana-7/catalogo-actualizado.png). | **CL** |
| 7. Documentación y entrega | Documentación, fuentes, capturas e informes accesibles mediante rutas relativas. El conjunto documenta los escenarios de Forma B. El ZIP corresponde a Fase 6 y carece de validación en este cierre. | [README](../README.md) · [Inventario visual](evidencias/semana-7/README.md) · [Manifiesto](evidencias/semana-7/pruebas/manifiesto-evidencias.md). | **L** |

## Arquitectura MVVM

`:datos` y `:utilidades` son módulos Kotlin/JVM independientes de Android y Compose. Los tres ViewModels reciben contratos específicos sobre la misma instancia de `ClinicaVeterinaria` administrada por `VeterinariaApplication`. La vista observa los `StateFlow` con el ciclo de vida de la actividad y comunica acciones mediante callbacks. El alta y la confirmación modifican la sesión, cuya revisión invalida las lecturas anteriores. Cada consumidor actualiza su proyección y `ConsultaVisible` descarta las lecturas obsoletas. La documentación de arquitectura incluye el mapa de módulos, la creación de dependencias y ambas secuencias de negocio. [Arquitectura y diagramas](arquitectura-mvvm.md)

## Aplicación de SOLID y KISS

| Principio | Aplicación y alcance |
|---|---|
| SRP | `Carrito` gestiona líneas, `Inventario` existencias e `Importes.kt` el cálculo. `ClinicaVeterinaria.confirmarPedido()` coordina la transacción sobre una sesión común. |
| OCP | La sesión recibe un `Clock` y una `Promocion` opcional. Las pruebas verifican elegibilidad y vencimiento. Un tipo de descuento distinto requeriría ampliar el modelo. |
| LSP | Los dobles de `RepositorioRegistro` y `RepositorioCatalogo` reproducen alta, error y reintento. Una implementación nueva debe conservar la revisión, la atomicidad y la identidad canónica que esperan los consumidores. |
| ISP | `RepositorioResumen`, `RepositorioRegistro` y `RepositorioCatalogo` responden a consumidores distintos. Registro reúne las operaciones relacionadas de clientes y pedidos. |
| DIP | Los ViewModels dependen de contratos. `DependenciasClinica` crea la instancia concreta en memoria y la entrega por constructor. |
| KISS | Tres módulos, una sesión y una revisión compartida. `ConsultaVisible` centraliza cancelación y reintento. La invalidación global puede provocar una relectura de proyecciones que mantienen el mismo valor. |

## Resultados técnicos e informes

| Verificación | Fecha | Aprobadas | Fallos | Errores | Omitidas | Respaldo |
|---|---|---:|---:|---:|---:|---|
| Unitarias convencionales de Gradle | 02/12/2026 | 69 | 0 | 0 | 0 | [Nueve XML por módulo](evidencias/semana-7/pruebas/README.md#pruebas-unitarias-con-gradle). |
| Instrumentadas en Pixel 6 API 35, Android 15 | 03/12/2026 | 19 | 0 | 0 | 0 | [XML de Pixel 6](evidencias/semana-7/pruebas/instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml). |
| Instrumentadas en Medium Phone API 37, Android 17 | 02/12/2026 | 19 | 0 | 0 | 0 | [XML de Medium Phone](evidencias/semana-7/pruebas/instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml). |
| **Total de ejecuciones** | | **107** | **0** | **0** | **0** | Los 19 casos instrumentados se repitieron en el segundo AVD. |

La distribución unitaria es 19 en `:app`, 43 en `:datos` y 7 en `:utilidades`. Ambos AVD ejecutaron 9 casos de `ClinicaComposeTest` y 10 de `NavegacionSemana6Test`. El total de casos distintos es **88**. Las corridas instrumentadas suman **38 ejecuciones**. JUnit directo, documentado en Fase 3, cubrió los mismos 69 casos unitarios.

Gradle ensambló ambos APK debug el 2 de diciembre. Se verificaron los identificadores `cl.duoc.veterinariaapp` y `cl.duoc.veterinariaapp.test`, compilación y destino API 37 y mínimo API 23. Android Lint convencional registró **0 errores y 8 advertencias de versiones** (cinco `GradleDependency` y tres `NewerVersionAvailable`). El manifiesto consigna procedencia, tareas, fecha, resultado y SHA-256 de cada XML. Las dos copias instrumentadas son idénticas a sus originales. En los unitarios y Lint se normalizaron únicamente metadatos locales. [Lint XML](evidencias/semana-7/pruebas/lint/lint-results-debug.xml) · [Manifiesto de evidencias](evidencias/semana-7/pruebas/manifiesto-evidencias.md) · [Informe histórico de Fase 2](validacion-semana-7-fase-2.md) · [Informe histórico de Fase 3](validacion-semana-7-fase-3.md)

## Evidencias funcionales

Las vistas, los textos y los estados visibles son compatibles con `e706d2c`. E05 acredita selección del cliente y actualización del resumen. E07 y E10 muestran existencias de 10 y 6 unidades. E08 y E11 muestran cuatro unidades con subtotal de $23.600 y descuento de $2.360. E09 confirma `PED-001` y muestra el carrito vacío. E11 registra el total histórico de $25.276 CLP y E12 muestra un cliente y un pedido. La secuencia de estados es coherente por lo visible. Cuando falta identificación de sesión se usa cada captura como evidencia del estado que muestra. E08b documenta una cotización independiente de seis unidades de alimento gato senior, con un subtotal de $48.000, un descuento de $4.800, un IVA de $8.208 y un total de $51.408 CLP. [Índice visual](evidencias/semana-7/README.md)

### Validación manual complementaria

| Escenario | Dispositivo y configuración | Procedimiento | Resultado observado y respaldo |
|---|---|---|---|
| Registro y selección | Emulador en vertical. Modelo, API, variante y escala de fuente sin registro. | Abrir Clientes, completar el formulario, dar de alta y seleccionar la ficha. | Resumen pasa de cero a un cliente y la ficha aparece seleccionada. [E03](evidencias/semana-7/inicio-antes.png), [E04](evidencias/semana-7/registro-cliente.png) y [E05](evidencias/semana-7/cliente-registrado.png). |
| Cotización y compra | Emulador en vertical. Modelo, API, variante y escala de fuente sin registro. | Consultar stock, llevar cuatro unidades al carrito, confirmar y revisar catálogo e historial. | Descuento visible, aviso de confirmación, stock reducido, detalle histórico y resumen actualizado. [E07–E12 en el índice](evidencias/semana-7/README.md). |
| Progreso en modo demostración | Pixel 6 API 35, Android 15, vertical, debug con `demostrarProgreso=true` y retardo de 1.800 ms. | Consultar Clientes y Pedidos. | Mensaje y barra visibles durante ambas cargas, con los valores disponibles del resumen en pantalla. [E13](evidencias/semana-7/progreso-resumen.png) · [E14](evidencias/semana-7/progreso-historial.png). |
| Orientación y escala de fuente | Ambos AVD, modo normal. | Comparar orientación y tamaño de fuente. | Una columna en vertical y dos paneles en las capturas horizontales verificadas. A escala máxima, las dos etiquetas de conteo del panel lateral se fragmentan en ambos AVD. La configuración horizontal con fuente normal en API 37 carece de respaldo visual y forma parte de la comprobación complementaria. [Matriz por dispositivo](evidencias/semana-7/README.md#orientación-y-escala-tipográfica). |
| Configuración de animación del sistema | Ambos AVD, escalas de ventana, transición y duración de animador en cero. | Establecer y consultar las escalas mediante ADB. | El registro manual consigna los tres valores en cero. Las capturas dejan visibles los resultados para ventana y transición. [Configuración por dispositivo](evidencias/semana-7/README.md#animaciones-del-sistema). |
| Navegación con animaciones del sistema desactivadas | Medium Phone API 37, Android 17, vertical. | Recorrer las cinco secciones y abrir el menú desplegable. | Los fotogramas muestran los cinco destinos y el menú con la sección activa. [Grabación WebM](evidencias/semana-7/animaciones-api37-desactivadas.webm). |

La grabación corresponde a API 37. En API 35 la evidencia de esta configuración es estática. Las comprobaciones automatizadas de rotación, redimensionamiento, fuente ampliada y fundidos se registran aparte. Los ajustes de Android no prueban la desaparición de todas las animaciones internas de Compose. [Pruebas instrumentadas](evidencias/semana-7/pruebas/README.md#pruebas-instrumentadas)

## Limitaciones y condiciones del paquete

- La colección comprende 24 capturas PNG, una grabación WebM y doce informes XML. [Manifiesto visual](evidencias/semana-7/manifiesto-evidencias.md)
- Con fuente máxima en horizontal, «registrados» y «confirmados» se fragmentan en el panel lateral en ambos AVD. La prueba instrumentada acredita la navegación a Agenda con fuente ampliada.
- La correspondencia de los PNG con `e706d2c` se apoya en sus componentes y estados visibles. Los archivos carecen de una marca de commit o sesión. Los informes de Semana 6 conservan su alcance histórico. [Validación de Semana 6](validacion-semana-6.md)
- El conjunto previsto para el ZIP comprende fuentes, recursos, configuración portable de Gradle y Wrapper, pruebas unitarias e instrumentadas, documentación, 24 capturas PNG, la grabación WebM y ambos manifiestos. Incluye los doce XML de `docs/evidencias/semana-7/pruebas/`. Los directorios de compilación, cachés, metadatos Git, configuraciones locales, credenciales, material de firma y artefactos de compilación se excluyen del paquete.
- La distribución del ZIP, la validación desde una extracción limpia y la accesibilidad remota sin autenticación corresponden a Fase 6.

## Referencias académicas

- Duoc UC. (s. f.-a). *Desarrollo App Móviles (PMY2201). Semana 7. Instrucciones específicas, Forma B*. Experiencia 3, «Utilizando patrones en Aplicaciones Móviles» [Material de curso].
- Duoc UC. (s. f.-b). *Desarrollo App Móviles (PMY2201). Semana 7. Pauta de evaluación formativa*. Experiencia 3, «Utilizando patrones en Aplicaciones Móviles» [Material de curso].

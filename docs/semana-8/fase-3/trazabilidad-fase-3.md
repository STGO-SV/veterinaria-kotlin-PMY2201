# Trazabilidad de Fase 3

Correspondencia entre requerimientos, criterios, implementación, pruebas, resultados y evidencias. Commits: `ed8ba1a` (consulta de pedidos), `9b5cf55` (Activities e Intents), `417324b` (pruebas y procedimiento externo, commit validado). Los resultados son los de la [validación](validacion-fase-3.md); la columna «Evidencias» remite a [`evidencias/`](evidencias/README.md).

| Id | Requerimiento | Criterio de aceptación | Implementación | Pruebas | Resultado | Evidencias | Commit |
|---|---|---|---|---|---|---|---|
| F3-R01 | Activity independiente de detalle de pedido | Muestra identificador, fecha, cliente, líneas, cantidades, precios históricos, subtotales, descuentos, IVA con su tasa y total | `DetallePedidoActivity`, `PantallaDetallePedido`, `DetallePedidoViewModel` | A01–A03, A20; E07 | Aprobado en API 35 y 37 | `instrumentadas/`; capturas 05, 06 | `9b5cf55` |
| F3-R02 | Consulta de pedidos por identificador estable sin cambiar el esquema | Pedido confirmado con importes y tasa históricos; inexistente o inválido sin excepción | `RepositorioPedidos`, `numeroDePedido`, `ClinicaDao.pedidoPorNumero`, `lineasDePedido`, `Pedido.tasaImpuesto` | U01–U03 (`ConsultaPedidoTest`), `ConsultaPedidoRoomTest` | Aprobado | `unitarias/datos/`, `instrumentadas/` | `ed8ba1a` |
| F3-R03 | Intent explícito desde el historial | Solo el identificador en un extra centralizado; ausente, inválido e inexistente sin cierres | `DetallePedidoActivity.intencion`, `EXTRA_ID_PEDIDO`, `SeccionPedidos`, `interpretarSolicitudDetalle` | A01, A08–A10; `DetallePedidoViewModelTest` | Aprobado | `instrumentadas/`, `unitarias/app/`; captura 04 | `9b5cf55` |
| F3-R04 | Estados de carga, error, inexistencia y entrada inválida | Mensajes comprensibles, reintento ante error, retorno al historial | `EstadoDetallePedido`, `PantallaDetallePedido` | A08–A10; `estadosDeCargaYError`, `estadoDeErrorOfreceReintentarYVolver`; `DetallePedidoViewModelTest` | Aprobado | `instrumentadas/`, `unitarias/app/` | `9b5cf55` |
| F3-R05 | Navegación de retorno con estado conservado | Botón superior y retroceso vuelven a Pedidos con selección, carrito y datos | `finish()`; `MainActivity` intacta en la pila | A04, A05; E10 | Aprobado | `instrumentadas/`, `procedimiento-externo/` | `9b5cf55` |
| F3-R06 | Ciclo de vida: recreación y muerte del proceso | Rotación, tema y fuente conservan el pedido sin cambiar de PID; tras `am kill` nuevo PID y datos recuperados | `SavedStateHandle`, ViewModel, Room | A06, A07; E09, E11, E12 | Aprobado | `procedimiento-externo/*/resultado.json`; capturas 08–12 | `9b5cf55` |
| F3-R07 | Intent implícito de compartir | `ACTION_SEND`, `text/plain`, `EXTRA_TEXT`, `createChooser`, sin destino predefinido, solo por acción del usuario | `intencionCompartirPedido`, `DetallePedidoActivity.compartir` | A11–A13; E08 | Aprobado | `instrumentadas/`; captura 07 | `9b5cf55` |
| F3-R08 | Resumen compartido sin datos personales y con importes históricos | Formato en español con formato monetario existente; sin nombre, correo, teléfono ni dirección | `resumenCompartidoPedido` | `ResumenCompartidoTest`; A11–A13 | Aprobado | `unitarias/app/`; captura 07 | `9b5cf55` |
| F3-R09 | Ausencia de aplicaciones compatibles y visibilidad de paquetes | Sin `<queries>` ni permisos nuevos; mensaje si no hay destinos | Captura de `ActivityNotFoundException`; sin consultas de paquetes | V8 (manifiestos) | Verificado por inspección; el caso sin destinos no se reprodujo | `manifiestos/` | `9b5cf55` |
| F3-R10 | Intent Filter `veterinariaapp://pedidos` hacia el historial | Resuelve solo a `MainActivity`; abre el historial con la aplicación cerrada y abierta | Manifiesto, `MainActivity` (`singleTop`, `onNewIntent`), `PantallaClinica` | A14, A15; E01–E03 | Aprobado | `instrumentadas/`, `procedimiento-externo/`; capturas 01, 02 | `9b5cf55` |
| F3-R11 | Validación estricta de la entrada externa | Acción, esquema, host, ruta, consulta, puerto, usuario y fragmento validados; extras ignorados; aviso sin cambios | `interpretarSolicitudExterna` | `SolicitudExternaTest`; A16, A17; E04 | Aprobado | `unitarias/app/`, `procedimiento-externo/`; captura 03 | `9b5cf55` |
| F3-R12 | Ningún efecto de escritura desde entradas externas | Base idéntica antes y después de enlaces, extras y selector | Solo lectura en ViewModel y enlace | A15–A17; E06, E08, E12; `procesarEntradasNoModificaDatosComerciales` | Aprobado | `procedimiento-externo/*/resultado.json` | `9b5cf55` |
| F3-R13 | Sin efectos repetidos tras recreación | El enlace y el aviso no se repiten al recrear | Interpretación solo con `savedInstanceState == null` y en `onNewIntent`; `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` ignorado | A15, A17 | Aprobado | `instrumentadas/` | `9b5cf55` |
| F3-R14 | Superficie exportada mínima | `DetallePedidoActivity` no exportada y no abrible externamente; sin componentes exportados nuevos | Manifiesto | A14; E05; V8 | Aprobado | `manifiestos/`, `procedimiento-externo/*/comandos.txt` | `9b5cf55` |
| F3-R15 | Integración MVVM con el grafo compartido | Sin nuevas instancias de `ClinicaVeterinaria` ni de la base | Fábrica de `VeterinariaApplication` con `createSavedStateHandle()` | `DetallePedidoActivityTest` con `GrafoConRepositorio` | Aprobado | `instrumentadas/` | `9b5cf55` |
| F3-R16 | Interfaz adaptable y accesible | `LazyColumn` única; ventana estrecha y amplia, horizontal, fuente ampliada, temas claro y oscuro; semántica accesible | `PantallaDetallePedido`, `TemaClinica` | A18, A19; E09 | Aprobado | `instrumentadas/`; capturas 08–11 | `9b5cf55` |
| F3-R17 | Preservación de pruebas heredadas | 86 unitarias y 38 instrumentadas aprobadas sin modificaciones | Sin cambios en pruebas heredadas | Suites heredadas | Aprobado | `unitarias/`, `instrumentadas/` | `417324b` |
| F3-R18 | Reconciliación de H7 y unidad monetaria | Estado de H7 fundamentado; unidad CLP inequívoca | KDoc en `Importes`, `Producto`, `pesos()` | V1 | H7 pendiente sin cambios; unidad documentada | `registros/gradle/04-apk-instrumentado.txt` | `ed8ba1a` |
| F3-R19 | Validación formal y documentación | Secuencia formal, evidencias, manifiesto SHA-256 e informe | Este directorio | V0–V8 | Aprobado | `evidencias/` | Commit documental |

## Casos de prueba y requerimientos

| Caso | Requerimientos |
|---|---|
| A01–A03, A20 | F3-R01, F3-R03, F3-R15 |
| A04, A05 | F3-R05 |
| A06, A07 | F3-R06 |
| A08–A10 | F3-R03, F3-R04 |
| A11–A13 | F3-R07, F3-R08 |
| A14 | F3-R10, F3-R14 |
| A15 | F3-R10, F3-R12, F3-R13 |
| A16, A17 | F3-R11, F3-R12, F3-R13 |
| A18, A19 | F3-R16 |
| E01–E12 | F3-R05, F3-R06, F3-R07, F3-R10, F3-R11, F3-R12, F3-R14, F3-R16 |

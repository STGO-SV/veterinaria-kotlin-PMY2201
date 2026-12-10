# Inventario funcional

Inventario del commit `bf11d5a85525f62c056277754859d5153990d675`, elaborado mediante inspección del código y contrastado con las pruebas y la ejecución registradas en [Resultados de validación](resultados-validacion.md).

## Criterios de estado

- **Completa:** existe implementación en todas las capas pertinentes y la funcionalidad está cubierta por pruebas aprobadas en esta auditoría.
- **Parcial:** la implementación existe solo en alguna capa o no se expone al usuario.
- **No implementada:** no existe implementación funcional.
- **No comprobada:** existe implementación, pero su ejecución no se verificó en esta auditoría.

## Funcionalidades

| ID | Funcionalidad | Archivos y componentes | Estado | Persistencia | Pruebas existentes | Observaciones |
|---|---|---|---|---|---|---|
| F01 | Pantalla principal y navegación entre secciones | `PantallaClinica.kt` (`PantallaClinica`, `PestanasClinica`, `MenuSecciones`, `DistribucionClinica`) | Completa | Sección activa con `rememberSaveable` | `NavegacionSemana6Test` | Cinco secciones: Clientes, Productos, Carrito, Pedidos y Agenda. Pestañas fijas o desplazables según el ancho. No usa Navigation Compose. |
| F02 | Resumen de la clínica | `MainViewModel`, `Resumen`, `ResumenClinica` | Completa | Memoria | `PresentacionClinicaTest`, `ClinicaComposeTest` | Totales de clientes y pedidos y último cliente. Actualización manual e indicador de carga. |
| F03 | Catálogo de productos y existencias | `ConsultaViewModel`, `SeccionProductos`, `catalogoInicial()` | Completa | Memoria | Unitarias y de interfaz | Cinco productos ficticios iniciales. |
| F04 | Registro de productos | `FormularioProducto`, `ClinicaVeterinaria.registrarProducto` | Completa | Memoria | `RegistroVeterinarioTest`, `ClinicaComposeTest` | Rechaza duplicados por nombre normalizado y categoría, precios no positivos y existencias negativas. |
| F05 | Selección de productos y carrito | `SeccionCarrito`, `LineaCarrito`, `Carrito`, `Inventario` | Completa | Memoria | `CompraVeterinariaTest`, `ClinicaComposeTest` | Cantidad por línea de 1 a 100, validación de existencias, modificación, eliminación y vaciado. |
| F06 | Cotización y desglose por línea | `Importes.kt`, `DesgloseLinea`, `carritoActual()` | Completa | Memoria | `CalculosHistoricosTest`, `RepositoriosClinicaTest` | 10 % desde cuatro unidades de un mismo producto, IVA de 19 % con `HALF_UP`. |
| F07 | Promoción por fecha | `Promocion`, `@Promocionable` | Parcial | Memoria | `PromocionTest`, `CompraVeterinariaTest` | Implementada y probada en el modelo. La aplicación crea la sesión sin promoción, por lo que no se expone al usuario. |
| F08 | Confirmación de compra | `RegistroViewModel.confirmarPedido`, `ClinicaVeterinaria.confirmarPedido` | Completa (compra simulada) | Memoria | `CompraVeterinariaTest`, `PresentacionClinicaTest`, `ClinicaComposeTest` | Consume stock de forma atómica, impide confirmaciones repetidas e incluye una prueba con dos hilos. |
| F09 | Historial de compras y desglose de operaciones | `SeccionPedidos`, `TarjetaPedido`, `DetallePedido` | Completa | Memoria | `PresentacionClinicaTest`, `ClinicaComposeTest` | Orden del más reciente al más antiguo, detalle expandible con importes guardados en el pedido. |
| F10 | Registro de clientes | `SeccionClientes`, `RegistroViewModel.registrarCliente` | Completa | Memoria | `RegistroVeterinarioTest`, `PresentacionClinicaTest`, `ClinicaComposeTest` | Correo obligatorio y válido, teléfono opcional de nueve dígitos con prefijo fijo `(+56)`, rechazo de duplicados. |
| F11 | Selección de clientes | `SeccionClientes`, `RegistroViewModel.seleccionarCliente` | Completa | Solo en el ViewModel | `PresentacionClinicaTest`, `ClinicaComposeTest` | La selección no forma parte del repositorio ([H2](hallazgos.md#h2)). |
| F12 | Validaciones de formularios | `Validacion.kt`, `RegistroViewModel`, `ConsultaViewModel` | Completa | No aplica | `ValidacionSemana3Test`, `TelefonosHistoricosTest`, pruebas de interfaz | Errores presentados en diálogo o mensaje; los borradores se conservan. |
| F13 | Indicadores de progreso y reintento | `ConsultaVisible`, `ProgresoConsulta` | Completa | No aplica | `PresentacionClinicaTest`, `NavegacionSemana6Test` | Latencia de demostración opcional con `-PdemostrarProgreso=true`. |
| F14 | Gestión de sesión | `VeterinariaApplication`, `DependenciasClinica`, `ClinicaVeterinaria` | Completa en memoria | Se pierde al finalizar el proceso | Pruebas de rotación y recreación | No existe autenticación ni persistencia ([H1](hallazgos.md#h1)). |
| F15 | Gestión de consultas veterinarias y agenda | Sección `AGENDA` en `PantallaClinica.kt` | No implementada | No aplica | Solo navegación hacia la sección | Muestra «En desarrollo» y una descripción de alcance futuro ([H9](hallazgos.md#h9)). |

## Comprobación en ejecución

En los dos emuladores se verificó que la aplicación arranca en la sección Clientes y que cada una de las cinco pestañas muestra su contenido propio. El procedimiento y sus limitaciones se describen en la sección V6 de [Resultados de validación](resultados-validacion.md).

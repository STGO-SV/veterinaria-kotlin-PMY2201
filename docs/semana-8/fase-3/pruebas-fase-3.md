# Inventario de pruebas de Fase 3

Pruebas correspondientes al commit `417324bd7102f195d18dca1bf1fcc7ecc51a893c`. Los resultados se presentan en [Validación de Fase 3](validacion-fase-3.md).

## Resumen

| Conjunto | Heredadas | Nuevas | Total de casos |
|---|---|---|---|
| Unitarias (`:datos`, `:utilidades`, `:app`) | 86 en 13 suites | 20 en 4 suites | 106 en 17 suites |
| Instrumentadas (`:app`) | 38 en 5 suites | 18 en 4 suites | 56 en 9 suites |
| Procedimiento externo mediante ADB | No aplica | 62 comprobaciones (E01 a E12) | 62 |

Las 124 pruebas heredadas no se modificaron ni adaptaron: los cambios de Fase 3 conservan las firmas usadas por ellas (los parámetros nuevos de `RutaClinica` tienen valores por defecto y la tarjeta del historial se mantiene). Las pruebas nuevas de interfaz usan la API v2 de reglas Compose, por lo que no agregan advertencias de deprecación ([H7](../hallazgos.md#h7)).

## Pruebas unitarias nuevas

| Suite | Caso | Comprueba |
|---|---|---|
| `datos.ConsultaPedidoTest` (U01–U03) | `numeroDePedidoSoloAceptaLaFormaCanonica` | `PED-001` → 1, `PED-1234` → 1234; rechaza `PED-1`, `PED-0001`, `PED-000`, minúsculas, espacios, signos, sufijos y desbordes. |
| | `laConsultaDevuelveElPedidoConfirmadoConSusImportesYTasaHistoricos` | Pedido, importes (32.000, 3.200, 5.472, 34.272), tasa 0,19 y fecha; la consulta no cambia la revisión. |
| | `laConsultaDeUnPedidoInexistenteDevuelveNull` | Identificador válido sin pedido. |
| | `restaurarConservaLaTasaRegistrada` | `Pedido.restaurar` conserva una tasa distinta de la vigente. |
| `DetallePedidoViewModelTest` | `recuperaElPedidoFueraDelHiloPrincipal` | La lectura se ejecuta en el despachador de almacenamiento y publica `Cargado`. |
| | `identificadorAusenteNoConsultaElRepositorio` | Extra ausente o nulo. |
| | `identificadoresInvalidosNoConsultanElRepositorio` | Formatos no canónicos, entero y lista. |
| | `pedidoInexistente` | Estado `Inexistente` con el identificador. |
| | `errorDeLecturaYReintento` | Excepción → `Error`; `reintentar()` vuelve a consultar y carga. |
| | `procesarEntradasNoModificaDatosComerciales` | Ninguna entrada cambia la revisión ni el registro. |
| `ResumenCompartidoTest` | `elResumenTieneElFormatoAcordado` | Texto exacto del formato documentado. |
| | `excluyeLosDatosPersonalesDelCliente` | Sin nombre, teléfono, correo, dirección ni `@`. |
| | `conservaLosImportesHistoricosAunqueElCatalogoCambie` | Usa los importes del pedido. |
| | `conPromocionSoloInformaElDescuentoPromocionalYLaTasaRegistrada` | Descuento promocional y tasa histórica del 10 %. |
| | `elFormatoMonetarioYElPorcentajeSonExactos` | Porcentajes no enteros y montos grandes. |
| `SolicitudExternaTest` | `elArranqueOrdinarioNoSolicitaNavegacion` | `MAIN` o acción nula sin URI. |
| | `aceptaExclusivamenteLaUriAutorizada` | `veterinariaapp://pedidos`, también con barra final. |
| | `rechazaEsquemasHostsYRutasNoAutorizados` | Otros esquemas, hosts, mayúsculas, rutas. |
| | `rechazaParametrosPuertoUsuarioFragmentoYEntradasMalformadas` | Consulta, puerto, usuario, fragmento, longitud y URI malformadas. |
| | `rechazaAccionesNoAutorizadas` | `MAIN`, acción nula, `SEND`, `EDIT` y `DELETE` con la URI autorizada, y `SEND` sin URI. |

## Pruebas instrumentadas nuevas

Los identificadores A01 a A20 corresponden a los casos exigidos para la fase. Las pruebas usan una base Room aislada por prueba (`GrafoConRepositorio`), datos ficticios y no abren aplicaciones de terceros.

| Suite | Caso | Ids | Comprueba |
|---|---|---|---|
| `DetallePedidoActivityTest` | `abreElDetalleDesdeElHistorialMedianteUnIntentExplicito` | A01, A02, A03, A20 | El botón «Abrir pedido PED-001» emite un Intent explícito hacia `DetallePedidoActivity` con un único extra (`EXTRA_ID_PEDIDO`); el detalle muestra líneas, cantidades, precios históricos, subtotal, descuento, IVA y total exactos. |
| | `alVolverConservaLaSeccionLaSeleccionYLosDatos` | A04, A05 | Botón superior y retroceso del sistema regresan a Pedidos con selección, carrito y datos intactos. |
| | `recreacionYRotacionConservanElPedido` | A06, A07 | `recreate()` y rotación mediante `UiAutomation` conservan el pedido mostrado. |
| | `identificadorAusente` | A08 | Mensaje y botón de retorno, sin cierre. |
| | `identificadorInvalido` | A09 | `PED-1`, `1 OR 1=1` y un extra entero. |
| | `pedidoInexistente` | A10 | `PED-999`. |
| | `compartirEmiteElSelectorConElResumenSinDatosPersonales` | A11, A12, A13 | Un `ActivityMonitor` captura y bloquea el `ACTION_CHOOSER`: título, `ACTION_SEND`, `text/plain`, asunto, texto igual al del constructor, sin componente, paquete, datos ni permisos de URI, y sin datos personales. |
| `EnlaceExternoTest` | `laUriAutorizadaSeResuelveAMainActivityYElDetalleNoEstaExportado` | A14 | `queryIntentActivities` resuelve la URI solo a `MainActivity`; `DetallePedidoActivity` tiene `exported=false`. |
| | `laUriAutorizadaAbreElHistorialSinModificarDatos` | A15, A17 | Apertura en frío con extras arbitrarios (ignorados) abre el historial; tras navegar a Clientes y recrear, no se repite la navegación; sin mutaciones. |
| | `conLaAplicacionAbiertaElEnlaceNavegaAlHistorial` | A15 | Con la aplicación abierta en Clientes, un Intent `SINGLE_TOP` entregado a `onNewIntent` navega al historial. |
| | `lasSolicitudesNoAutorizadasSeRechazanSinMutaciones` | A16, A17 | URI y acciones no autorizadas muestran «Enlace no admitido», el aviso sobrevive a la recreación y no hay mutaciones. |
| `DetallePedidoInterfazTest` | `ventanaEstrecha` | A18 | 320 × 640 dp: contenido a todo el ancho disponible y accesible por desplazamiento. |
| | `ventanaAmpliaLimitaYCentraElContenido` | A18 | 1200 × 800 dp: contenido limitado a 640 dp y centrado. |
| | `horizontalConTemaOscuro` | A19 | 800 × 360 dp con tema oscuro; pedido de 12 líneas accesible hasta el total. |
| | `fuenteAmpliada` | A19 | Escala de fuente 2,0 en 360 × 640 dp. |
| | `estadosDeCargaYError` | — | Estado de carga y estado de error. |
| | `estadoDeErrorOfreceReintentarYVolver` | — | Botones «Reintentar» y «Volver al historial» en el estado de error. |
| `persistencia.ConsultaPedidoRoomTest` | `consultaElPedidoHistoricoPorIdentificadorTrasReabrirYModificarElCatalogo` | — | Consulta en Room tras modificar por SQL el precio y el nombre del producto y reabrir la base: importes (23.600, 2.360, 4.036, 25.276), tasa 0,19 y precio histórico 5.900; inexistentes e inválidos devuelven `null`; revisión y huella sin cambios. |

## Procedimiento externo

[`validacion_fase3.py`](../herramientas/validacion_fase3.py) ejecuta mediante ADB, sobre el APK debug instalado, el recorrido de extremo a extremo y las comprobaciones de seguridad desde fuera del proceso de la aplicación (usuario `shell`, uid 2000). Reutiliza las utilidades de [`supervivencia_proceso.py`](../herramientas/supervivencia_proceso.py) de Fase 2.

| Id | Comprobación |
|---|---|
| Preparación | Datos borrados con `pm clear`; registro y selección de un cliente ficticio, pedido PED-001 (4 × Alimento gato senior y 1 × Pelota con cascabel), un artículo pendiente en el carrito. |
| E01 | `cmd package query-activities` resuelve `veterinariaapp://pedidos` (VIEW + BROWSABLE) solo a `MainActivity`; `veterinariaapp://clientes` no se resuelve. |
| E02 | Con la aplicación detenida (`am force-stop`), `am start -a VIEW -d veterinariaapp://pedidos` inicia `MainActivity` y muestra el historial. |
| E03 | Con la aplicación abierta en Clientes, el enlace muestra el historial en el mismo proceso y con una sola instancia de `MainActivity`. |
| E04 | `veterinariaapp://pedidos/PED-001`, `...?accion=confirmar&cliente=1` y `...:8080`, con extras `EXTRA_ID_PEDIDO` y `accion`, muestran «Enlace no admitido», no abren el detalle ni duplican `MainActivity`; `veterinariaapp://clientes` no llega a la aplicación. |
| E05 | `am start -n .../.DetallePedidoActivity` es rechazado con `SecurityException` (`not exported`). |
| E06 | La base es idéntica a la inicial tras E01–E05. |
| E07 | Desde el historial se abre `DetallePedidoActivity` con el pedido y sus importes. |
| E08 | «Compartir pedido» abre el selector real del sistema con la vista previa del texto; al cancelar con retroceso se vuelve al detalle; sin mutaciones. |
| E09 | Rotación, tema oscuro y escala de fuente 1,5 recrean el detalle sin reiniciar el proceso y conservan el pedido. |
| E10 | Botón superior y retroceso del sistema vuelven a `MainActivity` con sección, selección y carrito conservados; el detalle se puede volver a abrir. |
| E11 | Con el detalle abierto, `HOME` y `am kill` finalizan el proceso (sin PID ni procesos del paquete); un nuevo inicio crea otro PID; el mismo pedido se abre con los mismos importes y se recupera la selección. |
| E12 | El enlace abre el historial tras el reinicio; la base es idéntica antes de finalizar el proceso, al terminar y respecto del estado inicial; importes persistidos exactos (0,19; 34.000; 3.200; 5.852; 36.652). Se registra además, sin criterio de aprobación, la observación de la limitación L1. |

El procedimiento lee y restablece al terminar la rotación, el modo nocturno y la escala de fuente del emulador, incluso ante errores, y lo comprueba como una verificación adicional. La copia de la base consultada mediante `run-as` se crea en un directorio temporal y se elimina al terminar.

## Correspondencia con el procedimiento de 18 pasos

| Paso | Cobertura |
|---|---|
| 1–3. Entorno limpio, cliente y selección | Preparación |
| 4–5. Pedido confirmado y carrito pendiente | Preparación |
| 6–7. Historial y apertura del detalle | E07 |
| 8. Compartir y cancelar | E08 |
| 9–10. Recreación por configuración | E09 |
| 11–12. Retorno y reapertura | E10 |
| 13–15. Finalización efectiva del proceso, PID y nuevo inicio | E11 |
| 16–17. Recuperación del pedido, la selección y el carrito | E11, E12 y A04/A05 para el carrito |
| 18. Ausencia de mutaciones | E06, E08, E12 |

La recreación por cambio de configuración (mismo PID, E09) y la muerte del proceso (PID distinto, E11) se registran por separado en `resultado.json`.

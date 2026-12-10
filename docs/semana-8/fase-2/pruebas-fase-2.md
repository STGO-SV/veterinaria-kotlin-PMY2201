# Inventario de pruebas de Fase 2

Este documento actualiza el [inventario de Fase 1](../inventario-pruebas.md) para el estado posterior a la incorporación de la persistencia local. El inventario de Fase 1 se conserva sin cambios como registro de la línea base. Los resultados de ejecución se encuentran en [Validación de Fase 2](validacion-fase-2.md).

## Resumen

| Categoría | Heredadas | Nuevas | Total de casos | Entornos de ejecución |
|---|---:|---:|---:|---|
| Unitarias de `:datos` | 43 | 8 | 51 | JVM local |
| Unitarias de `:utilidades` | 7 | 0 | 7 | JVM local |
| Unitarias de `:app` | 19 | 9 | 28 | JVM local |
| Instrumentadas de `:app` | 19 | 19 | 38 | Pixel 6 API 35 y Medium Phone API 37.0 |
| **Total** | **88** | **36** | **124** | |

Cada caso unitario se ejecuta una vez y cada caso instrumentado se ejecuta en dos AVD. Por lo tanto, los 124 casos distintos corresponden a 162 ejecuciones (86 unitarias y 76 instrumentadas). La comprobación de supervivencia a la finalización del proceso no forma parte de este inventario porque no es una prueba Gradle; se describe en [Validación de Fase 2](validacion-fase-2.md#supervivencia-a-la-finalización-del-proceso).

## Pruebas heredadas

Las nueve suites unitarias y las dos suites instrumentadas de la línea base se conservan con todos sus casos. Ningún caso se eliminó, se omitió ni se debilitó. Las suites de `:datos` y `:utilidades` no se modificaron. Tres suites requirieron adaptaciones, que se detallan a continuación.

### `PresentacionClinicaTest` (unitaria, 19 casos)

| Aspecto | Detalle |
|---|---|
| Motivo | Los ViewModels reciben un nuevo parámetro `almacenamiento: CoroutineDispatcher`, con valor por defecto `Dispatchers.IO`, para ejecutar fuera del hilo principal las operaciones del repositorio (hallazgo H3). |
| Cambio | Las construcciones de `MainViewModel`, `RegistroViewModel` y `ConsultaViewModel` inyectan como `almacenamiento` el mismo planificador controlado (`cola` o `colaLectura`) que la prueba ya utilizaba como `dispatcher`. |
| Aserciones | Sin cambios. |
| Equivalencia | El planificador inyectado es el mismo que la prueba avanza manualmente, de modo que el orden de ejecución observado por cada aserción es el mismo que en la línea base. Sin la inyección, las operaciones se ejecutarían en `Dispatchers.IO`, fuera del control de la prueba. |

### `NavegacionSemana6Test` (instrumentada, 10 casos)

| Aspecto | Detalle |
|---|---|
| Motivo | El mismo nuevo parámetro de los ViewModels. |
| Cambio | La función auxiliar `mostrar()` inyecta `Dispatchers.Main.immediate` como `almacenamiento`, con un comentario que justifica la decisión. |
| Aserciones | Sin cambios. |
| Equivalencia | Estas pruebas construyen sus ViewModels sobre una `ClinicaVeterinaria` en memoria, que no realiza E/S. Ejecutar sus operaciones en el hilo principal reproduce la ejecución síncrona de la línea base, que es la que suponen las comprobaciones de navegación, responsividad, escalado de fuentes y fundidos. |

### `ClinicaComposeTest` (instrumentada, 9 casos)

| Aspecto | Detalle |
|---|---|
| Motivo | Estas pruebas recorren el flujo comercial completo de la aplicación, que ahora opera sobre Room. |
| Cambio 1 | La regla `sesionPorPrueba` reemplaza el grafo de la aplicación por `GrafoPersistenteDePrueba`, que abre una base Room aislada en disco con nombre único por caso y la elimina al terminar. Antes se utilizaba una sesión en memoria nueva por caso. |
| Cambio 2 | Un método `@Before` registra el planificador de almacenamiento como `IdlingResource` de Compose, para que la sincronización espere a que terminen las operaciones de Room. |
| Cambio 3 | El texto esperado en el historial cambia de «Los pedidos se guardan en memoria durante esta sesión.» a «Los pedidos confirmados se conservan en este dispositivo.», porque el texto anterior pasó a ser falso. |
| Aserciones | Sin cambios salvo el texto indicado en el cambio 3. |
| Equivalencia | Cada caso sigue partiendo de un estado inicial vacío con el catálogo inicial, ahora creado por la inicialización de Room. El aislamiento entre casos se mantiene porque cada caso usa un archivo distinto. La prueba resulta más estricta que la original, ya que ejercita el almacenamiento productivo en lugar de la implementación en memoria. |

## Pruebas nuevas

### Unitarias de `:datos`

| Suite | Caso | Comprueba |
|---|---|---|
| `ReglasCompartidasTest` | `cantidadAgregadaRespetaElRangoPorIncorporacionYDetectaDesbordamientos` | Regla de cantidades extraída de `Carrito`, compartida con Room. |
| | `existenciasAgrupanLineasEquivalentesEInformanTodosLosFaltantes` | Agrupación por producto y validación de existencias compartidas. |
| | `cotizacionYPreparacionCoincidenConLaSesionEnMemoria` | La cotización y la preparación compartidas producen los mismos importes que la sesión en memoria. |
| | `cotizacionSinTotalCuandoUnaLineaSeDesborda` | Conservación del comportamiento ante desbordamiento. |
| | `numeracionDePedidosConservaElFormatoHistorico` | Formato `PED-001` y detección de desbordamiento del correlativo. |
| | `restaurarUnPedidoConservaLosImportesAlmacenadosSinRecalcularlos` | `Pedido.restaurar` no recalcula importes históricos. |
| `SeleccionClienteTest` | `seleccionaLaFichaRegistradaYPublicaUnaRevisionSoloSiCambia` | Selección compartida en la implementación en memoria. |
| | `rechazaClientesNoRegistradosYConservaLaSeleccionVigente` | Validación del cliente seleccionado. |

### Unitarias de `:app`

| Suite | Caso | Comprueba |
|---|---|---|
| `MapeoPersistenciaTest` | `productoConservaIdentidadPrecioCategoriaYExistencias` | Transformación de productos e identificadores. |
| | `clienteNormalizadoSeRecuperaSinAlterarSusDatos` | Transformación de clientes y claves de identidad. |
| | `clavesDeIdentidadCoincidenConLaIgualdadDelDominio` | Las restricciones únicas equivalen a la igualdad del dominio. |
| | `pedidoConservaDesgloseImportesExactosTasaYFecha` | Conversión exacta de importes, tasa de IVA y fecha, incluidos valores extremos de `Long`. |
| `AlmacenamientoViewModelTest` | `lasOperacionesDelRepositorioSeEjecutanEnElDispatcherDeAlmacenamiento` | Ninguna operación del repositorio se ejecuta en el planificador principal. |
| | `laSeleccionEsCompartidaEntreInstanciasYSobreviveAlViewModel` | Recuperación del estado compartido desde una nueva instancia. |
| | `unFalloDelAlmacenamientoSeInformaYConservaLosDatosPublicados` | Propagación de errores de almacenamiento. |
| | `unaConfirmacionFallidaConservaElCarritoYPermiteReintentar` | Conservación del carrito y reintento. |
| | `operacionesConsecutivasSePublicanEnOrdenSinPerderActualizaciones` | Comportamiento ante operaciones asíncronas consecutivas. |

### Instrumentadas de integración con Room

Todas utilizan Room real sobre archivos aislados en el almacenamiento privado del dispositivo, con datos ficticios, y eliminan su archivo al terminar. Ningún caso utiliza una base en memoria.

| Suite | Caso | Casos P cubiertos |
|---|---|---|
| `PersistenciaRoomTest` | `p01InicializaLaBaseConElCatalogoInicial` | P01 |
| | `p02InicializacionRepetidaYConcurrenteNoDuplicaNiRestablece` | P02 (tres instancias con seis hilos en el primer acceso y tres reaperturas) |
| | `p02BaseExistenteConCatalogoVacioNoSeReinicializa` | P02 (base existente con catálogo vacío) |
| | `p03RegistraYRecuperaProductosConIdentificadorEstable` | P03 |
| | `p04RegistraYRecuperaClientesNormalizados` | P04 |
| | `p05RechazaIdentidadesDuplicadasConLasReglasExistentes` | P05 (incluye la restricción única de SQLite) |
| | `p06ConservaElCarritoPendienteYSuCotizacion` | P06 |
| | `p07RecuperaYValidaLaSeleccionDeCliente` | P07 (incluye `ON DELETE SET NULL`) |
| | `p08p09p10ConfirmaDeFormaTransaccionalYConservaElHistorico` | P08, P09, P10 |
| | `p11p12RechazaExistenciasInsuficientesYConservaElEstado` | P11, P12 |
| | `p13ConfirmacionesYAgregadosConcurrentesNoExcedenLasExistencias` | P13 (diez hilos agregan y ocho confirman) |
| | `p14RecuperaTodosLosDatosAlCerrarYReabrirElArchivo` | P14 |
| | `p15ConservaExistenciasYPedidosAlReinicializarElGrafo` | P15 |
| | `p16PublicaLaRevisionSoloDespuesDeConfirmarLaTransaccion` | P16 |
| | `p17LosImportesHistoricosNoCambianAlModificarElCatalogo` | P17 |
| | `p18UnFalloDuranteLaTransaccionRevierteTodasLasModificaciones` | P18 (fallo controlado mediante un trigger `RAISE(ABORT)`) |
| `ContratoRepositoriosTest` | `memoriaYRoomCumplenElMismoContrato` | Compatibilidad de contratos entre implementaciones |

### Instrumentadas de interfaz con persistencia

| Suite | Caso | Comprueba |
|---|---|---|
| `PersistenciaInterfazTest` | `catalogoPersistenteCompraYRecreacionSinDuplicarDatos` | Catálogo persistente, registro y selección de cliente, carrito, confirmación, pedido visible, recreación de la Activity y ausencia de duplicados. |
| | `reinicializarElGrafoRestauraClienteSeleccionCarritoYPedido` | Restauración del cliente, la selección, el carrito, las existencias y el pedido tras cerrar la Activity y reinicializar el grafo de dependencias sobre el mismo archivo. |

Los dos casos usan `createEmptyComposeRule` y `ActivityScenario`, con un archivo Room aislado por caso. Las pruebas de responsividad, escalado de fuentes y navegación de `NavegacionSemana6Test` se mantienen.

## Infraestructura de prueba

[`PruebasPersistencia.kt`](../../../app/src/androidTest/java/cl/duoc/veterinariaapp/PruebasPersistencia.kt) reúne el código compartido por las pruebas instrumentadas:

- `nombreBaseDePrueba()` genera un nombre de archivo único por caso, lo que evita dependencias de orden.
- `DespachadorObservado` envuelve `Dispatchers.IO` y actúa como `IdlingResource` de Compose, contando los bloques pendientes.
- `GrafoPersistenteDePrueba` reemplaza el grafo de la aplicación por uno persistente aislado, permite reinicializarlo sobre el mismo archivo y, al terminar, restaura el grafo anterior, cierra la base y elimina el archivo.

No se utilizan simulaciones del almacenamiento. Los dobles de prueba de `AlmacenamientoViewModelTest` sustituyen solo el repositorio para provocar fallos controlados en las pruebas unitarias de los ViewModels.

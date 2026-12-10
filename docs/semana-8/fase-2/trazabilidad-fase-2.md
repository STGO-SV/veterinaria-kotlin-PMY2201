# Matriz de trazabilidad de Fase 2

Cada requerimiento de Fase 2 se relaciona con su criterio de aceptación, la implementación, las pruebas, los resultados, las evidencias y el commit. Los commits se identifican por su prefijo de siete caracteres; los hashes completos figuran en el [README de Fase 2](README.md#referencias-git). Los resultados se detallan en [Validación de Fase 2](validacion-fase-2.md) y las pruebas en el [inventario de Fase 2](pruebas-fase-2.md).

Abreviaturas de evidencias, relativas a [`evidencias/`](evidencias/README.md): `UN` para `unitarias/`, `IN35` e `IN37` para `instrumentadas/<AVD>/`, `SP35` y `SP37` para `supervivencia/<AVD>/`, `LI` para `lint/`, `MA` para `manifiestos/` y `RG` para `registros/gradle/`.

## Requerimientos

| ID | Requerimiento | Criterio de aceptación | Implementación | Pruebas | Resultado | Evidencias | Commit |
|---|---|---|---|---|---|---|---|
| R01 | Room como almacenamiento productivo | La aplicación compila con Room y el grafo productivo usa `RepositorioClinicaPersistente`. | `BaseDatosClinica`, `ClinicaDao`, `Entidades`, `VeterinariaApplication.productivas` | Compilación V1; P01; `ClinicaComposeTest`; supervivencia | Aprobado | `RG`, `IN35`, `IN37`, `SP35`, `SP37` | `a512878`, `1633b50` |
| R02 | Esquema exportado y versionado, sin migración destructiva | `app/schemas/.../1.json` versionado; sin `fallbackToDestructiveMigration`. | `room { schemaDirectory }`, `@Database(exportSchema = true)` | Revisión de código y compilación | Comprobado | Archivo de esquema en el repositorio | `a512878` |
| R03 | Persistencia de productos y existencias | Los productos registrados y las existencias se recuperan tras reabrir. | `ProductoEntidad`, `registrarProducto`, `descontarExistencias` | P03, P09, P14, P15 | Aprobado | `IN35`, `IN37` | `1633b50` |
| R04 | Persistencia de clientes y rechazo de duplicados | Los clientes se recuperan normalizados y los duplicados se rechazan con las reglas existentes. | `ClienteEntidad` con índice único sobre claves de identidad | P04, P05, `MapeoPersistenciaTest` | Aprobado | `UN`, `IN35`, `IN37` | `1633b50` |
| R05 | Persistencia del carrito pendiente | El carrito y su cotización se recuperan tras reabrir y tras finalizar el proceso. | `LineaCarritoEntidad`, operaciones de carrito | P06, P14, `PersistenciaInterfazTest`, supervivencia | Aprobado | `IN35`, `IN37`, `SP35`, `SP37` | `1633b50` |
| R06 | Confirmación atómica de pedidos | Pedido, líneas, existencias y vaciado del carrito se confirman en una transacción; un fallo revierte todo. | `RepositorioClinicaPersistente.confirmarPedido` en `runInTransaction` | P08, P11, P12, P13, P18, `AlmacenamientoViewModelTest` | Aprobado | `UN`, `IN35`, `IN37` | `1633b50` |
| R07 | Importes exactos e históricos inmutables | Importes en `Long`, tasa como texto decimal y líneas con precio y nombre copiados. | `PedidoEntidad`, `LineaPedidoEntidad`, `Pedido.restaurar` | P10, P17, `MapeoPersistenciaTest`, `ReglasCompartidasTest` | Aprobado | `UN`, `IN35`, `IN37` | `1633b50` |
| R08 | Inicialización idempotente | El catálogo inicial se crea una sola vez; una base existente con catálogo vacío no se reinicializa; no hay duplicados con accesos concurrentes. | `InicializacionCatalogo.onCreate` con `CONFLICT_IGNORE` | P01, P02 (dos casos), supervivencia | Aprobado | `IN35`, `IN37`, `SP35`, `SP37` | `a512878` |
| R09 | Sin E/S bloqueante en el hilo principal (H3) | Las operaciones del repositorio se ejecutan en el planificador de almacenamiento. | Parámetro `almacenamiento` en los tres ViewModels | `AlmacenamientoViewModelTest`, `PresentacionClinicaTest` | Aprobado | `UN` | `1633b50` |
| R10 | Fuente única de verdad y revisión coherente | `revision` aumenta solo tras confirmar una transacción con cambios efectivos. | `RepositorioClinicaPersistente.escribir` | P16, P15 | Aprobado | `IN35`, `IN37` | `1633b50` |
| R11 | Selección de cliente compartida y persistente (H2) | La selección se guarda por identificador, se valida y sobrevive a la recreación y a la finalización del proceso. | Tabla `sesion`, `RepositorioRegistro.seleccionarCliente`, `DatosRegistro.clienteSeleccionado` | P07, `SeleccionClienteTest`, `AlmacenamientoViewModelTest`, `PersistenciaInterfazTest`, supervivencia | Aprobado | `UN`, `IN35`, `IN37`, `SP35`, `SP37` | `1633b50` |
| R12 | Reglas de negocio sin duplicar | La implementación en memoria y la persistente usan las mismas reglas y cumplen el mismo contrato. | `ReglasPedido.kt`, `exigirExistencias`, `cantidadAgregada` en `:datos` | `ReglasCompartidasTest`, `ContratoRepositoriosTest` | Aprobado | `UN`, `IN35`, `IN37` | `1633b50` |
| R13 | Inyección de dependencias manual y aislable | Repositorios en memoria y bases aisladas inyectables; cierre de recursos; una sola base por proceso. | `DependenciasClinica`, `persistentes()`, `close()`, `GrafoPersistenteDePrueba` | Todas las instrumentadas | Aprobado | `IN35`, `IN37` | `1633b50`, `b2294bf` |
| R14 | Supervivencia real a la finalización del proceso | Tras `am kill`, un nuevo proceso recupera cliente, selección, pedido, importes, existencias y carrito sin duplicados. | Configuración productiva | Procedimiento de supervivencia | Ver [validación](validacion-fase-2.md#supervivencia-a-la-finalización-del-proceso) | `SP35`, `SP37` | `b2294bf` |
| R15 | Copia de seguridad y extracción de datos (H5) | `allowBackup="false"` y reglas que excluyen todos los dominios. | `AndroidManifest.xml`, `reglas_extraccion_datos.xml`, `reglas_copia_seguridad.xml` | Inspección del manifiesto combinado; Lint | Comprobado | `MA`, `LI` | `a512878` |
| R16 | Sin componentes, permisos ni funciones fuera de alcance | El manifiesto combinado no agrega componentes exportados ni permisos nuevos. | Sin cambios en componentes | Inspección del manifiesto combinado | Comprobado | `MA` | `a512878` |
| R17 | Funcionalidades anteriores operativas | Las 88 pruebas heredadas resultan aprobadas. | Adaptaciones descritas en el inventario | Suites heredadas | Aprobado | `UN`, `IN35`, `IN37` | `1633b50` |
| R18 | Interfaz integrada con persistencia | Catálogo, registro, selección, carrito, compra, pedido, recreación y ausencia de duplicados verificados desde la interfaz. | Sin rediseño; textos actualizados en `strings.xml` | `PersistenciaInterfazTest`, `ClinicaComposeTest` | Aprobado | `IN35`, `IN37` | `1633b50`, `b2294bf` |
| R19 | Lint sin errores ni advertencias nuevas | 0 errores; advertencias iguales a la línea base. | Reglas de copia de seguridad | V4 | Aprobado | `LI` | `a512878` |
| R20 | Documentación y evidencias | Documentos de Fase 2, índice actualizado y manifiesto SHA-256 verificado. | `docs/semana-8/fase-2/` | Verificación del manifiesto | Ver [validación](validacion-fase-2.md#integridad-de-evidencias) | `manifiesto-sha256.txt` | Commit documental |

## Casos P01 a P18

La correspondencia entre los casos P01 a P18 solicitados y los métodos de prueba se encuentra en el [inventario de Fase 2](pruebas-fase-2.md#instrumentadas-de-integración-con-room).

## Hallazgos de Fase 1

| Hallazgo | Estado tras Fase 2 | Fundamento |
|---|---|---|
| H1 | Resuelto | Los datos se conservan en Room y sobreviven a la finalización del proceso (R01, R14). |
| H2 | Resuelto | Selección compartida y persistente por identificador (R11). |
| H3 | Resuelto para el almacenamiento | Las operaciones del repositorio se ejecutan en `Dispatchers.IO` (R09). |
| H4 | Mitigado | Ver [Validación de Fase 2](validacion-fase-2.md#estado-de-los-hallazgos). |
| H5 | Resuelto | Política explícita de copia de seguridad y extracción (R15). |
| H6 a H12 | Ver [Validación de Fase 2](validacion-fase-2.md#estado-de-los-hallazgos) | |

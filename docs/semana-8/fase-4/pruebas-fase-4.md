# Inventario de pruebas de Fase 4

Pruebas unitarias e instrumentadas correspondientes al commit `e0f795e262c6bd7e0f72bb0a91d42dab5dc3515f`; procedimientos ADB en su versión del commit `585f29d00fd78176046b9b1e3cb8656ee40b81f4`, que solo modifica esos procedimientos respecto del anterior. Los resultados se presentan en [Validación de Fase 4](validacion-fase-4.md) y su correspondencia con los requerimientos, en la [trazabilidad](trazabilidad-fase-4.md).

## Resumen

| Conjunto | Heredadas | Nuevas | Total de casos |
|---|---|---|---|
| Unitarias (`:datos`, `:utilidades`, `:app`) | 106 en 17 suites | 24 en 2 suites | 130 en 19 suites |
| Instrumentadas (`:app`) | 56 en 9 suites | 23 en 5 suites | 79 en 14 suites |
| Procedimiento externo de agenda mediante ADB | No aplica | Comprobaciones F01 a F15 | Ver [validación](validacion-fase-4.md#v5-procedimiento-externo-de-agenda) |
| Procedimiento de actualización mediante ADB | No aplica | Comprobaciones de actualización | Ver [validación](validacion-fase-4.md#v6-actualización-sobre-la-instalación-de-fase-3) |

Los identificadores G01 a G26 corresponden a los casos de dominio y repositorio definidos para esta fase. A21 a A34 continúan la numeración de pruebas instrumentadas de las fases anteriores (A01 a A20). U19 a U26 identifican las pruebas unitarias del ViewModel de la agenda; las fases anteriores solo asignaron U01 a U03, por lo que no existen U04 a U18. Un mismo caso de prueba puede cubrir varios identificadores, y un identificador puede comprobarse en más de una implementación (memoria y Room).

## Pruebas heredadas

Ninguna prueba heredada se eliminó. Las siguientes se adaptaron porque comprobaban un comportamiento que esta fase reemplaza de forma autorizada; cada adaptación conserva el propósito original de la prueba y está comentada en el código:

| Suite | Caso | Adaptación | Motivo |
|---|---|---|---|
| `ClinicaComposeTest` | Todos | Importa `createAndroidComposeRule` desde `androidx.compose.ui.test.junit4.v2`. | Resolución de [H7](../hallazgos.md#h7). Las aserciones no cambian. |
| `NavegacionSemana6Test` | Todos | Igual que la anterior. | Resolución de H7. |
| `ClinicaComposeTest` | `registraSeleccionaYConfirmaLaCompraDesdeElCatalogo` | Comprueba «Abrir agenda» en lugar de «En desarrollo» en la sección Agenda. | El marcador se reemplazó por el acceso a `AgendaActivity` ([H9](../hallazgos.md#h9)). |
| `NavegacionSemana6Test` | `permiteDeslizarHastaAgendaEnVentanaEstrecha`, `conservaElAccesoAAgendaConFuenteAmpliada`, `muestraCincoPestanasEnElAnchoHabitualDelAvd` | Igual que la anterior; siguen comprobando que la sección Agenda es alcanzable y visible. | Igual que la anterior. |
| `EnlaceExternoTest` | `laUriAutorizadaSeResuelveAMainActivityYElDetalleNoEstaExportado` (A14) | El único destino propio del filtro es `EnlaceExternoActivity`; se comprueba además que esta se exporta y que `MainActivity` sigue exportada como lanzador. | Corrección de L1 de Fase 3: el filtro se trasladó al receptor. |

Los demás casos heredados de `EnlaceExternoTest` (A15 a A17) no se modificaron y ahora recorren el receptor intermedio: el enlace se emite como antes y debe llegar a `MainActivity`.

## Pruebas unitarias nuevas

| Suite | Caso | Identificadores | Comprueba |
|---|---|---|---|
| `datos.AgendaVeterinariaTest` (sobre `ClinicaVeterinaria`, en memoria, con reloj controlado) | `registraUnaCitaValidaComoProgramada` | G01 | Registro, normalización de espacios, observaciones vacías como `null`, estado `PROGRAMADA` e identificador. |
| | `rechazaUnClienteInexistente` | G02 | `CLIENTE_INEXISTENTE` sin cambios. |
| | `rechazaMascotaMotivoYObservacionesInvalidos` | G03, G04 | Vacíos, solo signos, longitudes máximas y mínimas, caracteres de control. |
| | `rechazaFechasPasadasOActuales` | G05 | Inicio igual o anterior al instante actual. |
| | `admiteSoloLasDuracionesAutorizadas` | G06 | 15, 30, 45 y 60 minutos; rechazo del resto. |
| | `rechazaSolapamientosYAceptaIntervalosConsecutivos` | G07, G08 | Solapamientos parciales y totales; intervalos contiguos aceptados. |
| | `reprogramaConservandoLosDatosYSinConflictoConsigoMisma` | G09, G10 | Mismo identificador y datos; el intervalo propio no genera conflicto. |
| | `rechazaUnaReprogramacionIncompatible` | G11 | `SOLAPAMIENTO` sin cambios parciales. |
| | `cancelaYLiberaElIntervalo` | G12, G13 | La cita cancelada se conserva y su intervalo admite otra cita. |
| | `atiendeSoloDesdeLaHoraDeInicio` | G14, G15 | `ATENCION_ANTICIPADA` antes del inicio; `ATENDIDA` desde el inicio. |
| | `rechazaTransicionesDesdeEstadosTerminales` | G16 | Reprogramar, atender o cancelar una cita atendida o cancelada. |
| | `registrosConcurrentesIncompatiblesProducenUnaSolaCita` | G19 | Hilos sincronizados con `CyclicBarrier`; un registro y un `SOLAPAMIENTO`. |
| | `reprogramacionesConcurrentesNoProducenSolapamientos` | G20 | Dos citas reprogramadas a la vez al mismo horario. |
| | `ordenaYFiltraLasCitas` | G21 | Grupos, orden ascendente y descendente, empates por identificador y filtros. |
| | `publicaRevisionSoloTrasCambiosConfirmados` | G23 | Rechazos y operaciones sin cambios no publican revisión. |
| | `informaHorasLocalesInexistentesYAmbiguas` | G26 | Localiza las transiciones de `America/Santiago` con `ZoneRules.nextTransition`; rechaza horas inexistentes y ambiguas y acepta las horas válidas próximas. |
| `AgendaViewModelTest` (repositorio en memoria, despachadores de prueba) | `validaElFormularioDeFormaReactiva` | U19 | Errores al editar o al guardar; sin registro. |
| | `registraSinModificarLaSeleccionComercial` | U20 | Registro desde el formulario; el cliente seleccionado para compras no cambia. |
| | `conservaElFormularioAnteUnConflictoDeDisponibilidad` | U21 | Conflicto surgido entre la edición y la confirmación; aviso y formulario intacto. |
| | `cancelarYAtenderRequierenConfirmacion` | U22 | Confirmación pendiente; descartarla no modifica datos. |
| | `reprogramaDesdeElFormulario` | U23 | Formulario prellenado, mismo identificador. |
| | `restauraElFiltroYElBorradorDesdeElEstadoGuardado` | U24 | `SavedStateHandle`. |
| | `informaHorasLocalesInexistentes` | U25 | Error asociado al campo Hora. |
| | `informaElErrorDeLecturaYPermiteReintentar` | U26 | Estado de error y reintento. |

## Pruebas instrumentadas nuevas

| Suite | Caso | Identificadores | Comprueba |
|---|---|---|---|
| `persistencia.AgendaRoomTest` (Room en un archivo temporal) | `conservaLasCitasYSusEstadosAlReabrirLaBase` | G17, G18 | Citas en los tres estados tras cerrar y reabrir la base. |
| | `aplicaLasReglasDeDisponibilidadEnRoom` | G07, G08, G11 | Consulta de solapamientos y regla de dominio sobre Room. |
| | `registrosConcurrentesIncompatiblesProducenUnaSolaCita` | G19 | Transacciones reales de SQLite concurrentes. |
| | `reprogramacionesYCancelacionesConcurrentesPreservanLaConsistencia` | G20 | Reprogramaciones al mismo horario y cancelaciones simultáneas de una cita. |
| | `mantieneLaIntegridadEntreClientesYCitas` | G22 | La clave foránea rechaza citas huérfanas y la eliminación de un cliente con citas. |
| | `lasOperacionesDeAgendaNoModificanDatosComerciales` | G23, G24 | Revisión tras confirmar; estado comercial idéntico. |
| `persistencia.MigracionRoomTest` | `migraDeLaVersion1ALa2ConservandoLosDatosComerciales` | G25 | Base v1 creada desde `1.json` y poblada; migración y validación de Room; estructura contrastada con `2.json`; datos comerciales idénticos; registro y recuperación de una cita; sin duplicar el catálogo inicial. |
| `AgendaActivityTest` | `abreLaAgendaDesdeMainActivityYRegresaConElEstadoComercialIntacto` | A21, A26 | Intent explícito sin datos, componente no exportado, regreso con sección, selección y carrito intactos. |
| | `sinClientesOfreceIrALaSeccionClientes` | A22 | Estado sin clientes; resultado que muestra Clientes. |
| | `registraUnaCitaYRechazaUnHorarioIncompatible` | A23 | Validación reactiva, selectores de cliente, fecha y hora, registro, rechazo de solapamiento con el formulario conservado y corrección. |
| | `reprogramaCancelaYAtiendeConConfirmacionYFiltra` | A24 | Reprogramación, cancelación y atención confirmadas; filtros e historial. |
| | `conservaElEstadoAlRecrearYRecuperaLasCitasDesdeRoom` | A25 | Recreación con filtro y borrador; recuperación desde Room tras reconstruir el grafo de dependencias. |
| `AgendaInterfazTest` (`DeviceConfigurationOverride`) | `ventanaEstrecha`, `ventanaAmpliaLimitaYCentraElListado` | A27 | 360 dp; 1200 dp con el listado limitado a 680 dp y centrado. |
| | `horizontalConTemaOscuro` | A28 | Orientación horizontal y tema oscuro. |
| | `fuenteAmpliada` | A29 | Fuente al 200 % en ventana estrecha. |
| | `formularioConFuenteAmpliadaYPocaAltura` | A30 | Errores asociados a sus campos con fuente al 150 % y 360 dp de altura. |
| | `estadoDeCarga`, `estadoDeErrorOfreceReintentar` | A27 | Estados de carga y de error. |
| `EnlaceAgendaTest` | `conLaAgendaVisibleElEnlaceMuestraElHistorial` | A31 | La misma `MainActivity` muestra el historial, la agenda se cierra, el receptor no queda en la pila y una recreación posterior no repite el enlace. |
| | `conElDetalleVisibleElEnlaceMuestraElHistorial` | A32 | Igual con `DetallePedidoActivity`. |
| | `unEnlaceInvalidoConLaAgendaVisibleSeRechazaSinMutaciones` | A33 | Aviso «Enlace no admitido» y estado comercial y de agenda intactos. |
| | `elReenvioNoPropagaExtrasNiFlagsDelEmisor` | A34 | El Intent reenviado contiene solo acción, URI, componente y flags fijos. |

`PruebasAgenda.kt` contiene los elementos compartidos: reloj ajustable, grafo de dependencias sobre una base temporal y datos ficticios.

## Procedimiento externo de agenda

[`validacion_fase4.py`](../herramientas/validacion_fase4.py) complementa [`validacion_fase3.py`](../herramientas/validacion_fase3.py), que no se modifica y del que reutiliza la preparación de datos. Opera la interfaz real mediante `input` y `uiautomator` sobre el APK debug de la configuración productiva. Las comprobaciones se agrupan según los 15 elementos de la validación externa solicitada:

| Id | Comprobación |
|---|---|
| F01 | Apertura de `AgendaActivity` desde `MainActivity` y estado vacío. |
| F02 | Registro de un cliente ficticio: lo realiza la preparación heredada de `validacion_fase3.py`; no tiene comprobaciones propias en este procedimiento. |
| F03 | Registro de citas con los selectores reales; el cliente seleccionado se propone como valor inicial. |
| F04 | Rechazo de un intervalo incompatible con el formulario conservado. |
| F05 | Reprogramación. |
| F06 | Cancelación confirmada. |
| F07 | Historial, filtros y atención confirmada en la hora de inicio. |
| F08 | Recreación con borrador abierto (rotación, tema oscuro y fuente ampliada). |
| F09 | Finalización del proceso con `am kill`, repetido hasta que no queda proceso, con la agenda abierta en una tarea creada desde el Intent del lanzador; PID anterior y posterior; reinicio desde el lanzador con la tarea restaurada sin duplicar `MainActivity`. |
| F10 | Recuperación de las citas y sus estados. |
| F11 | Conservación de los datos comerciales (comparación de tablas). |
| F12 | Rechazo de la apertura externa directa de `AgendaActivity` (`Permission Denial`). |
| F13 | Enlace con la agenda visible, con la aplicación en segundo plano, consecutivo, con la aplicación cerrada y tras finalizar el proceso con la agenda abierta; botón Atrás. |
| F14 | Enlace con `DetallePedidoActivity` visible. |
| F15 | Ausencia de mutaciones por entradas externas, incluida una URI no admitida; Logcat del UID de la aplicación sin datos ficticios ingresados; las apariciones fuera de ese UID deben provenir de `uiautomator` o de las órdenes ADB del propio procedimiento registradas por `adbd`. |

## Procedimiento de actualización

[`actualizacion_fase4.py`](../herramientas/actualizacion_fase4.py) instala el APK generado desde el commit de Fase 3 (`417324b`) mediante una extracción independiente, registra datos comerciales con esa versión, actualiza con `adb install -r` (sin desinstalar ni borrar datos) y realiza las comprobaciones siguientes, que se registran con estos nombres:

| Etapa | Comprobaciones |
|---|---|
| Versión anterior | «Versión anterior: la sección Agenda está en desarrollo»; «Versión anterior: esquema 1 sin tabla citas». |
| Actualización | «Actualización con install -r aceptada»; «Misma fecha de primera instalación (actualización, no reinstalación)»; «La versión nueva inicia». |
| Datos y esquema | «Esquema migrado a la versión 2 con la tabla citas vacía»; «Tablas comerciales idénticas tras la actualización»; «Selección de cliente conservada»; «Carrito pendiente conservado»; «Historial conservado». |
| Agenda | «La sección Agenda ofrece abrir la agenda»; «Se abre AgendaActivity»; «Cita registrada tras la actualización»; «Proceso finalizado»; «Nuevo proceso»; «Cita recuperada en la interfaz»; «Cita recuperada de la base». |
| Funciones comerciales | «Datos comerciales intactos tras usar la agenda»; «Pedido PED-002 confirmado tras la actualización»; «Dos pedidos y carrito vacío»; «PED-001 sin cambios». |
| Entorno | «Ajustes del sistema restablecidos». |

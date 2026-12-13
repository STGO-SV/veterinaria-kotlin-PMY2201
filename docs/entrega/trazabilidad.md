# Trazabilidad académica

Esta matriz relaciona los cinco criterios de la rúbrica de Semana 8 con la implementación, las pruebas y las evidencias de la versión validada (`c5dbcbf`). Los puntajes indicados corresponden a la rúbrica; este documento no asigna calificación, que corresponde al docente.

Abreviaturas usadas en las tablas:

- **API 35/37:** suites instrumentadas de Fase 8.
- **Cap. NN:** captura del [índice de evidencias](evidencias/README.md).
- **Integración:** secuencia externa de Fase 8.

## 1. Componentes fundamentales de Android (25 puntos)

| Requisito | Implementación y archivos | Pruebas | Evidencias |
|---|---|---|---|
| Service que notifica cambios de estado de forma automática, también en segundo plano | [`ServicioEstadoPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ServicioEstadoPedidos.kt) (Started Service no exportado); [`AvisosLocales`](../../app/src/main/java/cl/duoc/veterinariaapp/AvisosLocales.kt) | `AvisosFase5Test`, `EstadoPedidoRoomTest`, `DetallePedidoViewModelTest` | Cap. 09 y 10; integración (Service activo en segundo plano, aviso y transición persistida) |
| Broadcast Receiver ante un evento real del sistema | [`ReceptorAlimentacion`](../../app/src/main/java/cl/duoc/veterinariaapp/ReceptorAlimentacion.kt), registrado en [`VeterinariaApplication`](../../app/src/main/java/cl/duoc/veterinariaapp/VeterinariaApplication.kt) | `AvisosFase5Test` | Cap. 11; integración (`adb emu power ac off/on`) |
| Content Provider con acceso solo para aplicaciones autorizadas | [`ProveedorPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ProveedorPedidos.kt), [`ContratoPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ContratoPedidos.kt), permisos `signature` en el [manifiesto](../../app/src/main/AndroidManifest.xml); consumidor [`:consumidor-pedidos`](../../consumidor-pedidos/src/androidTest/java/cl/duoc/veterinariaapp/consumidor/ConsultaExternaTest.kt) | `ProveedorPedidosTest`; `ConsultaExternaTest` en las variantes `autorizado` y `sinPermiso` | [Autorizada](evidencias/resultados/provider-autorizado-api35.txt), [sin permiso](evidencias/resultados/provider-sin-permiso-api35.txt), [shell](evidencias/resultados/provider-denegacion-shell-api35.txt) |
| Activities y persistencia de soporte | `MainActivity`, `DetallePedidoActivity`, `AgendaActivity`; Room ([`BaseDatosClinica`](../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/BaseDatosClinica.kt)) con migraciones 1→2→3 | `PersistenciaRoomTest`, `AgendaRoomTest`, `MigracionRoomTest` (G25 y G26) | Integración (persistencia tras `am kill`) |

Limitaciones:

- El Service usa `START_NOT_STICKY`: si el sistema finaliza el proceso durante un cambio, el cambio no se reintenta. La transacción garantiza que el cambio se aplique completo o no se aplique.
- El receptor está registrado dinámicamente, así que solo actúa mientras existe el proceso. Desde Android 8, `ACTION_POWER_CONNECTED` no admite registro en el manifiesto.
- El permiso `signature` se apoya en la clave de depuración compartida del equipo que compila.
- El Provider no notifica cambios a los consumidores (sin `ContentObserver`).

## 2. Interfaz Jetpack Compose y Material Theme 3 (25 puntos)

| Requisito | Implementación y archivos | Pruebas | Evidencias |
|---|---|---|---|
| Logotipo e identidad visual | `Image` con descripción accesible en [`PantallaClinica`](../../app/src/main/java/cl/duoc/veterinariaapp/PantallaClinica.kt); tema en [`themes.xml`](../../app/src/main/res/values/themes.xml) y `MaterialTheme` | `InterfazFase7Test` (I01) | Cap. 01 y 13 |
| Navegación entre secciones | Pestañas, menú y fundidos (`PantallaClinica`, [`SeccionesClinica`](../../app/src/main/java/cl/duoc/veterinariaapp/SeccionesClinica.kt)) | `NavegacionSemana6Test`, `InterfazFase7Test` (I02) | Cap. 01 |
| Formularios con validación | `OutlinedTextField` de clientes, productos, cantidad (en tiempo real) y citas | `ClinicaComposeTest`, `InterfazFase7Test` (I03), `AgendaInterfazTest` | Cap. 02 y 07 |
| Historial dinámico | `LazyColumn` en [`SeccionPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/SeccionPedidos.kt), con estado y acceso a las transiciones | `InterfazFase7Test` (I04, I05) | Cap. 03, 04 y 10 |
| Detalle y agenda | [`PantallaDetallePedido`](../../app/src/main/java/cl/duoc/veterinariaapp/PantallaDetallePedido.kt), [`PantallaAgenda`](../../app/src/main/java/cl/duoc/veterinariaapp/PantallaAgenda.kt) | `DetallePedidoInterfazTest`, `AgendaInterfazTest` | Cap. 05 y 08 |
| Responsividad | Distribución adaptable por ancho; fuente ampliada; tema oscuro | `NavegacionSemana6Test` (incluida I06) | Cap. 05, 12 y 13 |

Limitación: en pantallas estrechas con fuente ampliada, la primera tarjeta del historial puede quedar parcialmente bajo el borde; se alcanza desplazando la lista.

## 3. Intents explícitos e implícitos (20 puntos)

| Requisito | Implementación y archivos | Pruebas | Evidencias |
|---|---|---|---|
| Intent explícito hacia el detalle | [`DetallePedidoActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/DetallePedidoActivity.kt) con el identificador del pedido como extra | `DetallePedidoActivityTest` | Cap. 05; integración |
| Intent explícito hacia la agenda | [`AgendaActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/AgendaActivity.kt) | `AgendaActivityTest` | Cap. 08; integración |
| Intent implícito para compartir | `ACTION_SEND` con `Intent.createChooser` en `DetallePedidoActivity` | `DetallePedidoActivityTest`, `ResumenCompartidoTest` | Cap. 06 |
| Intent implícito entrante (enlace externo) | `VIEW veterinariaapp://pedidos` en [`EnlaceExternoActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/EnlaceExternoActivity.kt) y [`EnlaceExterno`](../../app/src/main/java/cl/duoc/veterinariaapp/EnlaceExterno.kt) | `EnlaceExternoTest`, `EnlaceAgendaTest`, `RaizDeTareaTest`, `SolicitudExternaTest` | Integración (historial con una sola `MainActivity`) |
| `PendingIntent` de la notificación | `AvisosLocales`, inmutable, hacia el historial | `AvisosFase5Test` | Cap. 10 |

## 4. Pruebas de funcionamiento e integración (20 puntos)

| Requisito | Acreditación |
|---|---|
| Pruebas unitarias | 136 de 136 aprobadas y vigentes. Las 53 de `:app` se ejecutaron en Fase 8; las de `:datos` y `:utilidades`, que no cambiaron, quedaron `UP-TO-DATE` |
| Pruebas instrumentadas en dos versiones de Android | 102 de 102 en API 35 y 102 de 102 en API 37 ([XML](evidencias/resultados/)) |
| Integración entre componentes | 38 de 38 comprobaciones externas en API 35 ([resultado](evidencias/resultados/integracion-api35.json)) |
| Dispositivo físico | Validación manual en un teléfono Xiaomi, con comprobaciones manuales aprobadas y capturas parciales ([detalle](pruebas-validacion.md#validación-complementaria-en-dispositivo-físico)) |
| Compilación y análisis estático | Debug y release correctas; Lint con 0 errores |

Detalle, reproducción y limitaciones: [Pruebas y validación](pruebas-validacion.md).

## 5. Documentación y evidencias (10 puntos)

| Requisito | Acreditación |
|---|---|
| Punto de entrada | [README principal](../../README.md) |
| Arquitectura y componentes | [Arquitectura](arquitectura.md) |
| Uso de la aplicación | [Manual de usuario](manual-usuario.md) |
| Resultados y reproducción | [Pruebas y validación](pruebas-validacion.md) |
| Evidencias con procedencia e integridad | [Índice de evidencias](evidencias/README.md) y [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) |
| Contenido del entregable | [Contenido del ZIP](contenido-zip.md) |

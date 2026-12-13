# Arquitectura y componentes Android

Este documento describe la arquitectura de la versión validada (`c5dbcbf`). Las rutas de los enlaces son relativas a esta carpeta.

## Módulos

| Módulo | Tipo | Responsabilidad | Depende de |
|---|---|---|---|
| [`:app`](../../app/build.gradle.kts) | Aplicación Android | Activities, Compose, ViewModels, persistencia Room, Service, Broadcast Receiver y Content Provider | `:datos`, `:utilidades` |
| [`:datos`](../../datos/build.gradle.kts) | Biblioteca JVM | Modelo comercial: clientes, catálogo, inventario, carrito, pedidos, estados, importes y agenda; contratos de repositorio | `:utilidades` |
| [`:utilidades`](../../utilidades/build.gradle.kts) | Biblioteca JVM | Validación, normalización de identidad y teléfonos, formato CLP | — |
| [`:consumidor-pedidos`](../../consumidor-pedidos/build.gradle.kts) | Aplicación auxiliar de prueba | Dos variantes sin interfaz (`autorizado`, `sinPermiso`) que consultan el Content Provider desde otra identidad | — |

El modelo comercial no depende de Android y se prueba en la JVM. `:app` adapta ese modelo a Room y a la interfaz.

## MVVM y estado

```mermaid
flowchart LR
    UI["Compose<br/>PantallaClinica, PantallaDetallePedido, PantallaAgenda"] -->|eventos| VM["ViewModels<br/>MainViewModel, RegistroViewModel, ConsultaViewModel,<br/>DetallePedidoViewModel, AgendaViewModel"]
    VM -->|StateFlow de solo lectura| UI
    VM -->|contratos de RepositoriosClinica| R["RepositorioClinicaPersistente"]
    R --> DAO["ClinicaDao (Room)"]
    R -->|revision| VM
```

- **Composición.** [`VeterinariaApplication`](../../app/src/main/java/cl/duoc/veterinariaapp/VeterinariaApplication.kt) construye un único grafo de dependencias (`DependenciasClinica`), que comparten todas las Activities. También crea los canales de notificación y registra el receptor.
- **ViewModels.** [`MainViewModel`](../../app/src/main/java/cl/duoc/veterinariaapp/MainViewModel.kt) gestiona el resumen; [`RegistroViewModel`](../../app/src/main/java/cl/duoc/veterinariaapp/RegistroViewModel.kt), los clientes, el carrito, la confirmación y el historial; [`ConsultaViewModel`](../../app/src/main/java/cl/duoc/veterinariaapp/ConsultaViewModel.kt), el catálogo; [`DetallePedidoViewModel`](../../app/src/main/java/cl/duoc/veterinariaapp/DetallePedidoViewModel.kt), el detalle y los cambios de estado; [`AgendaViewModel`](../../app/src/main/java/cl/duoc/veterinariaapp/AgendaViewModel.kt), las citas.
- **Contratos.** Cada ViewModel recibe solo la interfaz que necesita, definida en [`RepositoriosClinica.kt`](../../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/repositorio/RepositoriosClinica.kt). El repositorio publica un contador `revision` que los ViewModels observan para volver a leer tras cada cambio, incluso cuando el cambio proviene del Service.
- **Hilos.** Las lecturas y escrituras se ejecutan en un despachador de E/S. Room rechaza el hilo principal.

## Persistencia Room

- **Base y DAO.** La base es [`BaseDatosClinica`](../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/BaseDatosClinica.kt) (versión 3) y su acceso, [`ClinicaDao`](../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/ClinicaDao.kt). Las entidades están en [`Entidades.kt`](../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/Entidades.kt) y la implementación en [`RepositorioClinicaPersistente`](../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/RepositorioClinicaPersistente.kt).
- **Transacciones.** Confirmar un pedido descuenta existencias y registra el pedido en una sola transacción. Cancelarlo repone las existencias en la misma transacción que cambia el estado, y el `UPDATE` exige el estado leído para que una solicitud repetida no se aplique dos veces.
- **Migraciones.** Ambas son explícitas y no destructivas; los esquemas exportados están en [`app/schemas`](../../app/schemas):
  - `MIGRACION_1_2` agrega la tabla de citas.
  - `MIGRACION_2_3` agrega `pedidos.estado` con valor `CONFIRMADO` para los pedidos existentes: ya estaban confirmados y la versión 2 no registraba avances posteriores.

  Las pruebas G25 (de 1 a 3) y G26 (de 2 a 3) de [`MigracionRoomTest`](../../app/src/androidTest/java/cl/duoc/veterinariaapp/persistencia/MigracionRoomTest.kt) verifican la conservación de los datos y el estado inicial.

## Componentes Android e integración

| Componente | Clase | Función |
|---|---|---|
| Activity principal | [`MainActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/MainActivity.kt) | Pestañas Clientes, Productos, Carrito, Pedidos y Agenda ([`PantallaClinica`](../../app/src/main/java/cl/duoc/veterinariaapp/PantallaClinica.kt)) |
| Activity de detalle | [`DetallePedidoActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/DetallePedidoActivity.kt) | Detalle, cambios de estado y compartir; no exportada; se abre con un Intent explícito con el identificador del pedido |
| Activity de agenda | [`AgendaActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/AgendaActivity.kt) | Registro, reprogramación, atención y cancelación de citas; no exportada |
| Enlace externo | [`EnlaceExternoActivity`](../../app/src/main/java/cl/duoc/veterinariaapp/EnlaceExternoActivity.kt) | Recibe el Intent implícito `VIEW veterinariaapp://pedidos`, valida la URI y abre el historial sin duplicar `MainActivity` |
| Service | [`ServicioEstadoPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ServicioEstadoPedidos.kt) | Started Service no exportado: aplica el cambio de estado fuera del hilo principal y publica el aviso |
| Avisos | [`AvisosLocales`](../../app/src/main/java/cl/duoc/veterinariaapp/AvisosLocales.kt) | Canales, comprobación de `POST_NOTIFICATIONS` y `PendingIntent` inmutable hacia el historial |
| Broadcast Receiver | [`ReceptorAlimentacion`](../../app/src/main/java/cl/duoc/veterinariaapp/ReceptorAlimentacion.kt) | `ACTION_POWER_CONNECTED`, registrado dinámicamente como no exportado; no modifica datos |
| Content Provider | [`ProveedorPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ProveedorPedidos.kt), [`ContratoPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ContratoPedidos.kt) | Lectura de identificador, estado, total y fecha de los pedidos |

```mermaid
sequenceDiagram
    participant H as Historial (MainActivity)
    participant D as DetallePedidoActivity
    participant S as ServicioEstadoPedidos
    participant R as Room
    participant N as Notificación
    participant P as ProveedorPedidos
    H->>D: Intent explícito (EXTRA_ID_PEDIDO)
    D->>S: startService (cambio de estado)
    S->>R: transacción validada
    S->>N: aviso local (sin datos personales)
    N->>H: PendingIntent → EnlaceExternoActivity → historial
    P->>R: consulta de solo lectura (otra aplicación autorizada)
```

Los estados avanzan en orden: `CONFIRMADO`, `EN_PREPARACION`, `LISTO_PARA_RETIRO` y `ENTREGADO`. Mientras el pedido no esté entregado, puede pasar a `CANCELADO`. `ENTREGADO` y `CANCELADO` son terminales ([`EstadoPedido`](../../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/EstadoPedido.kt)).

## Seguridad y permisos

- **Exportación.** Solo están exportados `MainActivity` (lanzador), `EnlaceExternoActivity` (enlace validado) y `ProveedorPedidos` (protegido por permiso). El detalle, la agenda y el Service no se exportan.
- **Avisos.** Son notificaciones locales del dispositivo: no se envían a clientes ni a servidores. Desde Android 13, el permiso `POST_NOTIFICATIONS` se solicita en contexto al cambiar un estado. Si se deniega, el cambio se guarda igual y solo se omite el aviso. Los avisos no incluyen datos personales.
- **Receptor.** `ACTION_POWER_CONNECTED` es un broadcast protegido: otra aplicación no puede simularlo. El receptor se registra con `RECEIVER_NOT_EXPORTED`.
- **Content Provider:**
  - Lectura con `cl.duoc.veterinariaapp.permission.LEER_PEDIDOS`, de nivel `signature`: solo lo obtienen las aplicaciones firmadas con el mismo certificado.
  - Escritura protegida por un permiso distinto que nadie solicita; además, el proveedor rechaza las operaciones de escritura.
  - Sin permisos de URI.
  - No admite filtros, ordenamientos ni columnas fuera del contrato. Ningún parámetro externo llega a texto SQL.
- **Datos compartidos.** El resumen de un pedido se comparte con `ACTION_SEND` mediante el selector del sistema y no incluye datos de contacto del cliente.
- **Copia de seguridad.** La base local queda fuera de la copia y la transferencia de datos del sistema (reglas en `res/xml`).

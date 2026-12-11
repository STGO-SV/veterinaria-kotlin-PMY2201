# Diseño de la agenda veterinaria

Este documento describe el diseño implementado en Fase 4: el dominio de citas, su persistencia en Room y la migración del esquema, el tratamiento de la concurrencia y del tiempo, la integración de `AgendaActivity` y la corrección de la apertura externa del historial pendiente de Fase 3. Los resultados que acreditan cada punto se encuentran en [Validación de Fase 4](validacion-fase-4.md) y la correspondencia con los requerimientos, en la [trazabilidad](trazabilidad-fase-4.md).

## Contexto y estado anterior

Hasta Fase 3, la sección Agenda de `MainActivity` mostraba el marcador «En desarrollo» ([H9](../hallazgos.md#h9)). La base Room estaba en la versión 1 del esquema, con las tablas comerciales de Fase 2 (`productos`, `clientes`, `carrito`, `pedidos`, `lineas_pedido` y `sesion`). El informe de Fase 3 registró la limitación L1: con `DetallePedidoActivity` visible, el enlace `veterinariaapp://pedidos` traía la tarea al frente sin mostrar el historial ([diseño de Fase 3](../fase-3/diseno-actividades-intents.md#limitaciones-conocidas)). Las pruebas `ClinicaComposeTest` y `NavegacionSemana6Test` usaban la API deprecada `createAndroidComposeRule` ([H7](../hallazgos.md#h7)).

Fase 4 incorpora una agenda de citas veterinarias con una sola capacidad de atención y estado persistente, corrige L1 y resuelve H7. No incorpora notificaciones, recordatorios, Services, Broadcast Receivers, Content Providers, AlarmManager, WorkManager, sincronización, autenticación, fichas clínicas, varios profesionales o sucursales, facturación ni citas recurrentes.

## Arquitectura

```mermaid
flowchart LR
    Externo["Otra aplicación o ADB<br/>veterinariaapp://pedidos"] --> Receptor["EnlaceExternoActivity<br/>(exportada, sin interfaz)"]
    Receptor -- "Intent explícito<br/>NEW_TASK + CLEAR_TOP + SINGLE_TOP" --> Main["MainActivity<br/>(launcher, singleTop)"]
    Main -- "Intent explícito<br/>StartActivityForResult" --> Agenda["AgendaActivity<br/>(no exportada)"]
    Main -- "Intent explícito" --> Detalle["DetallePedidoActivity<br/>(no exportada)"]
    Agenda --> VM["AgendaViewModel<br/>SavedStateHandle"]
    VM -- "RepositorioAgenda" --> Repo["RepositorioClinicaPersistente"]
    Main --> VMs["MainViewModel, RegistroViewModel,<br/>ConsultaViewModel"]
    VMs --> Repo
    Repo -- "runInTransaction" --> Room[("BaseDatosClinica<br/>esquema 2")]
    Repo -. "revision (StateFlow)" .-> VM
    Repo -. "revision (StateFlow)" .-> VMs
```

Todas las Activities obtienen sus ViewModels de la misma fábrica de `DependenciasClinica`, que comparte una única instancia de `RepositorioClinicaPersistente` (fuente única de verdad). Ese repositorio implementa `RepositorioRegistro`, los contratos comerciales anteriores y el nuevo `RepositorioAgenda`. Cualquier mutación confirmada incrementa el flujo `revision`; cada ViewModel vuelve a leer al observar el cambio.

## Componentes y responsabilidades

| Componente | Módulo | Responsabilidad |
|---|---|---|
| `Cita`, `EstadoCita`, `DuracionCita`, `SolicitudCita` | `:datos` | Modelo de dominio inmutable de una cita y de una solicitud de registro. |
| `ReglasAgenda.kt` | `:datos` | Validación de datos, resolución de horas locales, disponibilidad, transiciones de estado y clasificación del listado. Funciones puras, sin Android. |
| `ConsultaAgenda`, `RepositorioAgenda` | `:datos` | Contratos de consulta y de mutación de la agenda. |
| `ClinicaVeterinaria` | `:datos` | Implementación en memoria (pruebas JVM); serializa las operaciones con `@Synchronized`. |
| `CitaEntidad`, `ClinicaDao`, `MIGRACION_1_2` | `:app` | Tabla `citas`, consultas, actualizaciones condicionadas y migración del esquema 1 al 2. |
| `RepositorioClinicaPersistente` | `:app` | Implementación persistente de los contratos comerciales y de agenda, con transacciones exclusivas. |
| `AgendaActivity` | `:app` | Activity no exportada; compone `PantallaAgenda` y devuelve un resultado si el usuario pide ir a Clientes. |
| `AgendaViewModel` | `:app` | Estado de la pantalla: filtro, formulario, validación reactiva, disponibilidad, confirmaciones, avisos y operaciones. |
| `PantallaAgenda.kt` | `:app` | Interfaz Compose con Material 3: listado diferido, filtros, tarjetas, formulario, selectores y diálogos. |
| `EnlaceExternoActivity` | `:app` | Receptor del enlace externo; reenvía a `MainActivity` solo la acción y la URI. |

## Modelo de dominio

| Campo | Tipo | Regla |
|---|---|---|
| `id` | `Long` | Identificador estable asignado al registrar (clave autogenerada en Room). Se conserva al reprogramar. |
| `cliente` | `Cliente` | Debe estar registrado. En Room se almacena solo la clave `cliente_id`; nombre y contacto se leen de `clientes`. |
| `mascota` | `String` | Obligatorio, de 1 a 40 caracteres tras normalizar espacios, con al menos una letra y sin caracteres de control. |
| `motivo` | `String` | Obligatorio, de 3 a 120 caracteres, con al menos una letra y sin caracteres de control. |
| `inicio` | `Instant` | Debe ser estrictamente posterior al instante actual al registrar o reprogramar. |
| `duracion` | `DuracionCita` | 15, 30, 45 o 60 minutos; 30 por omisión. |
| `estado` | `EstadoCita` | `PROGRAMADA`, `ATENDIDA` o `CANCELADA`. |
| `observaciones` | `String?` | Opcional, hasta 500 caracteres; vacío se guarda como `null`. |

El intervalo ocupado por una cita es semiabierto, `[inicio, inicio + duración)`: dos citas consecutivas (una termina a las 10:30 y la siguiente comienza a las 10:30) no se solapan. `toString` de `Cita` no incluye datos personales, para que no lleguen a registros ni a mensajes de error.

### Ciclo de vida de una cita

```mermaid
stateDiagram-v2
    [*] --> PROGRAMADA: registrar (cliente existente,<br/>inicio futuro, intervalo libre)
    PROGRAMADA --> PROGRAMADA: reprogramar (mismo id,<br/>inicio futuro, intervalo libre)
    PROGRAMADA --> ATENDIDA: atender (confirmado,<br/>inicio alcanzado)
    PROGRAMADA --> CANCELADA: cancelar (confirmado)
    ATENDIDA --> [*]
    CANCELADA --> [*]
```

`ATENDIDA` y `CANCELADA` son terminales: no admiten reprogramación ni nuevas transiciones (`ESTADO_NO_PERMITIDO`) y se conservan como historial. No existe borrado físico. Una cita programada cuya hora de inicio ya pasó no cambia de estado sola; se muestra en el grupo «Hora de inicio cumplida, pendientes de registrar» hasta que se marque como atendida o se cancele.

## Reglas de negocio

| Operación | Reglas | Rechazos posibles |
|---|---|---|
| Registrar | Cliente registrado; mascota y motivo válidos; observaciones válidas; duración admitida; inicio futuro; intervalo libre de citas programadas. La cita comienza `PROGRAMADA`. | `CLIENTE_INEXISTENTE`, `MASCOTA_INVALIDA`, `MOTIVO_INVALIDO`, `OBSERVACIONES_INVALIDAS`, `DURACION_INVALIDA`, `FECHA_PASADA`, `SOLAPAMIENTO` |
| Reprogramar | Solo citas `PROGRAMADA`; nuevo inicio futuro; intervalo libre excluyendo la propia cita. Conserva identificador, cliente, mascota, motivo y observaciones. Sin cambios parciales: si algo falla, la cita queda como estaba. | `CITA_INEXISTENTE`, `ESTADO_NO_PERMITIDO`, `FECHA_PASADA`, `SOLAPAMIENTO` |
| Atender | Solo citas `PROGRAMADA` cuya hora de inicio ya llegó; acción explícita y confirmada en la interfaz. | `CITA_INEXISTENTE`, `ESTADO_NO_PERMITIDO`, `ATENCION_ANTICIPADA` |
| Cancelar | Solo citas `PROGRAMADA`; acción explícita y confirmada. La cita se conserva y su intervalo queda libre. | `CITA_INEXISTENTE`, `ESTADO_NO_PERMITIDO` |

Solo las citas `PROGRAMADA` ocupan la capacidad de atención. No se modelan horarios de funcionamiento ni varios profesionales. Toda operación rechazada lanza `RechazoCita` con su motivo (y, en un solapamiento, la cita en conflicto) y no modifica datos.

## Representación temporal

- La zona de la clínica es `America/Santiago` (`ZONA_CLINICA`), una región con reglas de horario de verano, no un desplazamiento fijo.
- El inicio se persiste como instante absoluto en milisegundos desde la época (`inicio`, `INTEGER`) y la duración en minutos (`duracion_minutos`). La comparación de solapamientos se hace sobre instantes, por lo que no depende de la zona del dispositivo.
- La interfaz trabaja con fecha y hora locales de Santiago. `resolverHoraLocal` usa `ZoneRules.getValidOffsets`: sin desplazamientos válidos la hora no existe (salto de primavera) y con dos es ambigua (retroceso de otoño). Ambas se rechazan con mensajes explícitos (`HORA_LOCAL_INEXISTENTE`, `HORA_LOCAL_AMBIGUA`) en lugar de ajustarse en silencio.
- El reloj se inyecta (`java.time.Clock`) en los repositorios y en `AgendaViewModel`. Las pruebas usan relojes controlables y expresan los instantes de forma relativa; G26 localiza las transiciones de Santiago con `ZoneRules.nextTransition`, sin fechas absolutas que puedan quedar obsoletas.
- `AgendaViewModel` actualiza su instante de referencia cada 30 segundos mientras existe. Esto solo cambia la clasificación del listado y la disponibilidad de la acción «Marcar atendida»; ninguna cita cambia de estado por el paso del tiempo.

## Persistencia y esquema Room

```mermaid
erDiagram
    clientes ||--o{ citas : "cliente_id (ON DELETE RESTRICT)"
    clientes ||--o{ pedidos : "cliente_id"
    pedidos ||--|{ lineas_pedido : "pedido_id"
    productos ||--o{ carrito : "producto_id"
    clientes |o--o| sesion : "cliente_seleccionado_id"
    citas {
        INTEGER id PK
        INTEGER cliente_id FK
        TEXT mascota
        TEXT motivo
        INTEGER inicio "epoch ms UTC"
        INTEGER duracion_minutos
        TEXT estado "PROGRAMADA, ATENDIDA, CANCELADA"
        TEXT observaciones "nullable"
    }
```

El diagrama muestra la tabla nueva y las relaciones existentes que la rodean; el detalle de las tablas comerciales se encuentra en el [esquema de Fase 2](../fase-2/esquema-base-datos.md), que no cambia.

| Elemento | Definición | Propósito |
|---|---|---|
| Clave foránea `cliente_id` → `clientes.id` | `ON DELETE RESTRICT` | Impide citas huérfanas y la eliminación de un cliente con citas. |
| `index_citas_cliente_id` | (`cliente_id`) | Índice de la clave foránea. |
| `index_citas_estado_inicio` | (`estado`, `inicio`) | Consulta de citas programadas por intervalo y de las futuras. |

Consultas y escrituras de `ClinicaDao` agregadas:

- `citasSolapadas(inicio, fin, excluir)` devuelve las citas `PROGRAMADA` distintas de `excluir` con `inicio < :fin AND inicio + duracion_minutos * 60000 > :inicio`. El repositorio la usa como preselección; la decisión final la toma la regla de dominio `exigirDisponibilidad`.
- `actualizarCita(id, inicio, duracion, estado, estadoEsperado)` solo modifica la fila si su estado sigue siendo el leído (`WHERE id = :id AND estado = :estadoEsperado`). Si no afecta exactamente una fila, la operación se rechaza con `ESTADO_NO_PERMITIDO`.
- `citasPorEstadoDesde(estado, desde)`, `citas()` y `cita(id)` sostienen las consultas del contrato.

## Migración del esquema

| Elemento | Valor |
|---|---|
| Versión anterior | 1 (Fase 2), identity hash `bfe25e2a57b41ec1ff2d0722013fa7f7`, [`1.json`](../../../app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/1.json), sin cambios |
| Versión nueva | 2 (Fase 4), identity hash `c2264fd8ae54da312d132f936ecc1939`, [`2.json`](../../../app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/2.json) |
| Migración | `MIGRACION_1_2`, registrada con `addMigrations`; sin `fallbackToDestructiveMigration` |

`MIGRACION_1_2` ejecuta tres sentencias: crea la tabla `citas` y sus dos índices. Las sentencias son idénticas a las que Room genera en `2.json` para `CitaEntidad`. No copia ni altera las tablas comerciales. Room ejecuta la migración dentro de una transacción y, al terminar, valida que la estructura coincida con la del esquema compilado. Si la validación falla, la transacción se revierte y la apertura falla sin borrar datos. Si faltara una ruta de migración, Room también fallaría en lugar de recrear la base, porque no se habilitó la migración destructiva.

La migración se comprueba de dos formas independientes:

1. **Prueba instrumentada G25** (`MigracionRoomTest`): crea una base de la versión 1 con las sentencias exportadas en `1.json`, la puebla con datos comerciales representativos, la abre con `BaseDatosClinica.crear` (Room ejecuta la migración y la valida), contrasta columnas, índices, claves foráneas e identity hash con `2.json`, compara fila a fila las tablas comerciales y registra y recupera una cita.
2. **Actualización real** ([`actualizacion_fase4.py`](../herramientas/actualizacion_fase4.py)): instala el APK de Fase 3 (commit `417324b`), registra datos con su interfaz, actualiza con `adb install -r` y comprueba los datos, la agenda y las funciones comerciales en la versión nueva.

`MigrationTestHelper` (`room-testing`) se evaluó y se descartó: `room-migration` 2.8.5 requiere `kotlinx-serialization` 1.8 o superior, mientras que la aplicación resuelve la 1.7.3 a través de `androidx.savedstate` 1.4.0. AGP alinea el APK de pruebas con las versiones de la aplicación, y la combinación falló en ejecución con `AbstractMethodError` (incidencia I1 de la [validación](validacion-fase-4.md#incidencias)). Resolverlo exigía actualizar una dependencia de producción, sin necesidad funcional; se retiró la dependencia de prueba.

## Contratos de repositorio

```kotlin
interface ConsultaAgenda : ConsultaClientes {
    fun citas(): List<Cita>
    fun cita(id: Long): Cita?
    fun programadasDesde(desde: Instant): List<Cita>
    fun disponible(inicio: Instant, duracion: DuracionCita, excluir: Long? = null): Boolean
}

interface RepositorioAgenda : ConsultaAgenda {
    fun registrarCita(solicitud: SolicitudCita): Cita
    fun reprogramarCita(id: Long, inicio: Instant, duracion: DuracionCita): Cita
    fun atenderCita(id: Long): Cita
    fun cancelarCita(id: Long): Cita
}
```

`ConsultaClientes` (clientes registrados y cliente seleccionado) se extrajo de `RepositorioRegistro`, que ahora la extiende; la agenda depende de ella para el selector de clientes sin acceder a las operaciones de compra. Los contratos están en `:datos` y tienen dos implementaciones: `ClinicaVeterinaria` (en memoria) y `RepositorioClinicaPersistente` (Room).

## Concurrencia y disponibilidad

La comprobación de disponibilidad y la escritura forman una sola operación atómica:

- **Room:** cada mutación se ejecuta en `escribir { }`, que usa `RoomDatabase.runInTransaction`. En la transacción se valida la solicitud, se resuelve el cliente, se consultan las citas solapadas y se inserta o actualiza la fila. SQLite admite un solo escritor a la vez, de modo que dos registros incompatibles concurrentes se serializan: el segundo observa la cita del primero y se rechaza con `SOLAPAMIENTO`.
- **Cambios de estado concurrentes:** `actualizarCita` exige que el estado almacenado siga siendo el leído en la misma transacción. Dos cancelaciones simultáneas de una cita producen una confirmación y un rechazo `ESTADO_NO_PERMITIDO`.
- **Memoria:** `ClinicaVeterinaria` marca cada operación con `@Synchronized` sobre la misma instancia.
- **Revisión observable:** `revision` solo se incrementa después de que la transacción se confirma y únicamente si hubo un cambio efectivo; un rechazo o una operación sin cambios no la publica.
- **ViewModel:** las mutaciones de `AgendaViewModel` se serializan con un `Mutex` y se ejecutan en `Dispatchers.IO`. Mientras una operación está en curso, el botón de guardar se deshabilita. La disponibilidad que se muestra al editar el formulario es solo informativa; la decisión la toma la transacción.

Las pruebas G19 y G20 ejercitan estos casos con hilos sincronizados por `CyclicBarrier`, tanto en memoria como sobre Room real.

## AgendaActivity

### Integración y navegación

- La sección Agenda de `MainActivity` muestra una descripción y el botón «Abrir agenda» en lugar del marcador «En desarrollo». El botón abre `AgendaActivity` con un Intent explícito sin acción, URI ni extras, mediante `registerForActivityResult(StartActivityForResult)`.
- `AgendaActivity` no se exporta. Usa la fábrica de ViewModels compartida y el tema `TemaClinica`. Declara `windowSoftInputMode="adjustResize"` para que el teclado no oculte el formulario.
- Si no hay clientes registrados, la agenda lo informa y ofrece «Ir a Clientes»: la Activity finaliza con `RESULTADO_IR_A_CLIENTES` y `MainActivity` muestra la sección Clientes. El registro de clientes no se duplica en la agenda.
- El botón superior «Volver» y el retroceso del sistema cierran primero el formulario abierto y después la Activity. Al regresar, `MainActivity` conserva su instancia, la sección, la selección de cliente y el carrito.

### Estado y ciclo de vida

| Estado | Ubicación | Persistencia |
|---|---|---|
| Citas y clientes | Room, leídos en `Dispatchers.IO` | Sobreviven a la finalización del proceso. |
| Filtro | `SavedStateHandle` (`agenda.filtro`) | Recreación y finalización del proceso. |
| Borrador del formulario (modo, cliente, mascota, motivo, fecha, hora, duración, observaciones, intento de guardar) | `SavedStateHandle` (`agenda.formulario.*`) | Recreación y finalización del proceso. |
| Confirmación pendiente, aviso, disponibilidad | `StateFlow` del ViewModel | Solo mientras existe el ViewModel. |

El cliente se guarda en el borrador mediante una clave de identidad derivada del nombre y del correo normalizados, no con el identificador interno de Room. La selección comercial (`sesion.cliente_seleccionado_id`) solo se usa como valor inicial al abrir un formulario nuevo: elegir otro cliente en la agenda no la modifica.

### Interfaz

- **Listado:** `LazyColumn` con ancho máximo de 680 dp, centrado. Contiene una cabecera con «Nueva cita», los filtros Todas, Programadas, Atendidas y Canceladas (chips seleccionables) y tres grupos: «Próximas citas», en orden cronológico; «Hora de inicio cumplida, pendientes de registrar»; e «Historial», con atendidas y canceladas de la más reciente a la más antigua. Los grupos vacíos se omiten. Hay estados de carga, vacío, vacío por filtro y error con «Reintentar».
- **Tarjeta:** mascota (encabezado), «Estado: …» en texto (el color no es el único indicador), motivo, cliente, fecha, horario con duración y observaciones. Solo muestra las acciones válidas: «Marcar atendida» desde la hora de inicio, y «Reprogramar» y «Cancelar cita» mientras esté programada. Si la cita aún no comienza, una nota indica desde cuándo podrá marcarse como atendida.
- **Formulario:** selector desplegable de clientes registrados, campos de mascota, motivo y observaciones, selectores de fecha (`DatePickerDialog`, que solo admite hoy y días posteriores) y de hora (`TimePicker` de 24 horas, con alternativa de ingreso por teclado), duración con chips de selección única y un indicador de disponibilidad. Los errores se asocian a cada campo, se muestran al editar o al intentar guardar y se anuncian a los lectores de pantalla. La reprogramación muestra los datos fijos de la cita y solo permite cambiar fecha, hora y duración.
- **Avisos:** los resultados («Cita de … registrada.») se fijan sobre el listado. Los rechazos se muestran en el formulario, junto a los botones, y el formulario conserva su contenido. Ante un conflicto, el mensaje nombra la mascota de la cita con la que se superpone, sin datos del cliente.
- **Confirmaciones:** «Cancelar cita» y «Marcar atendida» abren un diálogo que describe la cita y advierte que la acción no se puede deshacer.
- **Accesibilidad y adaptación:** textos en recursos de cadena, objetivos táctiles de al menos 48 dp, encabezados semánticos, regiones vivas para avisos y disponibilidad, desplazamiento vertical en el formulario y comprobación en ventanas estrechas y amplias, orientación horizontal, tema oscuro y fuente ampliada al 150 % y 200 %.

## Corrección de la apertura externa del historial (L1)

### Diagnóstico

En Fase 3, el filtro `VIEW` de `veterinariaapp://pedidos` estaba en `MainActivity` (`singleTop`). Cuando el enlace llega con `FLAG_ACTIVITY_NEW_TASK` (así lo emiten ADB y otras aplicaciones), el sistema busca una tarea existente para la Activity. Si el Intent raíz de esa tarea es equivalente al recibido (`Intent.filterEquals`) y el lanzamiento no pide limpiar la pila, solo trae la tarea al frente y no entrega el Intent. `singleTop` no interviene, porque `MainActivity` no está en la cima cuando el detalle o la agenda están visibles. Si el Intent raíz no coincide, el sistema crea otra `MainActivity` encima de la pila (L3 de Fase 3).

### Alternativas evaluadas

| Alternativa | Resultado |
|---|---|
| Restaurar `setIntent` en `onNewIntent` | No influye: el problema es que el Intent no llega a `onNewIntent`. |
| `launchMode="singleTask"` en `MainActivity` | Mostraría el historial, pero al pulsar el ícono del lanzador también finalizaría las Activities sobre `MainActivity`, de modo que la navegación ordinaria cambiaría. Descartada. |
| Flags en el Intent del emisor | Fuera del control de la aplicación. |
| Receptor intermedio que reenvía con flags explícitos | Adoptada. |

### Solución adoptada

El filtro se trasladó a `EnlaceExternoActivity`: exportada, sin interfaz (`Theme.NoDisplay`), en una tarea propia (`taskAffinity=""`), fuera de Recientes (`excludeFromRecents`), sin historial (`noHistory`) y finalizada en `onCreate`. Reenvía un Intent explícito a `MainActivity` con:

- `NEW_TASK`: lo entrega en la tarea de la aplicación, no en la del emisor;
- `CLEAR_TOP` + `SINGLE_TOP`: si existe una `MainActivity`, el sistema finaliza las Activities propias que tenga encima (detalle o agenda) y entrega el Intent a esa misma instancia en `onNewIntent`, sin recrearla; si no existe, la crea.

Solo se copian la acción y la URI: los extras, el `ClipData`, los flags del emisor y los permisos sobre URI se descartan (A34). La validación sigue en `MainActivity` (`interpretarSolicitudExterna`), sin cambios, y el receptor no accede a datos. El lanzador sigue declarado en `MainActivity`, por lo que la navegación ordinaria no cambia. La solución también elimina L3: la `MainActivity` adicional ya no se crea en la tarea del emisor.

### Evaluación de `setIntent`

En Fase 3 se eliminó `setIntent` de `onNewIntent` (incidencia I1 de esa fase). `MainActivity` solo lee `getIntent()` en `onCreate` cuando no hay estado guardado, es decir, cuando el Intent vigente es el que la creó. Al recrearse por un cambio de configuración, o tras finalizar el proceso, la sección visible se restaura desde el estado guardado de la interfaz y el Intent no se vuelve a interpretar. Conservar el Intent original evita repetir un enlace ya atendido; restaurar `setIntent` no aportaría comportamiento y sí ese riesgo. No se restauró. Las comprobaciones correspondientes son A31 (recreación posterior a un enlace) y, en el procedimiento externo, F09 y F13: finalización del proceso con la agenda abierta, seguida de un reinicio desde el lanzador o de un enlace.

### Comportamiento resultante

| Situación | Resultado comprobado |
|---|---|
| Aplicación cerrada | Se crea `MainActivity` y muestra el historial. |
| `MainActivity` visible | La misma instancia muestra el historial. |
| `DetallePedidoActivity` o `AgendaActivity` visible | Se finalizan; la misma `MainActivity` muestra el historial. |
| Aplicación en segundo plano | La tarea pasa al frente con el historial. |
| Enlaces consecutivos | Una sola `MainActivity`; el receptor no queda en la pila. |
| Proceso finalizado con la agenda abierta | Nuevo proceso, `MainActivity` con el historial, sin la agenda. |
| URI no admitida | La Activity visible se cierra igualmente y `MainActivity` muestra el aviso «Enlace no admitido», sin cambios de datos. |
| Atrás después del enlace | La agenda o el detalle cerrados no reaparecen; la tarea pasa a segundo plano. |

## Política de componentes exportados

| Componente | Exportado | Justificación |
|---|---|---|
| `MainActivity` | Sí | Lanzador. Ya no declara el filtro del enlace. |
| `EnlaceExternoActivity` | Sí | Receptor del enlace; sin interfaz ni acceso a datos; solo reenvía acción y URI. |
| `DetallePedidoActivity` | No | Sin cambios respecto de Fase 3. |
| `AgendaActivity` | No | Una solicitud externa directa se rechaza con `Permission Denial` (F12). |

No se agregaron permisos, `<queries>`, Services, Receivers ni Providers propios. Las políticas de copia de seguridad de Fase 2 no cambian: la base completa, incluida la tabla `citas`, sigue excluida de las copias en la nube y de la transferencia entre dispositivos.

## Preparación para futuras notificaciones

No se implementó ningún mecanismo de notificación, recordatorio, alarma ni tarea en segundo plano. Los puntos de integración previstos son:

| Necesidad futura | Punto de integración existente |
|---|---|
| Obtener las citas a recordar | `ConsultaAgenda.programadasDesde(desde)`, respaldada por el índice (`estado`, `inicio`); `programadasFuturas` en `:datos` para la versión pura. |
| Revalidar una cita antes de notificar | `ConsultaAgenda.cita(id)` con su estado vigente; una cita cancelada, atendida o reprogramada debe descartarse o reprogramarse. |
| Detectar cambios | `revision` del repositorio compartido, que avanza solo tras confirmar una mutación. |
| Hora local | `ZONA_CLINICA` y la representación en instantes, independientes de la zona del dispositivo. |
| Privacidad | Una notificación debería evitar datos del cliente; `Cita.toString` ya los excluye. |

Una implementación posterior requerirá decisiones no tomadas en esta fase: permiso `POST_NOTIFICATIONS` (Android 13 o superior), canal de notificaciones, mecanismo de programación y comportamiento tras reiniciar el dispositivo.

## Decisiones y alternativas

| Id | Decisión | Alternativas consideradas | Motivo |
|---|---|---|---|
| D01 | Inicio como instante absoluto y duración en minutos | Fecha y hora local como texto; inicio y fin | Comparaciones independientes de la zona y del horario de verano; la duración admitida se valida al leer. |
| D02 | Rechazar horas locales inexistentes y ambiguas | Ajuste automático de `ZonedDateTime` | El ajuste silencioso registraría una hora distinta de la elegida. |
| D03 | Validar y escribir en la misma transacción | Comprobación previa en el ViewModel | Una comprobación previa no excluye a otro escritor concurrente. |
| D04 | Actualización condicionada al estado leído | Lectura y escritura sin condición | Detecta cambios concurrentes de estado incluso entre transacciones distintas. |
| D05 | Clave foránea `RESTRICT` y sin borrado físico de citas | `CASCADE`; borrado de citas canceladas | Conserva el historial y evita eliminar citas al eliminar clientes. |
| D06 | Migración manual con sentencias idénticas a `2.json` | `AutoMigration`; migración destructiva | Control explícito y verificable; la migración destructiva eliminaría datos comerciales. |
| D07 | Receptor intermedio para el enlace | `singleTask`; restaurar `setIntent` | Ver la corrección de L1 de Fase 3. |
| D08 | Selección de cliente propia de la agenda | Reutilizar la selección comercial | La agenda no debe alterar el estado de compra. |
| D09 | Pulso de 30 s para el instante de referencia | Sin actualización; temporizador por cita | Mantiene vigente la clasificación sin trabajo en segundo plano fuera del ViewModel. |
| D10 | `tools:locale="es"` en `values/strings.xml` | Reformular el texto; suprimir la comprobación | Declara el idioma real de los recursos; Lint dejó de aplicar el diccionario inglés (`Typos` en «momento»). |

## Seguridad y privacidad

- `AgendaActivity` no se exporta y no acepta datos externos. El receptor del enlace no accede a repositorios y descarta todo lo que no sea acción y URI.
- La aplicación no registra en Logcat nombres de clientes, correos, mascotas, motivos ni observaciones: no usa `android.util.Log` y `Cita.toString` excluye esos datos. El procedimiento externo lo comprueba sobre el Logcat del UID de la aplicación.
- Los datos de citas permanecen en la base privada de la aplicación, excluida de copias de seguridad. No se exponen mediante URI ni Content Providers.
- Las pruebas y evidencias usan exclusivamente datos ficticios.

## Limitaciones conocidas

| Id | Limitación |
|---|---|
| L1 | Una sola capacidad de atención y sin horario de funcionamiento: pueden registrarse citas a cualquier hora futura. |
| L2 | Las citas programadas cuya hora pasó no se cierran solas; requieren marcarlas como atendidas o cancelarlas. |
| L3 | El selector de hora en modo reloj admite cualquier minuto; los procedimientos ADB eligen múltiplos de cinco porque son los únicos con etiqueta accesible. |
| L4 | El pulso del instante de referencia se ejecuta mientras existe el ViewModel, también con la Activity en segundo plano; su costo es una actualización de estado cada 30 s. |
| L5 | La migración y la actualización se comprobaron solo desde la versión 1 del esquema; no existen versiones intermedias. |
| L6 | El esquema `veterinariaapp` sigue sin ser exclusivo (L2 de Fase 3). |
| L7 | Comprobaciones realizadas solo en emuladores. |
| L8 | Si la tarea de la aplicación se creó con un Intent distinto del lanzador (por ejemplo, el enlace con la aplicación cerrada) y el sistema finaliza el proceso con otra Activity propia encima de `MainActivity`, pulsar después el ícono agrega una segunda `MainActivity` sobre la tarea restaurada en lugar de restaurar la Activity superior. Es el comportamiento del sistema para el modo de lanzamiento vigente: el Intent del ícono no coincide con el Intent raíz de la tarea. Con una tarea creada desde el ícono, la restauración es correcta. Se observó en ejecuciones exploratorias ([validación](validacion-fase-4.md#ejecuciones-exploratorias)); evitarlo requiere cambiar el modo de lanzamiento de `MainActivity` o su tratamiento del Intent del lanzador, fuera del alcance de esta fase. |

## Fuentes

- Android Developers, [Tasks and the back stack](https://developer.android.com/guide/components/activities/tasks-and-back-stack).
- Android Developers, referencia de [`Intent`](https://developer.android.com/reference/android/content/Intent) (`FLAG_ACTIVITY_CLEAR_TOP`, `FLAG_ACTIVITY_SINGLE_TOP`, `FLAG_ACTIVITY_NEW_TASK`).
- Android Developers, [Migrate your Room database](https://developer.android.com/training/data-storage/room/migrating-db-versions).
- Android Developers, [Lists and grids](https://developer.android.com/develop/ui/compose/lists) (Compose).
- Android Developers, [Tools attributes reference](https://developer.android.com/studio/write/tool-attributes) (`tools:locale`).
- Oracle, [`java.time.zone.ZoneRules`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/zone/ZoneRules.html) (`getValidOffsets`, `nextTransition`).

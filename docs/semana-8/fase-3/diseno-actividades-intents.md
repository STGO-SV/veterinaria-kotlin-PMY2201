# Diseño de Activities, Intents e integración externa

Este documento describe la implementación de Fase 3 en el commit `417324bd7102f195d18dca1bf1fcc7ecc51a893c`. Los resultados de las comprobaciones están en [Validación de Fase 3](validacion-fase-3.md).

## Contexto y estado anterior

Hasta Fase 2 la aplicación tenía una sola Activity (`MainActivity`) con un único Intent Filter `MAIN`/`LAUNCHER`. El historial de pedidos mostraba cada pedido como una tarjeta expandible dentro de la sección Pedidos, compuesta en un `Column` desplazable ([H6](../hallazgos.md#h6)). No existía forma de consultar un pedido por su identificador, de abrir la aplicación desde otra aplicación ni de enviar información a otras aplicaciones.

Fase 3 incorpora:

- `DetallePedidoActivity`, una Activity independiente y no exportada con el detalle completo de un pedido confirmado.
- Un Intent explícito desde el historial hacia el detalle, que solo transporta el identificador del pedido.
- Un Intent implícito `ACTION_SEND` para compartir un resumen textual del pedido mediante el selector del sistema.
- Un Intent Filter en `MainActivity` para el enlace `veterinariaapp://pedidos`, que abre el historial, con validación estricta de toda entrada externa.

No se agregaron Services, Broadcast Receivers, Content Providers, notificaciones, WorkManager, Navigation Compose ni bibliotecas de inyección de dependencias. El esquema de Room no cambió (versión 1).

## Arquitectura

```mermaid
flowchart LR
    subgraph Externo["Otras aplicaciones / ADB"]
        ENL["VIEW veterinariaapp://pedidos"]
        SEL["Selector del sistema<br/>(ACTION_CHOOSER)"]
    end
    subgraph App["Proceso de VeterinariaApp"]
        MA["MainActivity<br/>exported=true, singleTop"]
        IE["interpretarSolicitudExterna"]
        RC["RutaClinica / PantallaClinica<br/>(sección Pedidos)"]
        DA["DetallePedidoActivity<br/>exported=false"]
        VM["DetallePedidoViewModel<br/>(SavedStateHandle)"]
        RS["resumenCompartidoPedido"]
        G["DependenciasClinica<br/>(VeterinariaApplication)"]
        R["RepositorioClinicaPersistente<br/>RepositorioPedidos.pedido(id)"]
        DB[("Room<br/>veterinaria.db")]
    end
    ENL --> MA --> IE --> RC
    RC -- "Intent explícito<br/>EXTRA_ID_PEDIDO" --> DA
    DA --> VM --> R --> DB
    G -. fábrica .-> VM
    G -. grafo compartido .-> RC
    DA -- "ACTION_SEND text/plain" --> RS
    DA -- "createChooser" --> SEL
```

Ambas Activities obtienen sus dependencias del mismo grafo (`DependenciasClinica`) creado por `VeterinariaApplication`. `DetallePedidoActivity` no crea instancias nuevas de `ClinicaVeterinaria`, de la base de datos ni del repositorio.

## Componentes y responsabilidades

| Componente | Archivo | Responsabilidad |
|---|---|---|
| `RepositorioPedidos` | `datos/.../repositorio/RepositoriosClinica.kt` | Contrato de solo lectura `pedido(idPedido): Pedido?`. `RepositorioRegistro` lo extiende; el ViewModel de detalle depende solo de esta interfaz, por lo que no puede invocar operaciones de escritura. |
| `numeroDePedido` | `datos/.../ReglasPedido.kt` | Inverso canónico de `identificadorPedido`: acepta solo `PED-` seguido de 3 a 10 dígitos que vuelvan a producir exactamente el mismo texto (`PED-001`, no `PED-1` ni `PED-0001`) y un número positivo. |
| `ClinicaVeterinaria.pedido` | `datos/.../ClinicaVeterinaria.kt` | Consulta en el modelo en memoria, sincronizada como el resto de operaciones. |
| `RepositorioClinicaPersistente.pedido` | `app/.../persistencia/` | Valida el identificador, consulta `pedidos` por número y sus líneas ordenadas por posición (dos consultas nuevas en `ClinicaDao`, sin cambio de esquema) y restaura el pedido con su tasa de IVA registrada. |
| `Pedido.tasaImpuesto` | `datos/.../Pedido.kt` | Tasa aplicada al confirmar. La columna `tasa_iva` ya existía desde Fase 2; ahora se expone en el dominio para mostrar y compartir el porcentaje histórico. |
| `DetallePedidoViewModel` | `app/.../DetallePedidoViewModel.kt` | Lee el identificador desde `SavedStateHandle`, lo valida, consulta el repositorio fuera del hilo principal y publica `EstadoDetallePedido`. |
| `DetallePedidoActivity` | `app/.../DetallePedidoActivity.kt` | Activity independiente. Crea el ViewModel con la fábrica compartida, compone la pantalla, finaliza al volver y emite el Intent de compartir. |
| `PantallaDetallePedido` | `app/.../PantallaDetallePedido.kt` | Interfaz Compose del detalle y de los estados de carga y error. |
| `resumenCompartidoPedido` | `app/.../ResumenCompartido.kt` | Construcción pura (sin dependencias de Android) del texto compartido. |
| `intencionCompartirPedido` | `app/.../DetallePedidoActivity.kt` | Construcción del Intent `ACTION_SEND`. |
| `interpretarSolicitudExterna` | `app/.../EnlaceExterno.kt` | Clasificación pura de la acción y la URI recibidas: `Ninguna`, `Aceptada(HISTORIAL_PEDIDOS)` o `Rechazada`. |
| `MainActivity` | `app/.../MainActivity.kt` | Recibe el Intent inicial y los nuevos (`onNewIntent`), los interpreta una sola vez y abre el detalle con el Intent explícito. |
| `PantallaClinica` | `app/.../PantallaClinica.kt` | Aplica la solicitud externa aceptada (navega a Pedidos) o muestra el aviso «Enlace no admitido»; luego la marca como atendida. |
| `SeccionPedidos` | `app/.../SeccionPedidos.kt` | Agrega en cada tarjeta del historial el botón «Abrir pedido PED-NNN». La tarjeta expandible existente se conserva. |

## Activity de detalle

### Estados

```mermaid
stateDiagram-v2
    [*] --> IdentificadorAusente: extra ausente o null
    [*] --> IdentificadorInvalido: tipo distinto de String o formato no canónico
    [*] --> Cargando: identificador válido
    Cargando --> Cargado: pedido encontrado
    Cargando --> Inexistente: pedido no encontrado
    Cargando --> Error: excepción al leer
    Error --> Cargando: Reintentar
```

Los estados de identificador ausente o inválido no consultan el repositorio. Ningún estado escribe datos: la lectura usa la transacción de solo lectura del repositorio y el ViewModel no tiene acceso a operaciones de escritura. Cada estado de problema muestra un mensaje en español, con `liveRegion` para lectores de pantalla, y un botón «Volver al historial»; el de error agrega «Reintentar». Ninguna entrada externa provoca un cierre inesperado (A08 a A10).

### Ciclo de vida y gestión del estado

- El identificador se lee del `SavedStateHandle` creado con `createSavedStateHandle()`. En una `ComponentActivity`, los argumentos por defecto de ese `SavedStateHandle` son los extras del Intent, de modo que el identificador se conserva también tras la muerte del proceso sin persistencia adicional.
- Ante una recreación por cambio de configuración (rotación, tema, escala de fuente), el ViewModel sobrevive y conserva el estado cargado; no se repite la consulta (A06, A07, E09).
- Tras la muerte del proceso, el sistema puede recrear la Activity con el mismo Intent; el ViewModel nuevo vuelve a consultar Room, que es la fuente de verdad. No se guarda el pedido en el estado de instancia.
- El botón superior y el retroceso del sistema llaman a `finish()`; `MainActivity` continúa en la pila con su sección, la selección de cliente y el carrito intactos (A04, A05, E10).
- La consulta se ejecuta en `Dispatchers.IO`; con `-PdemostrarProgreso` se agrega la latencia de demostración existente, lo que permite observar el estado de carga.

### Interfaz

- Una única `LazyColumn` contiene el encabezado, las líneas (`itemsIndexed` con clave por posición) y los importes; no hay desplazamientos verticales anidados.
- El contenido se limita a 640 dp de ancho y se centra en ventanas amplias. Los insets horizontales de `safeDrawing` se aplican al `Scaffold`; el relleno inferior de la lista incluye el de la barra de navegación.
- Se muestran número de pedido, fecha de confirmación, nombre del cliente, cada línea con categoría, cantidad, precio unitario histórico, subtotal neto y descuento por cantidad, y los importes del pedido (subtotal neto, descuento aplicado o promocional, IVA con el porcentaje registrado y total).
- El título usa `heading()`, el botón de volver tiene descripción «Volver», el de compartir describe la acción con el número de pedido y los objetivos táctiles miden al menos 48 dp.
- Los colores provienen de `TemaClinica`, extraído de `PantallaClinica` sin cambios, por lo que el detalle sigue los temas claro y oscuro existentes.

## Contrato del Intent explícito

| Elemento | Valor |
|---|---|
| Componente | `cl.duoc.veterinariaapp.DetallePedidoActivity` (explícito) |
| Extra | `DetallePedidoActivity.EXTRA_ID_PEDIDO` = `cl.duoc.veterinariaapp.extra.ID_PEDIDO`, de tipo `String` |
| Valor | Identificador visible estable del pedido, `PED-NNN` |
| Construcción | Exclusivamente mediante `DetallePedidoActivity.intencion(contexto, idPedido)` |
| Flags | Ninguno; modo de lanzamiento estándar |

El identificador es el mismo que el historial muestra y que se deriva del número persistido en la columna `numero` de `pedidos`, que es única. No se transfieren objetos serializados, importes, datos del cliente ni identificadores internos de Room: el detalle siempre se obtiene del repositorio, de modo que los datos mostrados no pueden ser alterados por quien construye el Intent. A01 comprueba que el Intent emitido no contiene otros extras.

## Intent implícito de compartir

| Elemento | Valor |
|---|---|
| Acción | `Intent.ACTION_SEND` |
| Tipo MIME | `text/plain` |
| `EXTRA_TEXT` | Resultado de `resumenCompartidoPedido(pedido)` |
| `EXTRA_SUBJECT` | «Pedido PED-NNN de VeterinariaApp» |
| Envoltura | `Intent.createChooser(envio, "Compartir pedido mediante")` |
| Destino | Ninguno predefinido: sin componente, paquete, datos ni permisos de URI |

Formato del texto (ejemplo con los datos ficticios del procedimiento externo):

```text
VeterinariaApp - Pedido PED-001
Fecha de confirmación: 10/12/2026

Productos:
1. Alimento gato senior
   Cantidad: 4 x $8.000 CLP
   Subtotal neto: $32.000 CLP
   Descuento por cantidad: $3.200 CLP
2. Pelota con cascabel para perros
   Cantidad: 1 x $2.000 CLP
   Subtotal neto: $2.000 CLP

Subtotal neto: $34.000 CLP
Descuento aplicado: $3.200 CLP
IVA (19%): $5.852 CLP
Total: $36.652 CLP

Compra académica simulada, sin cobro real.
```

Decisiones:

- **Privacidad.** El resumen no incluye nombre, correo, teléfono ni dirección del cliente; la pantalla lo indica junto al botón. `ResumenCompartidoTest` y A11–A13 comprueban la ausencia de esos datos.
- **Importes históricos.** Se usan los importes y la tasa registrados en el pedido, no los precios actuales del catálogo.
- **Formato monetario.** Se reutiliza `pesos()` del módulo `:utilidades` (pesos chilenos enteros, separador de miles con punto). El texto usa «x» en lugar de «×» para máxima compatibilidad con aplicaciones de texto plano.
- **Acción del usuario.** El Intent solo se emite al pulsar «Compartir pedido». No se elige aplicación ni se envía nada automáticamente.
- **Visibilidad de paquetes.** La aplicación no consulta qué aplicaciones pueden recibir el Intent (no usa `resolveActivity` ni `queryIntentActivities` en producción), por lo que no requiere declaraciones `<queries>`. Si ningún componente puede atender el selector, `startActivity` lanza `ActivityNotFoundException`, que se captura y se informa con un mensaje («No hay aplicaciones disponibles para compartir el pedido.»).
- **Sin permisos ni adjuntos.** No se declaran permisos nuevos, no se generan archivos ni PDF y no se conceden permisos de URI.

## Intent Filter y enlace externo

### Contrato

```xml
<intent-filter>
    <action android:name="android.intent.action.VIEW" />
    <category android:name="android.intent.category.DEFAULT" />
    <category android:name="android.intent.category.BROWSABLE" />
    <data android:scheme="veterinariaapp" android:host="pedidos" />
</intent-filter>
```

La única URI admitida es `veterinariaapp://pedidos` (se acepta también la barra final). Su efecto es mostrar la sección Pedidos (historial). No es un App Link verificado, no se declara `autoVerify`, no se asocian dominios web y el esquema personalizado no se presume exclusivo: otra aplicación podría declarar el mismo esquema. Por eso el enlace solo abre una vista de consulta y nunca ejecuta operaciones ni abre un pedido concreto.

`BROWSABLE` se incluye para que el enlace pueda abrirse desde un navegador u otra aplicación que lo invoque como enlace; no amplía lo que el enlace puede hacer.

### Validación de la entrada externa

El Intent Filter solo restringe qué Intents implícitos resuelve Android; un Intent explícito dirigido a `MainActivity` (exportada) puede llevar cualquier acción, URI o extra. Por eso `interpretarSolicitudExterna` valida en código:

| Condición | Resultado |
|---|---|
| Sin URI y acción `MAIN` o nula (arranque ordinario, lanzador, recreación) | `Ninguna`: no se navega ni se avisa |
| Acción `VIEW` y URI autorizada | `Aceptada(HISTORIAL_PEDIDOS)` |
| Cualquier otra acción (incluida `SEND`, `EDIT`, `DELETE`) o cualquier otra URI | `Rechazada`: diálogo «Enlace no admitido», sin cambios |

Una URI es autorizada solo si, analizada con `java.net.URI`, cumple todas las condiciones: longitud de hasta 64 caracteres, no opaca, esquema exactamente `veterinariaapp`, autoridad exactamente `pedidos` (sin usuario, sin puerto), ruta vacía o `/`, sin consulta y sin fragmento. Las URI malformadas se rechazan. La comparación distingue mayúsculas para no depender de normalizaciones.

Los extras de los Intents externos se ignoran por completo: `MainActivity` no lee ningún extra, y en particular un `EXTRA_ID_PEDIDO` recibido desde fuera no abre el detalle (E04). Ninguna entrada externa escribe en la base de datos, modifica el carrito, la selección o el catálogo, ni confirma pedidos (A16, A17, E06, E12).

### Entrega a MainActivity

`MainActivity` declara `launchMode="singleTop"`:

- **Aplicación cerrada:** el sistema crea la tarea con `MainActivity`; `onCreate` interpreta el Intent porque `savedInstanceState` es nulo (E02).
- **Aplicación abierta con `MainActivity` en la cima:** el Intent se entrega a `onNewIntent` de la instancia existente, que navega al historial sin crear otra instancia ni reiniciar el proceso (E03 comprueba un único `MainActivity` en la pila). En el ensayo previo sin `singleTop`, un enlace idéntico al que había iniciado la tarea solo traía la tarea al frente y no se procesaba; esa observación motivó el cambio (incidencia I2 de la [validación](validacion-fase-3.md#incidencias)).
- **Recreación:** con `savedInstanceState` no nulo el Intent original no se vuelve a interpretar, de modo que una rotación posterior no repite la navegación ni el aviso (A15, A17). `onNewIntent` no llama a `setIntent`, para que el Intent ya procesado no reemplace al original.
- **Reapertura desde Recientes:** un Intent con `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` se ignora, porque repetiría un enlace ya atendido.
- La solicitud pendiente se mantiene en un `mutableStateOf` de la Activity y se marca como atendida desde `LaunchedEffect`, de modo que se aplica una sola vez. El estado del diálogo de rechazo usa `rememberSaveable` y sobrevive a la recreación.

`singleTop` no altera la tarea ni la pila más allá de reutilizar la instancia superior: no se usan `singleTask`, `singleInstance`, afinidades ni flags que limpien la pila.

## Política de componentes exportados

| Componente | Exportado | Justificación |
|---|---|---|
| `MainActivity` | Sí | Requerido por el lanzador y por el enlace. Toda entrada se valida en código. |
| `DetallePedidoActivity` | No | Solo se abre desde la propia aplicación. Una solicitud externa directa se rechaza con `SecurityException: Permission Denial ... not exported` (E05). |
| Componentes de bibliotecas en release | Según la biblioteca | `androidx.profileinstaller.ProfileInstallReceiver` (exportado, protegido con el permiso `android.permission.DUMP`), `InitializationProvider` y el servicio de invalidación de Room (no exportados). Sin cambios respecto de Fase 2. |
| Componentes de depuración | Solo en debug | `PreviewActivity` y `ComponentActivity` de las dependencias `debugImplementation` de herramientas y pruebas de Compose; ya presentes en Fase 2 y ausentes en release. |

No se exportó ningún componente propio adicional ni se modificó la configuración de seguridad para facilitar las pruebas. Las pruebas instrumentadas abren `DetallePedidoActivity` desde el mismo proceso (`ActivityScenario`), lo que no requiere exportarla.

## Unidad monetaria

Los importes son pesos chilenos (CLP) enteros, de tipo `Long` en el dominio y `INTEGER` en Room, netos o con IVA según el campo, sin centavos ni subdivisiones: `5900` representa `$5.900 CLP`. La regla ya constaba en el [esquema de Fase 2](../fase-2/esquema-base-datos.md); Fase 3 la agrega a la documentación KDoc de `Importes`, `ImportesLinea`, `Producto` y `pesos()` para que no dependa de documentos externos al código.

## Decisiones y alternativas

| Id | Decisión | Alternativas consideradas | Motivo |
|---|---|---|---|
| D01 | Transferir solo el identificador visible `PED-NNN` | Objeto `Parcelable` con el pedido; identificador interno de Room | El detalle se lee de la fuente de verdad; el identificador visible es estable y no expone claves internas. |
| D02 | Interfaz de solo lectura `RepositorioPedidos` | Inyectar `RepositorioRegistro` completo | Mínimo privilegio: el ViewModel de detalle no puede escribir. |
| D03 | `SavedStateHandle` con los extras del Intent | Leer `intent` en la Activity y pasarlo al ViewModel | Sobrevive a la muerte del proceso y permite probar el ViewModel sin Android. |
| D04 | `singleTop` en `MainActivity` | Modo estándar; `singleTask` | El modo estándar no procesaba un enlace repetido con la tarea abierta; `singleTask` altera tareas y pila sin necesidad. |
| D05 | Enlace solo de consulta (historial) | Abrir un pedido por identificador desde fuera | Un esquema personalizado no es exclusivo ni autenticado; abrir datos concretos desde fuera ampliaría la superficie expuesta. |
| D06 | Validación con `java.net.URI` en código puro | `android.net.Uri` | Probado con pruebas unitarias JVM; `Uri` requiere Android o simulaciones. |
| D07 | Selector del sistema sin consultas de paquetes | `resolveActivity` previo con `<queries>` | Evita declarar visibilidad de paquetes; la ausencia de destinos se maneja capturando `ActivityNotFoundException`. |
| D08 | Agregar `tasaImpuesto` al dominio | Mostrar siempre la tasa vigente | La columna ya existía; el porcentaje mostrado debe ser el histórico. Sin cambio de esquema. |
| D09 | Conservar la tarjeta expandible del historial y agregar el botón «Abrir pedido» | Reemplazar la tarjeta por la nueva Activity | Evita rediseñar la sección y preserva las pruebas heredadas sin adaptaciones. |

## Seguridad

- Superficie exportada: solo `MainActivity`, con entradas validadas y sin efectos de escritura.
- `DetallePedidoActivity` no exportada; verificada desde el usuario `shell` de ADB (E05).
- Sin permisos nuevos, sin `<queries>`, sin App Links ni dominios.
- El resumen compartido excluye datos personales y solo se emite por acción del usuario.
- Las pruebas y el procedimiento externo no seleccionan ninguna aplicación de destino en el selector; no se envió información a terceros.

## Limitaciones conocidas

| Id | Limitación |
|---|---|
| L1 | Si `DetallePedidoActivity` está en la cima de la tarea, un enlace `veterinariaapp://pedidos` trae la tarea al frente pero no llega a `MainActivity`: el detalle permanece visible y el historial queda debajo, accesible con «Volver». Observado en ambos AVD (captura 13 del procedimiento externo). Resolverlo exigiría `singleTask` o flags de limpieza de pila, descartados por D04. |
| L2 | El esquema `veterinariaapp` no es exclusivo: otra aplicación instalada podría declararlo y competir por el enlace. La aplicación no depende de esa exclusividad. |
| L3 | Desde otra tarea (por ejemplo, un navegador sin `FLAG_ACTIVITY_NEW_TASK`) el sistema puede crear una instancia adicional de `MainActivity` en la tarea del llamador. Comparte el grafo y la base con las demás instancias, por lo que no hay datos duplicados. No se comprobó con un navegador real. |
| L4 | El historial de `MainActivity` sigue compuesto con `Column`; [H6](../hallazgos.md#h6) queda resuelto solo para el detalle. |
| L5 | El texto compartido no se envió a ninguna aplicación de destino; se verificó su contenido en el Intent y en la vista previa del selector. |
| L6 | Comprobaciones realizadas solo en emuladores. |

## Fuentes

Documentación oficial de Android consultada para las decisiones de plataforma:

- [Intents and intent filters](https://developer.android.com/guide/components/intents-filters)
- [Send simple data to other apps](https://developer.android.com/training/sharing/send)
- [Package visibility filtering on Android](https://developer.android.com/training/package-visibility)
- [Tasks and the back stack](https://developer.android.com/guide/components/activities/tasks-and-back-stack)
- [Create deep links to app content](https://developer.android.com/training/app-links/deep-linking)
- [`<activity>` element, `android:exported`](https://developer.android.com/guide/topics/manifest/activity-element#exported)

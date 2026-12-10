# Arquitectura de partida

Describe la arquitectura efectiva del commit `bf11d5a85525f62c056277754859d5153990d675`, obtenida mediante inspección del código fuente. No representa una arquitectura proyectada. La descripción de iteraciones anteriores se conserva en [Arquitectura MVVM](../arquitectura-mvvm.md).

## Módulos

| Módulo | Tipo | Responsabilidad | Dependencias internas |
|---|---|---|---|
| `:app` | Aplicación Android (`com.android.application`) | Activity, Jetpack Compose, composición de dependencias y ViewModels | `:datos`, `:utilidades` |
| `:datos` | Biblioteca Kotlin/JVM (`java-library` y `org.jetbrains.kotlin.jvm`) | Entidades, inventario, carrito, pedidos, importes y contratos de repositorio | `:utilidades`; expone `kotlinx-coroutines-core` como `api` |
| `:utilidades` | Biblioteca Kotlin/JVM | Validación, normalización, clave de identidad y formato CLP | Ninguna |

`:datos` y `:utilidades` no dependen del SDK de Android.

## Capas y componentes

### Dominio y datos (`:datos`)

- Entidades: `Producto` (identidad por nombre normalizado y categoría), `Usuario` y `Cliente` (identidad por nombre y correo normalizados), `LineaPedido`, `DetalleLineaPedido`, `Pedido`, `Importes`, `ImportesLinea`, `Promocion` y la anotación `@Promocionable`.
- Estructuras internas: `Registro<T>` (conserva la primera ficha de cada identidad), `Inventario` (existencias, validación y consumo atómico) y `Carrito` (líneas por producto canónico).
- Cálculo: `Importes.kt` aplica 10 % de descuento por línea desde cuatro unidades, compara con la promoción activa y calcula el IVA de 19 % con `RoundingMode.HALF_UP`. Usa aritmética exacta (`Math.addExact`, `multiplyExact`).
- Contratos (`repositorio/RepositoriosClinica.kt`): `RepositorioSesion` expone `revision: StateFlow<Long>`; `RepositorioResumen`, `RepositorioCatalogo` y `RepositorioRegistro` lo especializan.
- Implementación única: `ClinicaVeterinaria` implementa los tres contratos. Todos sus métodos públicos son `@Synchronized` y cada mutación efectiva incrementa `revision`.

### Presentación (`:app`)

- `VeterinariaApplication` crea `DependenciasClinica`, que instancia una sola `ClinicaVeterinaria` y un `viewModelFactory`. La propiedad `dependencias` es reemplazable para pruebas (`@set:VisibleForTesting`).
- `MainActivity` es la única Activity. Obtiene `MainViewModel`, `RegistroViewModel` y `ConsultaViewModel` con `ViewModelProvider(this, fabrica)`, por lo que su alcance es la Activity.
- `MainViewModel` publica el resumen; `RegistroViewModel` administra formulario de clientes, selección, carrito, confirmación e historial; `ConsultaViewModel` publica el catálogo y registra productos.
- `ConsultaVisible` controla las lecturas solicitadas por la sección visible: fases `CARGANDO`, `COMPLETADA` y `ERROR`, cancelación al ocultar la sección y relectura si `revision` cambia durante la lectura.
- La interfaz (`PantallaClinica.kt`, `SeccionesClinica.kt`, `SeccionPedidos.kt`) recoge los `StateFlow` con `collectAsStateWithLifecycle` y no accede a la implementación del repositorio.

## Gestión de estado, concurrencia y ciclo de vida

| Aspecto | Implementación observada |
|---|---|
| Fuente de verdad | `ClinicaVeterinaria` en memoria, con alcance de proceso a través de `Application` |
| Estado de presentación | `MutableStateFlow` privado y `StateFlow` público en cada ViewModel |
| Sincronización entre ViewModels | Cada ViewModel recolecta `revision` y vuelve a leer su contrato |
| Escrituras | Se ejecutan en `viewModelScope` con `Dispatchers.Main.immediate`, protegidas por el monitor `@Synchronized` |
| Lecturas visibles | Se ejecutan en `Dispatchers.Default` mediante `ConsultaVisible` |
| Operación transaccional | `confirmarPedido` valida cliente, carrito y stock, consume inventario, registra el pedido y vacía el carrito dentro del mismo monitor |
| Doble confirmación | `RegistroViewModel` bloquea operaciones mientras `confirmando` es verdadero |
| Cambios de configuración | Los ViewModels conservan el estado; la sección activa usa `rememberSaveable` y los borradores locales `rememberSaveableStateHolder` |
| Muerte del proceso | No hay persistencia ni `SavedStateHandle`; se pierden datos de la sesión y selección |

## Diagrama

```mermaid
graph TD
  App[VeterinariaApplication] --> Dep[DependenciasClinica]
  Dep --> Sesion[ClinicaVeterinaria en memoria]
  MA[MainActivity] -->|ViewModelProvider| MVM[MainViewModel]
  MA --> RVM[RegistroViewModel]
  MA --> CVM[ConsultaViewModel]
  MVM -->|RepositorioResumen| Sesion
  RVM -->|RepositorioRegistro| Sesion
  CVM -->|RepositorioCatalogo| Sesion
  Sesion --> Inv[Inventario]
  Sesion --> Car[Carrito]
  Sesion --> Reg[Registro de clientes y productos]
  Sesion --> Ped[Pedidos]
  Sesion -.revision StateFlow.-> MVM
  Sesion -.revision StateFlow.-> RVM
  Sesion -.revision StateFlow.-> CVM
  MA --> UI[RutaClinica y PantallaClinica]
  UI -->|collectAsStateWithLifecycle| MVM
  UI -->|collectAsStateWithLifecycle| RVM
  UI -->|collectAsStateWithLifecycle| CVM
  Sesion --> Util[utilidades]
```

## Puntos de acoplamiento

- La selección de cliente y los formularios residen en `RegistroViewModel`, con alcance de Activity ([H2](hallazgos.md#h2)).
- Existe una sola implementación de los contratos, sin persistencia ([H1](hallazgos.md#h1)).
- La navegación entre secciones es interna a `PantallaClinica`, sin Navigation Compose ni Intents.

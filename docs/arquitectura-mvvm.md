# Arquitectura MVVM de VeterinariaApp

PMY2201 · Experiencia 3 · Semana 7 · Forma B

## Módulos y dependencias

| Módulo | Paquete y componentes | Responsabilidad |
|---|---|---|
| `:app` | `cl.duoc.veterinariaapp`. `VeterinariaApplication`, `DependenciasClinica`, `MainActivity`, los tres ViewModels y `ConsultaVisible`. `PantallaClinica.kt`, `SeccionesClinica.kt` y `SeccionPedidos.kt`. | Composición AndroidX, lógica de presentación y vistas Jetpack Compose. |
| `:datos` | `cl.duoc.veterinariaapp.datos` y `cl.duoc.veterinariaapp.datos.repositorio`. Entidades, `ClinicaVeterinaria`, `Inventario`, `Carrito`, `Registro`, `Importes`, contratos y proyecciones. | Validaciones del dominio, almacenamiento en memoria y transacciones de la sesión. |
| `:utilidades` | `cl.duoc.veterinariaapp.utilidades`. `Identidad.kt`, `Validacion.kt`, `Moneda.kt`. | Normalización, validaciones reutilizadas y formato en CLP. |

El diagrama expresa dependencias estáticas. Las flechas entre módulos apuntan hacia los módulos requeridos. La implementación satisface los contratos declarados dentro de `:datos`. [Configuración modular](../settings.gradle.kts) · [Contratos](../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/repositorio/RepositoriosClinica.kt)

```mermaid
flowchart TD
    subgraph App[":app"]
        Vista["Ruta y vistas Compose"] --> VM["Tres ViewModels"]
    end
    subgraph Datos[":datos"]
        Contratos["Contratos de repositorio"]
        Modelo["ClinicaVeterinaria y dominio"] -.-> Contratos
    end
    Util[":utilidades"]
    VM --> Contratos
    Vista --> Util
    Modelo --> Util
```

| ViewModel | Contrato | Propiedad del estado |
|---|---|---|
| `MainViewModel` | `RepositorioResumen` | Conteos, último cliente y fase de la lectura del resumen. |
| `RegistroViewModel` | `RepositorioRegistro` | Borrador de alta, selección de cliente, carrito, cotización, confirmación, historial y avisos. `registro()` devuelve una proyección conjunta. |
| `ConsultaViewModel` | `RepositorioCatalogo` | Catálogo, stock, fase de lectura y alta de productos. `catalogo()` entrega productos y existencias de forma conjunta. |

Los tres contratos extienden `RepositorioSesion`, que expone una revisión de solo lectura como `StateFlow<Long>`. Se retiraron `ClinicaViewModel` y el contrato agregado de transición. `ClinicaVeterinaria.instantanea()` permanece como operación interna de apoyo a las pruebas del modelo. [Modelo de sesión](../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/ClinicaVeterinaria.kt)

## Composición y ciclo de vida

`VeterinariaApplication` conserva `DependenciasClinica` durante el proceso. El contenedor crea una sola `ClinicaVeterinaria` y registra inicializadores AndroidX que entregan esa misma instancia mediante los tres contratos específicos. Cada ViewModel se obtiene de `ViewModelProvider` con la actividad como propietaria. Una recreación por cambio de configuración conserva el `ViewModelStore`. La sesión también sigue disponible si se crea otra actividad dentro del mismo proceso. Los constructores permiten sustituir los repositorios en pruebas. El contenedor interviene al crear las dependencias. Las acciones de negocio se ejecutan directamente mediante los contratos. [Composición de aplicación](../app/src/main/java/cl/duoc/veterinariaapp/VeterinariaApplication.kt) · [Actividad](../app/src/main/java/cl/duoc/veterinariaapp/MainActivity.kt)

```mermaid
flowchart TD
    App["VeterinariaApplication"] --> Cont["DependenciasClinica"]
    Cont --> Sesion["Una sesión ClinicaVeterinaria"]
    Cont --> Fabrica["Factoría AndroidX"]
    Sesion -->|"Tres contratos"| Fabrica
    Actividad["MainActivity"] --> Proveedor["ViewModelProvider"]
    Fabrica --> Proveedor
    Proveedor --> Inicio["MainViewModel"]
    Proveedor --> Registro["RegistroViewModel"]
    Proveedor --> Consulta["ConsultaViewModel"]
```

## Estado, acciones y lecturas

La ruta obtiene los tres estados con `collectAsStateWithLifecycle()` y entrega datos y callbacks a los Composables. Cada ViewModel conserva un `MutableStateFlow` privado y expone `asStateFlow()`. Los eventos de interacción se traducen en llamadas explícitas. Los avisos y errores visibles permanecen en el estado hasta su reconocimiento, sustitución o limpieza. Compose conserva el foco, el desplazamiento, los menús, la expansión de fichas y las animaciones. Las validaciones y mutaciones de negocio se resuelven en el modelo. [Ruta y disposición](../app/src/main/java/cl/duoc/veterinariaapp/PantallaClinica.kt) · [Vistas de clientes, productos y carrito](../app/src/main/java/cl/duoc/veterinariaapp/SeccionesClinica.kt)

Cada ViewModel observa el mismo flujo de revisiones durante su vida. La revisión indica que debe hacerse una nueva lectura y `StateFlow` puede agrupar escrituras consecutivas. Cada proyección se protege con el monitor de la sesión. Las tres vistas convergen de manera independiente. `ConsultaVisible` controla el `Job` asociado a la sección visible, evita repetir una lectura activa, cancela al salir y comprueba la revisión antes y después de consultar. Si la revisión cambió, repite la lectura. Ante error en la revisión vigente conserva los datos anteriores y permite reintentar. El redimensionamiento conserva los nodos existentes y la activación se identifica por sección. [Coordinación de consultas](../app/src/main/java/cl/duoc/veterinariaapp/ConsultaVisible.kt)

## Alta de cliente

Guardar cliente y seleccionar cliente son acciones distintas. El alta valida y registra la ficha. El selector se actualiza con los clientes de la sesión y exige seleccionar explícitamente la ficha para realizar un pedido. El diagrama ilustra una ejecución exitosa. Las relecturas y publicaciones de estado pueden intercalarse. [RegistroViewModel](../app/src/main/java/cl/duoc/veterinariaapp/RegistroViewModel.kt) · [MainViewModel](../app/src/main/java/cl/duoc/veterinariaapp/MainViewModel.kt)

```mermaid
sequenceDiagram
    participant V as Ruta y vista
    participant R as RegistroViewModel
    participant S as ClinicaVeterinaria
    participant M as MainViewModel
    V->>R: Guardar cliente
    R->>S: registrarCliente
    Note over S: Validar y guardar la ficha bajo el monitor
    Note over S: La revisión invalida las lecturas anteriores
    S-->>R: Alta aceptada
    R->>S: registro
    S-->>R: Clientes y datos de registro
    M->>S: resumen
    S-->>M: Conteo y último cliente
    R-->>V: Selector actualizado y aviso
    M-->>V: Resumen actualizado
```

## Confirmación de pedido

`confirmarPedido()` identifica al cliente, valida el carrito, calcula importes y crea el pedido. El inventario comprueba el stock completo antes de descontar, se guarda el pedido y se vacía el carrito bajo el mismo monitor. La revisión cambia después de concluir. Cotizar y confirmar usan las reglas de `Importes.kt`. El pedido conserva su desglose histórico y sus totales. [Reglas monetarias](../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/Importes.kt) · [Vista del historial](../app/src/main/java/cl/duoc/veterinariaapp/SeccionPedidos.kt)

```mermaid
sequenceDiagram
    participant V as Ruta y vista
    participant R as RegistroViewModel
    participant S as ClinicaVeterinaria
    participant C as ConsultaViewModel
    participant M as MainViewModel
    V->>R: Confirmar pedido
    R->>S: confirmarPedido
    Note over S: Validar, consumir stock, guardar y vaciar carrito
    Note over S: La revisión se publica tras la transacción
    S-->>R: Pedido confirmado
    par Historial y carrito
        R->>S: registro
        S-->>R: Pedido histórico y carrito vacío
        R-->>V: Historial y aviso
    and Catálogo
        C->>S: catalogo
        S-->>C: Stock posterior
        C-->>V: Catálogo actualizado
    and Resumen
        M->>S: resumen
        S-->>M: Conteo de pedidos
        M-->>V: Resumen actualizado
    end
```

La sesión carece de persistencia permanente. El cliente, el carrito, los pedidos y los cambios al catálogo permanecen disponibles hasta finalizar el proceso. La ejecución se limita a una compra simulada. [Validación de Semana 7](validacion-semana-7.md) · [Capturas de estructura y estado](evidencias/semana-7/README.md)

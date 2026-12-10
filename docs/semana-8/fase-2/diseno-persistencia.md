# Diseño de la persistencia local

Documento vigente de la Fase 2 de Semana 8. Describe la arquitectura implementada para incorporar Room y SQLite y para compartir la selección de cliente entre componentes. El esquema de tablas se detalla en [Esquema de base de datos](esquema-base-datos.md).

## Contexto y problema

La auditoría de Fase 1 registró que todos los datos comerciales residían en colecciones en memoria de `ClinicaVeterinaria` ([H1](../hallazgos.md#h1)), que la selección de cliente pertenecía a una instancia de `RegistroViewModel` asociada a `MainActivity` ([H2](../hallazgos.md#h2)), que las escrituras se ejecutaban en el hilo principal ([H3](../hallazgos.md#h3)) y que el manifiesto no declaraba una política de copias de seguridad ([H5](../hallazgos.md#h5)). La Fase 2 debía conservar productos, clientes, existencias, pedidos, carrito y selección tras finalizar el proceso, sin alterar el comportamiento funcional ni visual.

## Estado anterior

Descrito en [Arquitectura de partida](../arquitectura-partida.md): tres módulos (`:app` Android, `:datos` y `:utilidades` JVM puros), MVVM con inyección manual mediante `DependenciasClinica`, contratos `RepositorioResumen`, `RepositorioRegistro` y `RepositorioCatalogo` implementados por `ClinicaVeterinaria`, y una revisión `StateFlow<Long>` como mecanismo de observación.

## Decisiones

| ID | Decisión | Justificación | Alternativas descartadas |
|---|---|---|---|
| D1 | Room 2.8.5 con KSP 2.3.15 y el plugin Gradle de Room para exportar el esquema | Versiones estables más recientes publicadas en los repositorios de Google y Maven Central a la fecha. KSP 2.3.15 exige Kotlin Gradle Plugin 2.2.10 o superior y Gradle 8.13 o superior; el proyecto usa KGP 2.2.10 y Gradle 9.6.0. KSP admite el Kotlin integrado de AGP 9 desde 2.3.1. Room 2.8 requiere `minSdk` 23, que el proyecto ya tiene. La compatibilidad se comprobó además con una compilación efectiva. | kapt (en retirada en AGP 9); versiones alfa de Room |
| D2 | Implementaciones Room dentro de `:app`, paquete `cl.duoc.veterinariaapp.persistencia` | Room depende de Android; `:datos` y `:utilidades` deben seguir siendo JVM puros. No existe necesidad técnica de un módulo Gradle adicional. | Módulo `:persistencia` |
| D3 | Entidades separadas de los modelos de dominio | Evita anotaciones de Room en `:datos` y permite guardar claves normalizadas e instantáneas históricas que el dominio no modela. | Anotar `Producto` y `Cliente` |
| D4 | Contratos síncronos conservados; ejecución fuera del hilo principal en los ViewModels | Cambio mínimo: las firmas existentes se mantienen y se documenta que pueden bloquear. Cada ViewModel recibe un dispatcher de almacenamiento (`Dispatchers.IO` en producción) inyectable en pruebas. | Convertir todos los contratos en `suspend` o `Flow`, lo que obligaba a reescribir la implementación en memoria y todas las pruebas |
| D5 | Reglas comerciales compartidas extraídas a funciones públicas de `:datos` | Evita dos implementaciones de las mismas reglas: `ClinicaVeterinaria` y el repositorio persistente invocan `cantidadAgregada`, `exigirExistencias`, `unidadesPorProducto`, `cotizarCarrito`, `prepararPedido`, `numeroSiguientePedido` e `identificadorPedido`. | Copiar la lógica en el repositorio Room |
| D6 | `revision` incrementada por el repositorio tras confirmar cada transacción con cambios | Garantiza de forma síncrona que, cuando una escritura retorna, la revisión ya refleja el cambio confirmado y que nunca se publica una revisión anterior al commit. Es el único mecanismo de notificación: no se usan además consultas observables de Room. | `InvalidationTracker` de Room: notifica de forma asíncrona y requiere un ámbito de corrutinas propio; se considerará si en una fase posterior otro componente escribe sin pasar por el repositorio |
| D7 | Selección de cliente persistida en la tabla `sesion`, por ID, y expuesta por el contrato `RepositorioRegistro` | Una única selección efectiva, compartida por todos los ViewModels del grafo de aplicación, que sobrevive al proceso y se valida contra la tabla `clientes`. | Mantenerla en `RegistroViewModel` o en `SavedStateHandle`, que no comparte estado entre Activities |
| D8 | Inicialización en `RoomDatabase.Callback.onCreate` con inserciones `CONFLICT_IGNORE` | Se ejecuta una vez al crear el archivo, dentro de la transacción de creación; no depende de que el catálogo esté vacío. | Sembrar cuando no hay productos |
| D9 | `android:allowBackup="false"` y reglas de extracción que excluyen todos los dominios | Los datos personales de clientes no salen del dispositivo por copia en la nube ni por transferencia entre dispositivos. | Copia de seguridad cifrada, fuera del alcance |

Fuentes: [notas de versión de Room](https://developer.android.com/jetpack/androidx/releases/room), [notas de versión de KSP](https://github.com/google/ksp/releases), [migración al Kotlin integrado de AGP](https://developer.android.com/build/migrate-to-built-in-kotlin), [copia de seguridad de Android](https://developer.android.com/identity/data/autobackup).

## Arquitectura resultante

```mermaid
flowchart TB
    subgraph app[":app (Android)"]
        MA[MainActivity] -->|ViewModelProvider| VM
        subgraph VM[ViewModels]
            MVM[MainViewModel]
            RVM[RegistroViewModel]
            CVM[ConsultaViewModel]
        end
        VA[VeterinariaApplication] --> DC[DependenciasClinica]
        DC -->|fábrica| VM
        DC --> RP[RepositorioClinicaPersistente]
        RP --> DAO[ClinicaDao]
        DAO --> BD[(BaseDatosClinica<br/>veterinaria.db)]
        RP --> MAP[Mapeo dominio ↔ entidad]
    end
    subgraph datos[":datos (JVM)"]
        CON[Contratos de repositorio]
        REG[Reglas comerciales compartidas]
        MEM[ClinicaVeterinaria<br/>implementación en memoria]
        DOM[Modelos de dominio]
    end
    subgraph util[":utilidades (JVM)"]
        U[Validación, identidad, moneda]
    end
    VM -->|"contratos, en Dispatchers.IO"| CON
    RP -.implementa.-> CON
    MEM -.implementa.-> CON
    RP --> REG
    MEM --> REG
    REG --> DOM
    DOM --> U
```

`ClinicaVeterinaria` ya no forma parte del grafo productivo. Se conserva como implementación de referencia y como doble determinista en las pruebas unitarias y de navegación.

## Responsabilidades

| Capa | Componentes | Responsabilidad |
|---|---|---|
| Dominio | `:datos` (`Producto`, `Cliente`, `Pedido`, `Importes`, reglas compartidas) y `:utilidades` | Identidad, validación, cálculo de importes, disponibilidad y numeración. Sin dependencias de Android. |
| Contratos | `RepositorioResumen`, `RepositorioRegistro`, `RepositorioCatalogo` | Operaciones síncronas, posiblemente bloqueantes, y revisión observable. |
| Repositorios | `RepositorioClinicaPersistente` (producción), `ClinicaVeterinaria` (pruebas) | Aplicar las reglas del dominio sobre su almacenamiento, de forma atómica. |
| Almacenamiento | `BaseDatosClinica`, `ClinicaDao`, entidades, `InicializacionCatalogo` | Esquema, consultas, restricciones de unicidad y claves foráneas, inicialización. |
| Presentación | ViewModels y Compose | Estado de formulario, navegación, carga y errores; invocación de los contratos fuera del hilo principal. |

## Flujo de una operación

```mermaid
sequenceDiagram
    participant UI as Compose (hilo principal)
    participant VM as RegistroViewModel
    participant R as RepositorioClinicaPersistente (Dispatchers.IO)
    participant DB as SQLite
    UI->>VM: confirmarPedido()
    VM->>VM: confirmando = true
    VM->>R: withContext(IO) confirmarPedido(cliente)
    R->>DB: BEGIN
    R->>DB: validar cliente, carrito y existencias
    R->>DB: INSERT pedido y líneas, UPDATE existencias, DELETE carrito
    R->>DB: COMMIT
    R-->>R: revision + 1
    R-->>VM: Pedido
    VM->>R: registro() (lectura posterior al commit)
    VM->>UI: estado publicado bajo el mutex de publicación
```

## Gestión transaccional

Cada operación compuesta de `RepositorioClinicaPersistente` se ejecuta dentro de `RoomDatabase.runInTransaction`. La confirmación de un pedido realiza, en una única transacción:

1. Validación del cliente registrado (`IllegalArgumentException` si no existe).
2. Lectura del carrito y validación de que no esté vacío.
3. Comprobación de las existencias con `exigirExistencias` (`StockInsuficiente` con todos los faltantes).
4. Cálculo de importes con `prepararPedido`, que aplica las mismas reglas de subtotal, descuento por cantidad, promoción, IVA y redondeo que la sesión en memoria.
5. Inserción del pedido con su número correlativo, la tasa de IVA y los importes.
6. Inserción de las líneas con nombre, categoría, precio unitario, cantidad, subtotal y descuento del momento.
7. Descuento de existencias mediante `UPDATE … WHERE existencias >= :cantidad`, que verifica además el invariante en la propia sentencia.
8. Vaciado del carrito.

Cualquier excepción revierte la transacción completa; el carrito y las existencias permanecen intactos y la revisión no cambia. Las lecturas compuestas (`registro()`, `resumen()`, `catalogo()`) también usan una transacción para observar un estado coherente.

## Gestión de concurrencia

- **Fuera del hilo principal.** Room rechaza las consultas en el hilo principal y no se configuró `allowMainThreadQueries()`. Los ViewModels ejecutan escrituras y lecturas en el dispatcher de almacenamiento; en producción, `Dispatchers.IO`. Las pruebas instrumentadas lo verifican implícitamente: una llamada en el hilo principal lanzaría `IllegalStateException`.
- **Serialización de escrituras.** Android asigna las transacciones de escritura a la conexión principal de SQLite, de modo que dos confirmaciones simultáneas se ejecutan una después de otra. La segunda observa el carrito ya vaciado y se rechaza. P13 lo comprueba con ocho hilos.
- **Orden de publicación.** `RegistroViewModel` serializa con un `Mutex` cada operación y su lectura posterior, y también las lecturas provocadas por la revisión. Una publicación nunca reemplaza un estado más reciente por uno anterior.
- **Revisión.** `revision` se incrementa con `MutableStateFlow.update` después de que `runInTransaction` retorna, es decir, después del commit, y solo si hubo cambios efectivos. P16 comprueba desde otra conexión que cada revisión observada ya ve los datos confirmados.
- **Sin corrutinas globales.** Las corrutinas pertenecen a `viewModelScope`. El repositorio no lanza corrutinas ni registra observadores permanentes.

## Estado compartido

| Tipo de estado | Ubicación | Persistencia |
|---|---|---|
| Datos comerciales | Tablas `productos`, `clientes`, `pedidos`, `lineas_pedido`, `carrito` | Archivo SQLite |
| Sesión compartida (cliente seleccionado) | Tabla `sesion`, una fila, `cliente_seleccionado_id` | Archivo SQLite |
| Formulario | `EstadoRegistro.formulario`, estado `rememberSaveable` de Compose | ViewModel y estado guardado de la Activity, como antes |
| Navegación | `rememberSaveable` en `PantallaClinica` | Estado guardado de la Activity, como antes |
| Carga y errores | `FaseConsulta`, `Aviso` en cada ViewModel | No persistente |

La selección se identifica por el ID estable del cliente. `seleccionarCliente` rechaza un cliente no registrado; `clienteSeleccionado` y `registro()` devuelven `null` si la fila ya no existe, y la clave foránea con `ON DELETE SET NULL` anula la selección. Todos los ViewModels creados por el mismo grafo comparten el repositorio, por lo que un cambio realizado desde un componente se propaga a los demás mediante la revisión. El grafo de aplicación no conserva referencias a Activities. No se incorporó `SavedStateHandle`: la selección es un dato de sesión compartido y persistente, no un estado de pantalla.

## Política de inicialización

- Se crea el catálogo de demostración de `catalogoInicial()` y la fila de sesión solo en `onCreate`, cuando el archivo de base de datos se crea.
- Una base existente no se vuelve a inicializar, aunque su catálogo esté vacío por una operación legítima (P02).
- Las inserciones usan `CONFLICT_IGNORE` sobre claves únicas: si dos instancias abrieran simultáneamente un archivo nuevo, no se duplicarían productos ni la fila de sesión.
- La inicialización no sobrescribe productos, no restablece existencias, no elimina información y no crea clientes ni pedidos.
- **Limitación:** los datos que existieron solo en memoria antes de esta fase no se migran; se perdieron al terminar los procesos anteriores.

## Política de copias de seguridad y protección

- La base de datos se ubica en el almacenamiento interno privado de la aplicación (`/data/data/cl.duoc.veterinariaapp/databases/veterinaria.db`).
- `android:allowBackup="false"` desactiva la copia de seguridad en Android 11 o anterior y la copia en la nube en Android 12 o posterior.
- `res/xml/reglas_extraccion_datos.xml` (`android:dataExtractionRules`, Android 12 o posterior) excluye todos los dominios de la copia en la nube y de la transferencia entre dispositivos, que `allowBackup` no desactiva desde Android 12.
- `res/xml/reglas_copia_seguridad.xml` (`android:fullBackupContent`, Android 11 o anterior) excluye todos los dominios de forma explícita. Android Lint exige este atributo cuando `minSdk` es inferior a 31 y se declaran reglas de extracción.
- No se declaran permisos, componentes exportados nuevos ni mecanismos para compartir datos.
- El código de persistencia no escribe en Logcat.
- **Límites de protección:** la base no está cifrada. Su confidencialidad depende del aislamiento de la aplicación que impone Android. En un dispositivo con acceso root, en un emulador o mediante `run-as` con un APK depurable, el archivo puede leerse. Desinstalar la aplicación o borrar sus datos elimina la información sin posibilidad de recuperación. Estas limitaciones son aceptables para un ejercicio académico con datos ficticios.

## Ciclo de vida

`VeterinariaApplication` crea de forma diferida un único grafo productivo y una única `BaseDatosClinica` por proceso. Construir la base no abre el archivo: la apertura, la creación del esquema y la inicialización ocurren en el primer acceso, ya fuera del hilo principal. La base productiva permanece abierta mientras vive el proceso. `DependenciasClinica.close()` cierra la base solo en los grafos aislados que crean las pruebas.

## Inyección de dependencias en pruebas

- `DependenciasClinica(sesion: ClinicaVeterinaria, almacenamiento)` crea un grafo en memoria.
- `DependenciasClinica.persistentes(contexto, nombre, almacenamiento)` crea un grafo sobre una base aislada.
- `VeterinariaApplication.dependencias` admite un reemplazo marcado con `@VisibleForTesting`; el código productivo no lo modifica ([H4](../hallazgos.md#h4)).
- Los ViewModels aceptan dispatchers inyectados para ejecutar las pruebas unitarias de forma determinista.

## Limitaciones conocidas

- La marca `@Promocionable` se determina por la clase del producto y no se persiste. Los productos recuperados de Room son instancias de `Producto`, por lo que una promoción solo podría aplicarse a productos de subclases anotadas, que hoy existen únicamente en las pruebas del dominio. La configuración productiva no define promociones (`promocion = null`); el importe `descuento_promocional` de cada pedido se conserva igualmente.
- La revisión se publica desde el repositorio. Si en una fase posterior otro componente (por ejemplo, un Content Provider) escribe en la base sin pasar por `RepositorioClinicaPersistente`, deberá usar el repositorio o incorporar la observación del `InvalidationTracker` de Room.
- El esquema está en la versión 1. Un cambio futuro requerirá una migración explícita; no se configuró migración destructiva.
- Las pruebas instrumentadas heredadas siguen usando la API deprecada `createAndroidComposeRule` ([H7](../hallazgos.md#h7)); la prueba nueva `PersistenciaInterfazTest` usa la API v2 de `createEmptyComposeRule`.

## Consecuencias para la mantenibilidad

Las reglas comerciales siguen en un solo lugar. La implementación en memoria y la persistente deben producir los mismos resultados ante la misma secuencia de operaciones; `ContratoRepositoriosTest` lo verifica. El esquema exportado en `app/schemas/` permite revisar los cambios de esquema y validar migraciones futuras.

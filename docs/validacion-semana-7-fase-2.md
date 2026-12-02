# PMY2201 — Experiencia 3, Semana 7, Forma B

## Fase 2 · Modelo y contratos de repositorio

**VeterinariaApp · 2 de diciembre de 2026**

La implementación partió del árbol limpio de `semana-7` en `3cc3e76`. La auditoría de Fase 1 registró 62 unitarias aprobadas, 18 casos instrumentados pendientes y Lint CLI con 0 errores y 1 advertencia. Las referencias locales históricas se verificaron contra la auditoría. Las ramas `main` y `semana-6` apuntaban a `3cc3e76`. La rama `semana-5` apuntaba a `1c28b1f`. El remoto configurado es el autorizado. [Repositorio VeterinariaApp](https://github.com/STGO-SV/veterinaria-kotlin-PMY2201.git)

## Contratos y estructura del Model

| Contrato en `datos.repositorio` | Responsabilidad |
|---|---|
| `RepositorioSesion` | Expone la revisión de solo lectura de la sesión como `StateFlow<Long>`. |
| `RepositorioResumen` | Lee los conteos de clientes y pedidos y el último cliente. |
| `RepositorioCatalogo` | Lee catálogo y existencias en una operación y registra productos. |
| `RepositorioRegistro` | Registra y busca clientes, gestiona el carrito, cotiza, confirma y devuelve pedidos. |
| `RepositorioClinica` | Reúne los tres contratos funcionales y expone una instantánea coherente para el ViewModel de transición. |

`ClinicaVeterinaria` implementa los contratos. En el paquete `datos` se conservan las entidades, `Registro<T>`, `Inventario`, `Carrito` y las funciones monetarias. `datos.repositorio` concentra las interfaces y las proyecciones `CatalogoClinica`, `EstadoCarrito` e `InstantaneaClinica`. `:utilidades` sigue aportando normalización y validaciones compartidas. `:app` depende del contrato de transición y Compose recibe la misma forma de estado de presentación. El único cambio en el grafo de dependencias es la declaración pública en `:datos` de Coroutines Core **1.10.2**, que ya integraba el grafo de `:app`. El plugin integrado `java-library` permite exportar correctamente el tipo público `StateFlow`.

### Creación, consistencia y propagación

1. La factoría de `MainActivity` crea una `ClinicaVeterinaria` cuando `ViewModelProvider` necesita instanciar `ClinicaViewModel`. El ViewModel la recibe por el constructor como `RepositorioClinica` y su almacenamiento retiene la instancia durante recreaciones de la actividad. Desde las distintas interfaces se accede al mismo objeto.
2. Las operaciones del modelo usan el monitor de la sesión. Confirmar valida la ficha del cliente, el carrito y los importes, consume stock, registra el pedido y vacía el carrito. La revisión se publica al final de la operación. Los rechazos y las operaciones sin cambio efectivo conservan la revisión.
3. Cada contrato ofrece acceso a la misma señal observable. La revisión indica que procede volver a leer datos, y `StateFlow` puede agrupar cambios rápidos en el valor más reciente. Catálogo y existencias se leen juntos. El puente actual construye su `LiveData` a partir de una única instantánea bajo el monitor y consulta la revisión para volver a intentar lecturas asíncronas obsoletas. En esta fase los eventos de escritura de la aplicación y sus avisos siguen pasando por ese ViewModel.
4. La comprobación JVM observa la señal desde el contrato de resumen y verifica que, tras confirmar desde el contrato de registro, catálogo, carrito, resumen e historial queden coherentes en la instantánea leída tras recibir la revisión.

### Cotización y descuentos

`calcularImportesLinea` conserva la regla de descuento por cantidad, incluidos el umbral de cuatro unidades, el 10 % y el truncamiento por línea. Cotización y confirmación usan el mismo agregador monetario. Se mantiene el mayor descuento entre cantidad y promoción y el redondeo HALF_UP del IVA. La proyección de carrito conserva el detalle calculable de cada línea aunque un desbordamiento impida mostrar el total.

El modelo guarda el desglose al confirmar. El historial renderiza `Pedido.detalle` y los importes confirmados. El desglose por cantidad sigue siendo distinto del descuento promocional global cuando este último prevalece. Una prueba confirma un pedido con promoción, avanza el reloj hasta el día siguiente y demuestra que la nueva cotización cambia mientras el pedido anterior conserva sus cifras. Se mantiene el acceso histórico a `Pedido.productos`.

## Archivos del cambio

| Operación | Archivos |
|---|---|
| Creados en `:datos` | `datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/repositorio/RepositoriosClinica.kt`, `datos/src/test/kotlin/cl/duoc/veterinariaapp/datos/RepositoriosClinicaTest.kt` |
| Modificados en `:datos` | `Carrito.kt`, `ClinicaVeterinaria.kt`, `Importes.kt` y `Pedido.kt` en `datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/` |
| Modificados en `:app` | `ClinicaViewModel.kt`, `MainActivity.kt` y `SeccionPedidos.kt` en `app/src/main/java/cl/duoc/veterinariaapp/` |
| Pruebas modificadas en `:app` | `ClinicaViewModelTest.kt` incorpora el caso de sustitución. `NavegacionSemana6Test.kt` inyecta una sesión explícita en su fixture, conservando sus escenarios y aserciones. |
| Configuración modificada | `datos/build.gradle.kts` y `gradle/libs.versions.toml` |
| Informe creado | `docs/validacion-semana-7-fase-2.md` |

Se conservaron todos los archivos y casos heredados. La adaptación visual se limita a consumir el desglose en el historial. Diseño, navegación, animaciones, indicadores y comportamiento responsivo mantienen sus implementaciones previas.

## Resultados de validación

| Módulo | Heredadas aprobadas | Nuevas aprobadas | Fallidas | Omitidas |
|---|---:|---:|---:|---:|
| `:app` | 16 | 1 | 0 | 0 |
| `:datos` | 39 | 4 | 0 | 0 |
| `:utilidades` | 7 | 0 | 0 | 0 |
| **Total JUnit directo** | **62** | **5** | **0** | **0** |

Los cinco casos nuevos cubren la sustitución del repositorio en el ViewModel, la sesión compartida y su revisión observable, la invariancia tras rechazos o acciones sin efecto, el desglose parcial ante desbordamiento y los importes históricos tras el vencimiento de una promoción.

| Comprobación | Método y resultado |
|---|---|
| Gradle convencional | El Wrapper devolvió acceso denegado sobre el archivo `.zip.lck`. El reintento con Gradle 9.6.0 instalado, caché escribible y JDK 25 llegó al arranque del daemon, pero el cliente no se conectó. Las tareas de ensamblado, unitarias y Lint por Gradle quedaron sin ejecutar. |
| Compilación directa | Kotlin 2.2.10, plugin Compose 2.2.10 y JDK 25. Se recompilaron los tres módulos y las fuentes de unitarias e instrumentación empleando las dependencias resueltas y las clases generadas de recursos y BuildConfig. El compilador registró dos avisos heredados de deprecación de `createAndroidComposeRule`. |
| Android Lint | CLI 32.5.3 offline con los modelos debug existentes y las clases recién compiladas. **0 errores y 1 advertencia** en producción, `GradleDependency` por Kotlin Test 2.2.10 frente a 2.2.20. **0 errores y 0 advertencias** en los modelos unitario e instrumentado. Los tres análisis finalizaron con código 0. |
| Recursos y ensamblado | AAPT2 compiló y enlazó los recursos con API 37. El resultado es un paquete de recursos. El ensamblado de APK de aplicación y pruebas está pendiente. |
| Instrumentación | Los 18 casos compilaron y quedaron sin ejecutar. Se identificaron los perfiles Pixel 6 API 35 y Medium Phone API 37. ADB no pudo iniciar y conectar su servidor. |
| Git | `git diff --check` y `git diff --cached --check` pasaron. |

## Matriz preliminar

| Criterio | Resultado en Fase 2 |
|---|---|
| SRP | Las reglas e invariantes siguen en el Model. Los contratos distinguen resumen, catálogo y registro. |
| OCP | Se conservan los puntos de extensión existentes para promociones y reloj. Los contratos permiten sustituir la fuente de datos. |
| LSP | Las pruebas ejercitan la implementación a través de sus contratos y un doble sustituye lecturas y escrituras en el ViewModel. Las implementaciones futuras deben conservar la identidad canónica y la atomicidad del pedido. |
| ISP | Cada futuro consumidor puede recibir los contratos de su responsabilidad. El contrato agregado se usa en la transición. |
| DIP | El ViewModel depende del contrato. La factoría de la actividad conoce la implementación en memoria. |
| KISS | Se reutilizan los tres módulos, una sesión y el cálculo monetario existente. La propagación usa una revisión compartida. |
| MVVM | Model desacoplado de Android y Compose. El historial renderiza los datos calculados. La división de ViewModels pertenece a Fase 3. |

## Riesgos y decisiones para Fase 3

- Al extraer `MainViewModel`, `RegistroViewModel` y `ConsultaViewModel`, retener el mismo objeto de sesión en la raíz de composición y usar los contratos estrechos. Resolver el acoplamiento temporal a `RepositorioClinica` al migrar la última lectura agregada.
- Probar que el registro y la confirmación refresquen las demás pantallas mediante la revisión y que los resultados de lecturas antiguas se descarten durante la navegación. Mantener los avisos, cancelaciones y reintentos durante la transición.
- El flujo de carrito, cotización y confirmación se acepta provisionalmente como registro de pedidos para Forma B. El registro de clientes se analizará por separado en Fase 3.
- Repetir el ensamblado, Android Lint y la instrumentación con Gradle y ADB operativos para confirmar la ejecución real en los AVD. La compilación directa y JUnit no verifican la instalación, el ciclo de vida Android ni la UI en dispositivo.
- La Fase 3 queda sujeta a revisión de este informe.

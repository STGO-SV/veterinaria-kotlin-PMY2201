# PMY2201 — Experiencia 3, Semana 7, Forma B

## Fase 3 · Arquitectura MVVM y presentación

**VeterinariaApp · 2 de diciembre de 2026**

El trabajo partió de `semana-7` limpia en `cf142be`. Se verificaron las referencias locales de `main` y `semana-6` en `3cc3e76` y `semana-5` en `1c28b1f`. La línea base fue de 67 unitarias aprobadas, 18 casos instrumentados pendientes y 1 advertencia en Lint CLI. [Validación de Fase 2](validacion-semana-7-fase-2.md)

## Arquitectura y estado

| Módulo y paquetes | Responsabilidad |
|---|---|
| `:utilidades`, `cl.duoc.veterinariaapp.utilidades` | Validación, normalización y formato compartidos. |
| `:datos`, `cl.duoc.veterinariaapp.datos` y `datos.repositorio` | Entidades, reglas comerciales, inventario y transacción en `ClinicaVeterinaria`. Contratos JVM y proyecciones de lectura coherentes. |
| `:app`, `cl.duoc.veterinariaapp` | Composición de dependencias, ViewModels y vistas Compose. La ruta conecta estados y acciones. La pantalla mantiene navegación, animación y disposición. |

| ViewModel | Contrato inyectado | Estado y acciones |
|---|---|---|
| `MainViewModel` | `RepositorioResumen` | `EstadoInicio` expone conteos, último cliente y fase de lectura. Recibe visibilidad, actualización y reintento del resumen. |
| `RegistroViewModel` | `RepositorioRegistro` | `EstadoRegistro` contiene el borrador del cliente, la ficha seleccionada, el bloque de clientes, carrito, cotización e historial, y los avisos. Recibe edición, alta, selección, operaciones del carrito, confirmación, actualización del historial y reconocimiento de mensajes. |
| `ConsultaViewModel` | `RepositorioCatalogo` | `EstadoConsultaCatalogo` contiene catálogo, existencias, fase de consulta y avisos del alta de productos. Recibe visibilidad, reintento y la acción del formulario existente. |

Cada ViewModel publica un `StateFlow` de solo lectura. Los avisos visibles se representan como estado hasta que se reconocen, se sustituyen por otra operación o se limpian desde la ruta al cambiar de operación. Las acciones llegan como llamadas explícitas. Las banderas de interacción local, como expansión del historial, menús, scroll y animaciones, conservan su lugar en Compose. `RutaClinica` recolecta los tres flujos con `collectAsStateWithLifecycle` y pasa datos y callbacks a los Composables. Los indicadores de resumen e historial conservan su comportamiento. El catálogo presenta progreso o reintento solo durante una carga o un fallo.

### Sesión compartida y lecturas

`VeterinariaApplication` posee un `DependenciasClinica`. Su constructor de producción entrega la misma `ClinicaVeterinaria` mediante los tres contratos específicos. La factoría AndroidX los inyecta al crear cada ViewModel de ámbito Activity. Una recreación conserva los ViewModels en su `ViewModelStore` y la sesión sigue perteneciendo al proceso. Las pruebas pueden inyectar contratos o instalar un contenedor aislado. Cerrar el proceso reinicia los datos en memoria.

El monitor del modelo sigue protegiendo las escrituras y publica la revisión al final de cada modificación efectiva. El catálogo lee productos y stock juntos. `RepositorioRegistro.registro()` lee clientes, carrito, desglose e historial bajo el mismo monitor. Cada ViewModel observa una vez el flujo de revisiones durante su vida y actualiza su propia proyección. Ante cambios consecutivos puede recibir solo la última revisión y vuelve a consultar el modelo. Los consumidores convergen al dato vigente independientemente.

`ConsultaVisible` coordina las consultas activadas por una sección y vive dentro de cada ViewModel. Al salir, cancela la tarea y retira su indicador. Al reanudar una respuesta, compara la revisión observada con la actual y repite una lectura obsoleta. La visibilidad se activa por sección, de modo que volver a componer o cambiar el ancho no crea una nueva suscripción. La ruta mantiene las mismas pestañas, menú, fundidos, área desplazable y semántica de accesibilidad.

Se retiró `ClinicaViewModel` y el contrato de transición `RepositorioClinica`. La instantánea conjunta se conserva como API interna de `:datos` para que las pruebas del modelo sigan comprobando la invariancia sobre una lectura atómica. Los tres contratos públicos apuntan a una implementación concreta. Se conserva la transacción de Fase 2, con los mismos cálculos, promociones, redondeo e importes históricos.

## Registro de clientes y pedidos

En Clientes ya existían dos acciones distintas. **Guardar cliente** usa los campos nombre, correo, teléfono opcional y dirección para registrar una ficha real. **Elegir cliente** usa las fichas registradas mediante un selector de radio. Se reutilizaron el formulario, las validaciones y ambos recorridos. El borrador vive en `RegistroViewModel` y preserva el comportamiento al navegar o recrear la actividad. El alta actualiza el selector y el resumen. La compra usa la ficha canónica seleccionada. El flujo distribuido de catálogo, carrito, cotización y confirmación cumple la equivalencia de registro de pedidos aprobada para Forma B.

## Inventario del cambio

| Operación | Archivos |
|---|---|
| Creados en presentación | `MainViewModel.kt`, `RegistroViewModel.kt`, `ConsultaViewModel.kt`, `ConsultaVisible.kt`, `VeterinariaApplication.kt` |
| Modificados en presentación | `MainActivity.kt`, `PantallaClinica.kt`, `SeccionesClinica.kt`, `app/src/main/AndroidManifest.xml` y recursos `strings.xml` |
| Retirado | `ClinicaViewModel.kt` |
| Modelo | `ClinicaVeterinaria.kt`, `datos/repositorio/RepositoriosClinica.kt` |
| Dependencias | `app/build.gradle.kts` y `gradle/libs.versions.toml`, con Lifecycle Runtime Compose 2.10.0 para la recolección consciente del ciclo de vida. Se retiró la declaración directa de LiveData. |
| Pruebas | `ClinicaViewModelTest.kt` pasa a `PresentacionClinicaTest.kt`. Se adaptaron `ClinicaComposeTest.kt` y `NavegacionSemana6Test.kt`. |
| Documentación | `docs/validacion-semana-7-fase-3.md` |

## Validación técnica

| Módulo | Casos heredados aprobados | Casos nuevos aprobados | Fallidos | Omitidos |
|---|---:|---:|---:|---:|
| `:utilidades` | 7 | 0 | 0 | 0 |
| `:datos` | 43 | 0 | 0 | 0 |
| `:app` | 17 | 2 | 0 | 0 |
| **JUnit directo** | **67** | **2** | **0** | **0** |

Se adaptaron los 17 casos de presentación para observar sus respectivos estados. Los casos nuevos prueban un catálogo con doble, error, reintento y una sola lectura reactiva tras volver a navegar, y la convergencia de los tres estados después de altas, cambios consecutivos, rechazo y compra. La suite adaptada también verifica la cancelación y que una lectura de historial anterior a la confirmación deba repetirse. La prueba instrumentada adicional rota la actividad y verifica el mismo contenedor de aplicación, el registro y el borrador.

| Comprobación | Resultado |
|---|---|
| Compilación directa | Kotlin y plugin Compose 2.2.10 con JDK 25. Compilaron los tres módulos, las fuentes unitarias y ambos archivos instrumentados. Se generaron recursos y clases `R` con AAPT2. Hubo dos avisos heredados por `createAndroidComposeRule` deprecado. |
| Android Lint CLI 32.5.3 offline | **0 errores y 1 advertencia** en producción, `GradleDependency` por una versión más reciente de Kotlin Test. Los modelos unitario e instrumentado reportaron **0 errores y 0 advertencias**. Se reutilizaron los modelos de Gradle con las clases recién compiladas y la declaración actual de `Application`. |
| Gradle convencional y APK | El Wrapper falló al abrir `gradle-9.6.0-bin.zip.lck` por acceso denegado. Las tareas convencionales quedaron sin ejecutar. El enlace directo de recursos no constituye un APK de aplicación instalable. |
| Instrumentación | ADB no pudo iniciar el servidor ni comprobar su versión. **19 casos compilaron y quedaron sin ejecutar**. |
| Git | `git diff --check` y `git diff --cached --check` pasaron. |

Comprobaciones locales desde PowerShell, con el SDK y el AVD iniciados:

```powershell
Set-Location 'C:\Dev\Duoc\DAMI\veterinaria-kotlin'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :datos:test :utilidades:test :app:lintDebug
$sdkAndroid = 'C:\Users\santi\AppData\Local\Android\Sdk'
& "$sdkAndroid\platform-tools\adb.exe" devices -l
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
git diff --check
```

## Matriz preliminar de Forma B

| Criterio | Evidencia y alcance |
|---|---|
| Identificación y organización MVVM | Tres ViewModels, contratos específicos y composición identificable en la aplicación. |
| Modelo, repositorios y SRP | Modelo Kotlin/JVM, única sesión y lecturas que preservan consistencia. |
| ViewModels, estados y eventos | Estados inmutables, comandos explícitos y pruebas de error, reintento y cancelación. |
| Vistas Compose y KISS | Recolección consciente del ciclo de vida, Composables con datos y callbacks y cálculo histórico en el modelo. |
| SOLID y KISS globales | Una implementación compartida, inyección manual y contratos por responsabilidad. |
| Integración y funcionamiento | 69 unitarias directas e instrumentación compilada. Ejecución Android pendiente. |
| Documentación y entrega | Informes de las fases e inventario técnico disponibles. Evidencias de dispositivo y empaquetado corresponden a Fase 4. |

En Fase 4 quedan por comprobar el ensamblado convencional, la instalación y los 19 casos en un AVD, especialmente la rotación real, la recreación, los fundidos y el progreso con el reloj de Compose. También queda pendiente documentar la evidencia visual y preparar la entrega tras autorización.

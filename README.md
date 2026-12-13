# VeterinariaApp

Duoc UC · Desarrollo de Apps Móviles I (PMY2201) · Experiencia 3 · Semana 7 · Forma B

Aplicación Android de demostración para registrar clientes y productos, cotizar pedidos y consultar el historial de compras simuladas. El identificador de aplicación es `cl.duoc.veterinariaapp`.

## Funcionalidades

- **Clientes y Productos.** Alta de clientes, selección explícita de la ficha para el pedido, alta de productos y consulta del stock. El teléfono del cliente es opcional. El formulario acepta nueve dígitos nacionales después del prefijo fijo `(+56)`. El modelo rechaza fichas duplicadas.
- **Carrito y pedidos.** Edición de cantidades hasta 100 unidades por línea, validación de existencias, cotización y confirmación. Se consume stock al completar la confirmación. Un rechazo conserva las cantidades aplicadas. El historial presenta el desglose y los totales guardados desde el pedido más reciente.
- **Importes.** Desde cuatro unidades del mismo producto se aplica el 10 % al subtotal de esa línea y se trunca al peso. El modelo elige el mayor descuento entre cantidades y promoción activa, con prioridad para cantidades en empate. El IVA de 19 % se redondea al peso con `HALF_UP`. El catálogo inicial se carga sin promoción activa.
- **Navegación y consultas.** Las cinco secciones usan pestañas y menú, fundidos y una distribución responsiva que ubica el resumen junto a la sección activa cuando hay espacio. El resumen y el historial se pueden actualizar. El indicador muestra la lectura en curso y **Reintentar** permite recuperar una consulta fallida. **Agenda** informa «En desarrollo».

Desde la Fase 2 de Semana 8, el catálogo, las existencias, los clientes, el carrito pendiente, el cliente seleccionado y los pedidos se conservan en una base SQLite local gestionada con Room, en el almacenamiento privado de la aplicación, y se recuperan después de cerrar el proceso. La compra sigue siendo simulada y solo afecta el inventario local del dispositivo. [Persistencia local de Fase 2](docs/semana-8/fase-2/README.md)

Desde la Fase 3, cada pedido del historial se puede abrir con **Abrir pedido** en una pantalla de detalle independiente, que muestra sus líneas e importes históricos y permite compartir un resumen sin datos personales mediante el selector del sistema. El enlace `veterinariaapp://pedidos` abre el historial desde otras aplicaciones; cualquier otro enlace se rechaza sin realizar cambios. [Activities e Intents de Fase 3](docs/semana-8/fase-3/README.md)

Desde la Fase 4, la sección **Agenda** abre con **Abrir agenda** una agenda veterinaria en una pantalla independiente: permite registrar, consultar, reprogramar, marcar como atendidas y cancelar citas de los clientes registrados, sin superposiciones de horario y en el horario de Santiago de Chile. Las citas se conservan en la misma base local, y la actualización desde la versión anterior mantiene los datos comerciales. El enlace `veterinariaapp://pedidos` muestra el historial aunque esté abierta la agenda o el detalle de un pedido. [Agenda veterinaria de Fase 4](docs/semana-8/fase-4/README.md)

## Arquitectura MVVM

| Módulo | Responsabilidad | Dependencias internas |
|---|---|---|
| `:app` | Actividad Android, Jetpack Compose, composición de dependencias, ViewModels y pruebas de interfaz. | `:datos`, `:utilidades` |
| `:datos` | Repositorios, entidades, inventario, carrito, pedidos y cálculo de importes. | `:utilidades` |
| `:utilidades` | Validación, normalización, identidad y formato CLP. | — |

`MainViewModel` publica el resumen. `RegistroViewModel` administra el formulario de clientes, la selección, el carrito, la confirmación y el historial. `ConsultaViewModel` publica el catálogo y sus existencias y recibe el alta de productos. Los tres usan contratos específicos sobre una misma sesión en memoria. Compose recoge sus `StateFlow` de solo lectura con el ciclo de vida de la actividad. [Arquitectura MVVM y diagramas](docs/arquitectura-mvvm.md)

## Entorno

| Componente | Versión o configuración |
|---|---|
| Compilación | Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, JDK 25 para Gradle y bytecode JVM 11. |
| Android | `compileSdk` y `targetSdk` 37. `minSdk` 23. |
| Kotlin y Compose | Kotlin y compilador Compose 2.2.10. Compose BOM 2026.09.00, Compose UI 1.12.1, Material 3 1.4.0 y Activity Compose 1.13.0. |
| Estado | Lifecycle Runtime Compose, Runtime KTX y ViewModel 2.10.0. Coroutines Android y Core 1.10.2. |
| Pruebas | JUnit 4.13.2, Kotlin Test 2.2.10, AndroidX Test JUnit 1.3.0, Espresso 3.7.0. |

[Catálogo de versiones](gradle/libs.versions.toml) · [Configuración de la aplicación](app/build.gradle.kts)

## Compilación y ejecución

1. Abrir la carpeta raíz en Android Studio como proyecto Gradle. Instalar la plataforma API 37 desde **SDK Manager**, configurar JDK 25 para Gradle y sincronizar. Android Studio genera `local.properties` para el SDK local.
2. Iniciar un AVD o conectar un dispositivo Android. Seleccionar `app` y ejecutar con **Run**. En PowerShell, `adb devices -l` muestra los dispositivos disponibles si `platform-tools` está en `PATH`.
3. Para compilar, comprobar o instalar desde la raíz en PowerShell, ejecutar los comandos que correspondan.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
.\gradlew.bat :utilidades:test :datos:test :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
.\gradlew.bat :app:installDebug -PdemostrarProgreso=false
```

## Validación y evidencias

| Recurso | Contenido |
|---|---|
| [Arquitectura MVVM](docs/arquitectura-mvvm.md) | Módulos, ViewModels, contratos y flujos. |
| [Informe de validación](docs/validacion-semana-7.md) | Matriz de Forma B, pruebas y comprobaciones manuales. |
| [Índice visual](docs/evidencias/semana-7/README.md) | Flujo funcional, carga en modo demostración, orientación, tipografía y navegación con escalas de animación en cero. |
| [Índice de informes XML](docs/evidencias/semana-7/pruebas/README.md) | 69 pruebas unitarias, 19 instrumentadas en cada AVD y Android Lint. |
| [Pixel 6 API 35](docs/evidencias/semana-7/pruebas/instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml) · [Medium Phone API 37](docs/evidencias/semana-7/pruebas/instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml) | Informes XML de las dos corridas de instrumentación. |

Los informes incluidos respaldan **88 casos automatizados distintos y 107 ejecuciones aprobadas**. [Validación de Semana 6](docs/validacion-semana-6.md) · [Validación de Semana 5](docs/validacion-semana-5.md)

## Semana 8

| Recurso | Contenido |
|---|---|
| [Línea base de Semana 8](docs/semana-8/README.md) | Auditoría técnica de Fase 1, hallazgos H1 a H12 y evidencias. |
| [Fase 2: persistencia local y estado compartido](docs/semana-8/fase-2/README.md) | Room, transacciones, estado compartido, pruebas, validación en API 35 y API 37 y evidencias. |
| [Fase 3: Activities, Intents e integración externa](docs/semana-8/fase-3/README.md) | Detalle de pedidos en una Activity independiente, compartir el resumen de un pedido, enlace `veterinariaapp://pedidos`, pruebas, validación y evidencias. |
| [Fase 4: agenda veterinaria y gestión persistente de citas](docs/semana-8/fase-4/README.md) | `AgendaActivity`, reglas de disponibilidad, persistencia y migración Room de citas, corrección del enlace externo, pruebas, validación, actualización y evidencias. |
| [Fase 4B: corrección y estabilización de la navegación](docs/semana-8/fase-4b/README.md) | Corrección de la duplicación de `MainActivity` al volver desde el ícono a una tarea creada por el enlace externo (L8), diagnóstico, matriz de navegación, pruebas, validación y evidencias. |
| [Fase 5: Service, notificaciones de pedidos y Broadcast Receiver](docs/semana-8/fase-5/README.md) | Estados de pedidos con migración Room 2 a 3, Started Service de avisos locales, receptor de `ACTION_POWER_CONNECTED`, pruebas y evidencias. |
| [Fase 6: Content Provider e intercambio seguro de información](docs/semana-8/fase-6/README.md) | `ProveedorPedidos` de solo lectura con permiso `signature`, contrato público, consumidores de prueba, pruebas y evidencias. |
| [Fase 7: Interfaz de usuario y responsividad](docs/semana-8/fase-7/README.md) | Logotipo y descripción, validación en tiempo real de cantidades, historial en `LazyColumn` con acceso a las transiciones, pruebas y capturas responsivas. |
| [Fase 8: Validación integral del producto terminado](docs/semana-8/fase-8/README.md) | Regresión automatizada en API 35 y 37, secuencia integrada de componentes, pendientes resueltos y estado de cumplimiento. |
| [Políticas de documentación](docs/politicas-documentacion.md) | Criterios permanentes de documentación y evidencias del proyecto. |

Las secciones anteriores describen la entrega de Semana 7 y se conservan como referencia histórica, salvo los párrafos sobre la conservación de datos y el detalle de pedidos, agregados en Fase 2, Fase 3 y Fase 4.

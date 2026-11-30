# VeterinariaApp

Duoc UC · Desarrollo de Apps Móviles (PMY2201) · Experiencia 2 · Semana 6 · Forma B
Actividad sumativa individual «Avanzando hacia Android Studio»

Aplicación Android de demostración para registrar clientes y productos, preparar pedidos y consultar las compras simuladas de la sesión. El identificador de aplicación y el espacio de nombres son `cl.duoc.veterinariaapp`.

## Estructura

| Módulo | Responsabilidad | Dependencias internas |
| --- | --- | --- |
| `app` | Actividad Android, interfaz Jetpack Compose y Material 3, `ClinicaViewModel`, LiveData y pruebas Compose. | `datos`, `utilidades` |
| `datos` | Clientes, catálogo, inventario, carrito, pedidos, descuentos e importes. | `utilidades` |
| `utilidades` | Validación y normalización de entradas, identidad y formato CLP. | Ninguna |

`MainActivity` obtiene el ViewModel y presenta la interfaz Compose. El ViewModel expone el estado mediante LiveData y coordina las operaciones con corrutinas. [Configuración de módulos](settings.gradle.kts) · [Dependencias de la aplicación](app/build.gradle.kts).

## Entorno

| Componente | Versión o configuración |
| --- | --- |
| Windows y Android Studio | Windows 11 x64, Android Studio compilación `262.10968.63.2622.16840690` |
| Compilación | Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, complemento Kotlin para Compose 2.2.10, JDK 25 para el daemon, destino JVM 11 |
| SDK | Compilación y destino Android API 37, mínimo declarado API 23. Build-Tools 36.0.0 disponible en el entorno local |
| Interfaz | Compose BOM 2026.09.00, UI y pruebas Compose 1.12.1, Material 3 1.4.0, Activity Compose 1.13.0 |
| Estado y corrutinas | Lifecycle Runtime KTX, ViewModel y LiveData 2.10.0, Coroutines Android 1.10.2 |
| Pruebas | JUnit 4.13.2, Kotlin Test 2.2.10, AndroidX Test JUnit 1.3.0 y Espresso 3.7.0 |
| Perfiles de validación | Pixel 6 virtual (API 35) y Medium Phone virtual (API 37.0) |

El catálogo de versiones contiene las declaraciones del proyecto. [Catálogo de Gradle](gradle/libs.versions.toml).

## Apertura y ejecución

1. Abrir la carpeta que contiene `settings.gradle.kts` como proyecto en Android Studio. Configurar el SDK local en **SDK Manager** con la plataforma API 37 y confirmar que Gradle usa JDK 25. Permitir que Android Studio genere `local.properties` en el equipo.
2. Sincronizar Gradle. Iniciar el AVD `Pixel_6_API_35` o seleccionar un dispositivo disponible. Elegir la configuración `app` y pulsar **Run**.
3. Ejecutar las comprobaciones desde la raíz en Windows. La prueba conectada requiere un dispositivo en estado `device`.

```powershell
.\gradlew.bat :utilidades:test :datos:test :app:testDebugUnitTest --no-daemon
.\gradlew.bat :app:assembleDebug --no-daemon
.\gradlew.bat :app:lintDebug --no-daemon
.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon
```

Los informes de pruebas unitarias se generan bajo `build/test-results` de cada módulo. Los XML de instrumentación se generan bajo `app/build/outputs/androidTest-results`.

## Flujo y reglas

- **Navegación.** Las cinco secciones se pueden abrir desde el menú o las pestañas. La fila muestra las cinco pestañas juntas si sus etiquetas completas caben con el ancho y la escala de fuente disponibles. En espacios más estrechos se puede desplazar la fila. Clientes aparece con Fade In al iniciar. Entre secciones, el contenido saliente ejecuta Fade Out antes del Fade In del destino.
- **Distribución.** En ventanas anchas, el resumen aparece junto a la sección activa. En ventanas estrechas, el progreso, el resumen y la sección se ordenan verticalmente. El contenido conserva el desplazamiento con el teclado abierto.
- **Consultas.** Clientes y Pedidos consultan en segundo plano el resumen y el historial, respectivamente. **Actualizar** vuelve a consultar los datos en memoria. Durante la lectura aparece un indicador con un mensaje contextual. Si se produce un error, **Reintentar** mantiene disponible el último resultado válido.

- **Clientes y Productos.** Se registran clientes, se selecciona el cliente del pedido y se administran altas de productos con precio neto y stock inicial. Para informar un teléfono, se introducen nueve dígitos después del prefijo fijo `(+56)`. Se rechazan las identidades duplicadas de acuerdo con las reglas del dominio.
- **Carrito.** Se comprueban las existencias al agregar y al cambiar cantidades, con un máximo de 100 unidades por línea. Cotizar no reserva ni consume stock. Al confirmar se valida el pedido completo y se consumen existencias de forma atómica solo si la confirmación se realiza. En caso de rechazo se conserva el carrito con sus cantidades aplicadas.
- **Importes.** Desde cuatro unidades del mismo producto se aplica un descuento del 10 % al subtotal neto de esa línea. Cada descuento por cantidad se trunca al peso antes de sumar. Se usa el mayor entre el descuento total por cantidad y la promoción general por fecha, con prioridad para cantidad en caso de empate. El catálogo inicial carece de promoción activa. El IVA del 19 % se calcula sobre la base descontada con redondeo `HALF_UP` al peso. La interfaz muestra el desglose por artículo y los totales.
- **Validación.** Las operaciones rechazadas en Clientes, Productos y Carrito muestran un diálogo con indicaciones y el botón **Entendido**. El aviso conserva su estado al recrear la actividad. El alta de un cliente se confirma en un diálogo con **Aceptar**.
- **Pedidos.** El historial de solo lectura muestra las compras simuladas de la más reciente a la más antigua. Cada ficha expandible consulta los datos y totales registrados al confirmar. El resumen muestra clientes, pedidos y último cliente. **Agenda** muestra «En desarrollo».

Clientes, catálogo agregado, carrito y pedidos se mantienen en memoria durante la sesión. El ViewModel conserva el estado durante una recreación de la actividad. Al finalizar el proceso se inicia una sesión nueva. La confirmación representa una compra académica simulada y se limita al inventario local.

## Demostración del progreso

Para observar el indicador durante una lectura en memoria, se puede instalar una variante debug con una pausa de demostración de 1,8 s antes de la lectura. La pausa se activa con la propiedad `demostrarProgreso` y está desactivada por defecto.

```powershell
.\gradlew.bat :app:installDebug -PdemostrarProgreso=true
```

Para volver al comportamiento habitual, volver a instalar debug con la propiedad desactivada. La variante release siempre usa una pausa de cero.

```powershell
.\gradlew.bat :app:installDebug -PdemostrarProgreso=false
```

## Validación

La validación definitiva del 29 de noviembre de 2026 registra **62/62 unitarias y 18/18 instrumentadas por AVD** (Pixel 6 API 35 y Medium Phone API 37). Son **98 ejecuciones aprobadas**, sin sumar la repetición de las unitarias con Gradle. El ensamblado debug fue exitoso y lint registró **0 errores y 7 advertencias por disponibilidad de versiones**.

[Validación de la semana 6](docs/validacion-semana-6.md) · [Contraste con la pauta](docs/contraste-pauta-semana-6.md) · [Índice de evidencias de la semana 6](docs/evidencias/semana-6/README.md) · [Validación de la semana 5](docs/validacion-semana-5.md)

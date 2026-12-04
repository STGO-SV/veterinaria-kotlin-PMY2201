# Evidencias de Semana 7

Las quince capturas funcionales y arquitectónicas se cotejaron con las fuentes y los textos de interfaz de `e706d2c`. Las imágenes de Android Studio documentan la organización del código. Las capturas de la aplicación muestran estados compatibles con el flujo de registro y compra. Cuando el entorno se conoce por el registro de captura se indica en la tabla. E08b corresponde a una sesión independiente del flujo principal.

| ID | Archivo | Contenido visible | Requisito académico |
|---|---|---|---|
| E01 | [estructura-modular.png](estructura-modular.png) | Árbol de Android Studio con los módulos `app`, `datos` y `utilidades`. | Organización del proyecto. |
| E02a | [viewmodel-app.png](viewmodel-app.png) | Paquete de presentación con los tres ViewModels, las vistas Compose y `VeterinariaApplication`. | Separación de View y ViewModel. |
| E02b | [viewmodel-datos.png](viewmodel-datos.png) | Paquete de dominio con `ClinicaVeterinaria`, inventario, carrito, importes y el subpaquete de repositorios. | Separación del modelo. Las [interfaces de repositorio](../../../datos/src/main/kotlin/cl/duoc/veterinariaapp/datos/repositorio/RepositoriosClinica.kt) complementan el árbol. |
| E03 | [inicio-antes.png](inicio-antes.png) | Resumen inicial con cero clientes y cero pedidos. | Vista Compose y estado inicial de la sesión. |
| E04 | [registro-cliente.png](registro-cliente.png) | Formulario de cliente completado antes del alta. El resumen aún muestra cero clientes. | Captura de datos e interacción con el formulario. |
| E05 | [cliente-registrado.png](cliente-registrado.png) | Ficha disponible y seleccionada para el pedido. El resumen muestra un cliente registrado y lo identifica como el último. | Actualización reactiva del resumen y del selector a partir de una misma sesión. |
| E07 | [catalogo-antes.png](catalogo-antes.png) | Catálogo con diez unidades disponibles del antiparasitario. | Lectura de existencias desde el modelo. |
| E08 | [cotizacion.png](cotizacion.png) | Carrito con cuatro unidades. Se leen el subtotal de $23.600, el descuento de $2.360 y el neto de $21.240 CLP. El IVA y el total quedan fuera del encuadre. | Evidencia parcial de la cotización y del descuento. Las pruebas respaldan el cálculo completo. |
| E08b | [cotizacion_b.png](cotizacion_b.png) | Cotización independiente de seis unidades de alimento gato senior a $8.000 CLP. Subtotal $48.000, descuento de 10 % por $4.800, neto $43.200, IVA $8.208 y total $51.408 CLP. | Desglose completo de una cotización en otra sesión. |
| E09 | [pedido-confirmado.png](pedido-confirmado.png) | Aviso de confirmación de `PED-001`, carrito vacío y resumen con un pedido. | Comunicación del resultado de la transacción y actualización de la vista. |
| E10 | [catalogo-actualizado.png](catalogo-actualizado.png) | Seis unidades disponibles del antiparasitario con el aviso de confirmación de `PED-001` visible. | Propagación de la actualización de existencias al catálogo. |
| E11 | [historial-pedido.png](historial-pedido.png) | Detalle abierto de `PED-001`, con cuatro unidades, subtotal, descuento y total confirmado de $25.276 CLP. | Conservación del pedido y de sus importes históricos. |
| E12 | [resumen-final.png](resumen-final.png) | Resumen con un cliente y un pedido confirmado, junto a la ficha de `PED-001`. | Actualización del resumen global tras la confirmación. |
| E13 | [progreso-resumen.png](progreso-resumen.png) | Mensaje y barra lineal de carga en Clientes, con el resumen visible. | Estado de carga del resumen en modo demostración. |
| E14 | [progreso-historial.png](progreso-historial.png) | Mensaje y barra lineal de carga en Pedidos, con el resumen y el historial vacío visibles. | Estado de carga del historial en modo demostración. |

E13 y E14 se obtuvieron en Pixel 6 API 35 (Android 15), en vertical, con debug y `-PdemostrarProgreso=true`. El retardo de 1.800 ms permite observar el estado de carga. La ejecución normal consulta la sesión en memoria sin ese retardo. Los valores disponibles del resumen siguen visibles durante la consulta. Una captura fija muestra la carga en curso. La acción que inició la consulta, entrada a la sección o actualización, requiere un registro adicional.

## Orientación y escala tipográfica

Comprobación del 4 de diciembre de 2026 en la ejecución normal, sin retardo de demostración.

| Configuración | Pixel 6 API 35 · Android 15 | Medium Phone API 37 · Android 17 | Resultado visible |
|---|---|---|---|
| Vertical, fuente normal | [Captura](vertical-api35-fuente-normal.png) | [Captura](vertical-api37-fuente-normal.png) | Resumen sobre el formulario y cinco etiquetas visibles. |
| Vertical, fuente máxima | [Captura](vertical-api35-fuente-maxima.png) | [Captura](vertical-api37-fuente-maxima.png) | El resumen permanece sobre el formulario y la fila de pestañas rebasa el ancho. La instrumentación comprueba el acceso a Agenda con la fila desplazable. |
| Horizontal, fuente normal | [Captura](horizontal-api35-fuente-normal.png) | Sin respaldo visual | Pixel 6 muestra dos paneles y las cinco pestañas. |
| Horizontal, fuente máxima | [Captura](horizontal-api35-fuente-maxima.png) | [Captura](horizontal-api37-fuente-maxima.png) | Ambos AVD muestran dos paneles y las cinco pestañas. «Registrados» y «confirmados» se fragmentan en varias líneas en el resumen lateral. |

Las capturas documentan el estado visible. Los ensayos de rotación, redimensionamiento y navegación con fuente ampliada figuran en [las pruebas instrumentadas](pruebas/README.md#pruebas-instrumentadas).

## Animaciones del sistema

| Entorno | Evidencia | Alcance |
|---|---|---|
| Pixel 6 API 35, Android 15 | [Captura de configuración](animaciones-api35-desactivadas.png) | Aplicación en horizontal y terminal ADB. Se leen los resultados `0` de las escalas de ventana y transición. El registro manual consigna también `0` para la duración de animador. |
| Medium Phone API 37, Android 17 | [Captura de configuración](animaciones-api37-desactivadas.png) · [Grabación WebM](animaciones-api37-desactivadas.webm) | La captura presenta la aplicación en vertical, la selección del AVD y los comandos ADB. La grabación muestra Clientes, Productos, Carrito, Pedidos y Agenda, y el menú desplegable con la sección activa. |

La comprobación manual estableció `window_animation_scale`, `transition_animation_scale` y `animator_duration_scale` en `0` en ambos AVD. Las capturas permiten leer dos de las tres respuestas de ADB. La grabación representa la navegación en API 37 bajo esa configuración. La respuesta de cada animación interna de Compose queda fuera de la comprobación.

## Integridad

El inventario reúne quince capturas funcionales y arquitectónicas, siete capturas de orientación y tipografía, dos capturas de ajustes de animación y una grabación WebM de 20,8 s y 16,25 MB. [Manifiesto visual con SHA-256](manifiesto-evidencias.md) · [Informes de pruebas](pruebas/README.md) · [Resultados y matriz de Forma B](../../validacion-semana-7.md)

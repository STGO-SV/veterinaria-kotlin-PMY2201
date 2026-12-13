# Manual de usuario

VeterinariaApp gestiona los clientes, productos, pedidos y citas de una clínica veterinaria ficticia. Las compras son simuladas: no hay cobros, y los datos se guardan solo en el dispositivo. La pantalla principal muestra el logotipo, una descripción breve, el resumen de la clínica y cinco pestañas: **Clientes**, **Productos**, **Carrito**, **Pedidos** y **Agenda**. El menú de la esquina superior derecha ofrece las mismas secciones.

## Clientes

1. En **Clientes**, se completan el nombre y el correo electrónico. El teléfono (nueve dígitos después de `(+56)`) y la dirección son opcionales.
2. Se pulsa **Guardar cliente**. Si algún dato no es válido, un mensaje indica la causa; los clientes duplicados se rechazan.
3. En la lista de clientes se selecciona la ficha con la que se confirmarán los pedidos.

## Catálogo, carrito y confirmación

1. En **Productos**, se pulsa **Agregar al carrito** en los productos deseados. Desde esta sección también se pueden registrar productos nuevos.
2. En **Carrito**, la cantidad se ajusta con **−**, **+** o el campo **Cantidad**. Durante la escritura, el campo avisa si la cantidad está fuera de 1 a 100 o supera las existencias. **Aplicar cantidad** la registra.
3. El desglose muestra subtotal, descuento del 10 % desde cuatro unidades del mismo producto, IVA del 19 % y total.
4. Se pulsa **Confirmar pedido**. El pedido recibe un identificador `PED-NNN`, se descuentan las existencias y el carrito queda vacío.

## Historial y detalle de pedidos

- **Pedidos** lista los pedidos confirmados, del más reciente al más antiguo, con su identificador, fecha, estado, cliente y total. **Ver detalle** despliega el desglose dentro de la tarjeta.
- **Abrir pedido PED-NNN** abre la pantalla de detalle, con las líneas y los importes históricos.

## Actualización y cancelación

1. En el historial se pulsa **Actualizar o cancelar PED-NNN**, que solo aparece en los pedidos no terminales. **Abrir pedido** conduce a la misma pantalla.
2. En el detalle, **Pasar a «…»** avanza al estado siguiente: Confirmado → En preparación → Listo para retiro → Entregado. **Cancelar pedido** lo cancela y repone las existencias.
3. Entregado y Cancelado son estados finales: el historial indica «Estado final: el pedido no admite más cambios.» y no ofrece acciones.

## Notificaciones

- **Avisos de estado.** Cada cambio de estado genera un aviso local en el dispositivo, por ejemplo «PED-001: En preparación». El aviso no se envía al cliente y no contiene datos personales. Desde Android 13, la aplicación pide el permiso de notificaciones al primer cambio de estado. Si se deniega, el cambio se guarda igual, sin aviso.
- **Segundo plano.** El cambio lo completa un Service, incluso si la aplicación pasa a segundo plano inmediatamente después de pulsar el botón.
- **Apertura del historial.** Al pulsar el aviso se abre el historial.

## Compartir un pedido

En el detalle, **Compartir pedido** abre el selector del sistema con un resumen en texto (productos e importes), sin los datos de contacto del cliente.

## Agenda veterinaria

1. En **Agenda** se pulsa **Abrir agenda**.
2. Para registrar una cita se indican el cliente, la mascota, el motivo, la fecha, la hora y la duración. La agenda rechaza los horarios superpuestos y las fechas pasadas, en el horario de Santiago de Chile.
3. Desde el listado es posible reprogramar una cita, marcarla como atendida o cancelarla, y filtrar por estado.

## Enlace externo

Otra aplicación, o el comando siguiente, puede abrir el historial con el enlace `veterinariaapp://pedidos`. Cualquier otro enlace se rechaza sin realizar cambios.

```powershell
adb shell am start -a android.intent.action.VIEW -d "veterinariaapp://pedidos"
```

## Demostración del Broadcast Receiver

1. Se abre la aplicación, para que su proceso esté activo, y se concede el permiso de notificaciones si lo solicita.
2. Se pulsa Inicio para dejarla en segundo plano.
3. Se simulan la desconexión y la reconexión del cargador del emulador:

```powershell
adb emu power ac off
```

```powershell
adb emu power ac on
```

Aparece el aviso «Alimentación conectada». El receptor solo actúa mientras el proceso de la aplicación existe (registro dinámico, obligatorio para este evento desde Android 8) y no modifica datos.

## Demostración del Content Provider

El Content Provider expone, en solo lectura, el identificador, el estado, el total y la fecha de los pedidos. Solo pueden leerlo las aplicaciones firmadas con el mismo certificado que VeterinariaApp (permiso `LEER_PEDIDOS`, de nivel `signature`). El módulo `:consumidor-pedidos` incluye dos aplicaciones de prueba sin interfaz:

1. Se compila e instala VeterinariaApp debug y se crea al menos un pedido, por ejemplo `PED-001`.
2. Se compilan las variantes consumidoras en el mismo equipo, para que compartan la clave de depuración:

```powershell
.\gradlew.bat :consumidor-pedidos:assembleDebug :consumidor-pedidos:assembleAutorizadoDebugAndroidTest :consumidor-pedidos:assembleSinPermisoDebugAndroidTest
```

3. Se instalan las cuatro APK de `consumidor-pedidos/build/outputs/apk` con `adb install -t` y se ejecuta la consulta autorizada, con el estado vigente del pedido:

```powershell
adb shell am instrument -w -e class cl.duoc.veterinariaapp.consumidor.ConsultaExternaTest -e pedido PED-001 -e estado CONFIRMADO cl.duoc.veterinariaapp.consumidor.autorizado.test/androidx.test.runner.AndroidJUnitRunner
```

4. Al repetir el comando con `cl.duoc.veterinariaapp.consumidor.sinpermiso.test`, la consulta recibe `SecurityException` (Permission Denial).

El procedimiento [`consumo_fase6.py`](../semana-8/herramientas/consumo_fase6.py) automatiza estos pasos. El contrato completo (URI, columnas y tipos MIME) está en [Arquitectura](arquitectura.md#seguridad-y-permisos) y en [`ContratoPedidos`](../../app/src/main/java/cl/duoc/veterinariaapp/ContratoPedidos.kt).

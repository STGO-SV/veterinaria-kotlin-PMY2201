package cl.duoc.veterinariaapp.persistencia

import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.DetalleLineaPedido
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.identificadorPedido
import cl.duoc.veterinariaapp.utilidades.claveIdentidad
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/*
 * Conversión entre modelos de dominio y entidades. Las claves de identidad se calculan con la
 * misma función que usa la igualdad del dominio, de modo que los índices únicos aplican la misma
 * regla de detección de duplicados.
 */

internal fun Producto.aEntidad(existencias: Long): ProductoEntidad =
    ProductoEntidad(
        nombre = nombre,
        claveNombre = claveIdentidad(nombre),
        categoria = categoria,
        precioNeto = precio,
        existencias = existencias
    )

internal fun ProductoEntidad.aDominio(): Producto = Producto(nombre, precioNeto, categoria)

internal fun LineaCarritoConProducto.aDominio(): LineaPedido =
    LineaPedido(Producto(nombre, precioNeto, categoria), cantidad)

/** El [cliente] ya está normalizado por su constructor; la entidad conserva esos valores. */
internal fun Cliente.aEntidad(): ClienteEntidad =
    ClienteEntidad(
        nombre = nombre,
        telefono = telefono,
        correo = correo,
        direccion = direccion,
        claveNombre = claveIdentidad(nombre),
        claveCorreo = claveIdentidad(correo)
    )

/** Los valores almacenados ya están normalizados; el constructor del dominio los conserva. */
internal fun ClienteEntidad.aDominio(): Cliente = Cliente(nombre, telefono, correo, direccion)

internal fun DetalleLineaPedido.aEntidad(pedidoId: Long, posicion: Int, productoId: Long): LineaPedidoEntidad =
    LineaPedidoEntidad(
        pedidoId = pedidoId,
        posicion = posicion,
        productoId = productoId,
        nombreProducto = linea.producto.nombre,
        categoria = linea.producto.categoria,
        precioUnitario = linea.producto.precio,
        cantidad = linea.cantidad,
        subtotal = importes.subtotal,
        aplicaDescuento = importes.aplicaDescuento,
        descuento = importes.descuento
    )

internal fun LineaPedidoEntidad.aDominio(): DetalleLineaPedido =
    DetalleLineaPedido(
        LineaPedido(Producto(nombreProducto, precioUnitario, categoria), cantidad),
        ImportesLinea(subtotal, aplicaDescuento, descuento)
    )

internal fun entidadPedido(numero: Int, clienteId: Long, fecha: LocalDate, tasaIva: BigDecimal, importes: Importes) =
    PedidoEntidad(
        numero = numero,
        clienteId = clienteId,
        fecha = fecha.toString(),
        tasaIva = tasaIva.toPlainString(),
        subtotal = importes.subtotal,
        descuento = importes.descuento,
        impuesto = importes.impuesto,
        total = importes.total,
        descuentoPromocional = importes.descuentoPromocional
    )

internal fun PedidoEntidad.aDominio(cliente: Cliente, lineas: List<LineaPedidoEntidad>): Pedido =
    Pedido.restaurar(
        identificadorPedido(numero),
        cliente,
        lineas.sortedBy { it.posicion }.map { it.aDominio() },
        LocalDate.parse(fecha),
        Importes(subtotal, descuento, impuesto, total, descuentoPromocional),
        BigDecimal(tasaIva),
        estado
    )

/** Cita con su cliente. Una duración almacenada fuera de las admitidas indica datos corruptos. */
internal fun CitaEntidad.aDominio(cliente: Cliente): Cita = Cita(
    id = id,
    cliente = cliente,
    mascota = mascota,
    motivo = motivo,
    inicio = Instant.ofEpochMilli(inicio),
    duracion = checkNotNull(DuracionCita.desdeMinutos(duracionMinutos)) { "Duración almacenada no admitida." },
    estado = estado,
    observaciones = observaciones
)

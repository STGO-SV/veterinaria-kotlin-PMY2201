package cl.duoc.veterinariaapp.persistencia

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import cl.duoc.veterinariaapp.datos.CategoriaProducto

/*
 * Entidades de Room. Se mantienen separadas de los modelos de dominio de `:datos`, que siguen
 * siendo JVM puros. Los importes se guardan como INTEGER (pesos chilenos enteros), de modo que se
 * recuperan sin pérdida de precisión; la tasa de IVA aplicada se guarda como texto decimal exacto.
 */

/** Producto del catálogo con sus existencias. La identidad es el nombre normalizado y la categoría. */
@Entity(
    tableName = "productos",
    indices = [Index(value = ["clave_nombre", "categoria"], unique = true)]
)
internal data class ProductoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(name = "clave_nombre") val claveNombre: String,
    val categoria: CategoriaProducto,
    @ColumnInfo(name = "precio_neto") val precioNeto: Long,
    val existencias: Long
)

/** Ficha de cliente ya normalizada. La identidad es el nombre y el correo normalizados. */
@Entity(
    tableName = "clientes",
    indices = [Index(value = ["clave_nombre", "clave_correo"], unique = true)]
)
internal data class ClienteEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String,
    val correo: String,
    val direccion: String,
    @ColumnInfo(name = "clave_nombre") val claveNombre: String,
    @ColumnInfo(name = "clave_correo") val claveCorreo: String
)

/** Línea del carrito pendiente. Hay a lo sumo una línea por producto; [orden] conserva el orden de incorporación. */
@Entity(
    tableName = "carrito",
    foreignKeys = [ForeignKey(entity = ProductoEntidad::class, parentColumns = ["id"], childColumns = ["producto_id"])]
)
internal data class LineaCarritoEntidad(
    @PrimaryKey @ColumnInfo(name = "producto_id") val productoId: Long,
    val cantidad: Int,
    val orden: Long
)

/** Pedido confirmado con los importes y la tasa de IVA aplicados en el momento de la confirmación. */
@Entity(
    tableName = "pedidos",
    foreignKeys = [ForeignKey(entity = ClienteEntidad::class, parentColumns = ["id"], childColumns = ["cliente_id"])],
    indices = [Index(value = ["numero"], unique = true), Index(value = ["cliente_id"])]
)
internal data class PedidoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val numero: Int,
    @ColumnInfo(name = "cliente_id") val clienteId: Long,
    /** Fecha ISO-8601 (`aaaa-mm-dd`) en la zona horaria de la clínica. */
    val fecha: String,
    @ColumnInfo(name = "tasa_iva") val tasaIva: String,
    val subtotal: Long,
    val descuento: Long,
    val impuesto: Long,
    val total: Long,
    @ColumnInfo(name = "descuento_promocional") val descuentoPromocional: Long
)

/**
 * Línea histórica de un pedido. Copia el nombre, la categoría y el precio del producto para que
 * una modificación posterior del catálogo no altere el pedido confirmado.
 */
@Entity(
    tableName = "lineas_pedido",
    primaryKeys = ["pedido_id", "posicion"],
    foreignKeys = [
        ForeignKey(entity = PedidoEntidad::class, parentColumns = ["id"], childColumns = ["pedido_id"]),
        ForeignKey(entity = ProductoEntidad::class, parentColumns = ["id"], childColumns = ["producto_id"])
    ],
    indices = [Index(value = ["producto_id"])]
)
internal data class LineaPedidoEntidad(
    @ColumnInfo(name = "pedido_id") val pedidoId: Long,
    val posicion: Int,
    @ColumnInfo(name = "producto_id") val productoId: Long,
    @ColumnInfo(name = "nombre_producto") val nombreProducto: String,
    val categoria: CategoriaProducto,
    @ColumnInfo(name = "precio_unitario") val precioUnitario: Long,
    val cantidad: Int,
    val subtotal: Long,
    @ColumnInfo(name = "aplica_descuento") val aplicaDescuento: Boolean,
    val descuento: Long
)

/**
 * Estado de sesión compartido: una única fila (`id = 1`) con el cliente seleccionado.
 * Si el cliente dejara de existir, la clave foránea anula la selección.
 */
@Entity(
    tableName = "sesion",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntidad::class,
            parentColumns = ["id"],
            childColumns = ["cliente_seleccionado_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["cliente_seleccionado_id"])]
)
internal data class SesionEntidad(
    @PrimaryKey val id: Int = ID_SESION,
    @ColumnInfo(name = "cliente_seleccionado_id") val clienteSeleccionadoId: Long?
)

internal const val ID_SESION = 1

/** Línea del carrito unida a su producto, tal como se lee para cotizar. */
internal data class LineaCarritoConProducto(
    val cantidad: Int,
    @ColumnInfo(name = "producto_id") val productoId: Long,
    val nombre: String,
    val categoria: CategoriaProducto,
    @ColumnInfo(name = "precio_neto") val precioNeto: Long,
    val existencias: Long
)

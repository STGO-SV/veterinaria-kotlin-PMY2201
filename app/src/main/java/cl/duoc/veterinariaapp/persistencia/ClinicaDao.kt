package cl.duoc.veterinariaapp.persistencia

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.EstadoPedido

/**
 * Acceso bloqueante a la base de datos. Room rechaza estas llamadas en el hilo principal;
 * [RepositorioClinicaPersistente] las ejecuta dentro de transacciones desde un dispatcher de E/S.
 */
@Dao
internal interface ClinicaDao {
    @Query("SELECT * FROM productos ORDER BY id")
    fun productos(): List<ProductoEntidad>

    @Query("SELECT * FROM productos WHERE clave_nombre = :claveNombre AND categoria = :categoria")
    fun producto(claveNombre: String, categoria: CategoriaProducto): ProductoEntidad?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertarProducto(producto: ProductoEntidad): Long

    /** Descuenta existencias solo si alcanzan; devuelve las filas afectadas (0 o 1). */
    @Query("UPDATE productos SET existencias = existencias - :cantidad WHERE id = :id AND existencias >= :cantidad")
    fun descontarExistencias(id: Long, cantidad: Long): Int

    @Query("SELECT * FROM clientes ORDER BY id")
    fun clientes(): List<ClienteEntidad>

    @Query("SELECT * FROM clientes WHERE clave_nombre = :claveNombre AND clave_correo = :claveCorreo")
    fun cliente(claveNombre: String, claveCorreo: String): ClienteEntidad?

    @Query("SELECT * FROM clientes WHERE id = :id")
    fun clientePorId(id: Long): ClienteEntidad?

    @Query("SELECT COUNT(*) FROM clientes")
    fun totalClientes(): Int

    @Query("SELECT * FROM clientes ORDER BY id DESC LIMIT 1")
    fun ultimoCliente(): ClienteEntidad?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertarCliente(cliente: ClienteEntidad): Long

    @Query(
        "SELECT c.cantidad, c.producto_id, p.nombre, p.categoria, p.precio_neto, p.existencias " +
            "FROM carrito c JOIN productos p ON p.id = c.producto_id ORDER BY c.orden"
    )
    fun lineasCarrito(): List<LineaCarritoConProducto>

    @Query("SELECT * FROM carrito WHERE producto_id = :productoId")
    fun lineaCarrito(productoId: Long): LineaCarritoEntidad?

    @Query("SELECT COALESCE(MAX(orden), 0) + 1 FROM carrito")
    fun siguienteOrdenCarrito(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun guardarLineaCarrito(linea: LineaCarritoEntidad)

    @Query("DELETE FROM carrito WHERE producto_id = :productoId")
    fun quitarLineaCarrito(productoId: Long): Int

    @Query("DELETE FROM carrito")
    fun vaciarCarrito(): Int

    @Query("SELECT COUNT(*) FROM pedidos")
    fun totalPedidos(): Int

    @Query("SELECT * FROM pedidos ORDER BY numero")
    fun pedidos(): List<PedidoEntidad>

    @Query("SELECT * FROM lineas_pedido ORDER BY pedido_id, posicion")
    fun lineasPedidos(): List<LineaPedidoEntidad>

    /** Consulta por la columna `numero`, cubierta por su índice único. */
    @Query("SELECT * FROM pedidos WHERE numero = :numero")
    fun pedidoPorNumero(numero: Int): PedidoEntidad?

    /** Consulta por el prefijo `pedido_id` de la clave primaria de `lineas_pedido`. */
    @Query("SELECT * FROM lineas_pedido WHERE pedido_id = :pedidoId ORDER BY posicion")
    fun lineasDePedido(pedidoId: Long): List<LineaPedidoEntidad>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertarPedido(pedido: PedidoEntidad): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertarLineasPedido(lineas: List<LineaPedidoEntidad>)

    /** Cambia el estado solo si el pedido sigue en [esperado]; devuelve las filas afectadas (0 o 1). */
    @Query("UPDATE pedidos SET estado = :nuevo WHERE id = :id AND estado = :esperado")
    fun actualizarEstadoPedido(id: Long, nuevo: EstadoPedido, esperado: EstadoPedido): Int

    /** Repone existencias de un producto (cancelación de un pedido); devuelve las filas afectadas. */
    @Query("UPDATE productos SET existencias = existencias + :cantidad WHERE id = :id")
    fun reponerExistencias(id: Long, cantidad: Long): Int

    @Query("SELECT cliente_seleccionado_id FROM sesion WHERE id = $ID_SESION")
    fun clienteSeleccionadoId(): Long?

    @Query("UPDATE sesion SET cliente_seleccionado_id = :clienteId WHERE id = $ID_SESION")
    fun seleccionarCliente(clienteId: Long?): Int

    // --- Agenda (esquema versión 2) ---

    @Query("SELECT * FROM citas ORDER BY inicio, id")
    fun citas(): List<CitaEntidad>

    @Query("SELECT * FROM citas WHERE id = :id")
    fun cita(id: Long): CitaEntidad?

    @Query("SELECT * FROM citas WHERE estado = :estado AND inicio > :desde ORDER BY inicio, id")
    fun citasPorEstadoDesde(estado: EstadoCita, desde: Long): List<CitaEntidad>

    /**
     * Citas programadas que se solapan con `[inicio, fin)`, excepto [excluir]. Usa intervalos
     * semiabiertos: una cita que termina exactamente en [inicio] no se solapa.
     */
    @Query(
        "SELECT * FROM citas WHERE estado = 'PROGRAMADA' AND id != :excluir " +
            "AND inicio < :fin AND inicio + duracion_minutos * 60000 > :inicio ORDER BY inicio, id"
    )
    fun citasSolapadas(inicio: Long, fin: Long, excluir: Long): List<CitaEntidad>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertarCita(cita: CitaEntidad): Long

    /** Actualiza la cita solo si sigue en [estadoEsperado]; devuelve las filas afectadas (0 o 1). */
    @Query(
        "UPDATE citas SET inicio = :inicio, duracion_minutos = :duracionMinutos, estado = :estado " +
            "WHERE id = :id AND estado = :estadoEsperado"
    )
    fun actualizarCita(id: Long, inicio: Long, duracionMinutos: Int, estado: EstadoCita, estadoEsperado: EstadoCita): Int
}

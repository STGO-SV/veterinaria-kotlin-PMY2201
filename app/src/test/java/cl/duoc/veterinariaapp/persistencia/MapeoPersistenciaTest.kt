package cl.duoc.veterinariaapp.persistencia

import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.tasaIva
import cl.duoc.veterinariaapp.utilidades.claveIdentidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Conversión entre modelos de dominio y entidades de Room, sin base de datos. */
class MapeoPersistenciaTest {
    @Test fun productoConservaIdentidadPrecioCategoriaYExistencias() {
        val producto = Producto("  Champú   Neutro ", 4_500, CategoriaProducto.ASEO_E_HIGIENE)
        val entidad = producto.aEntidad(existencias = 8).copy(id = 12)
        assertEquals("champú neutro", entidad.claveNombre)
        assertEquals(4_500L, entidad.precioNeto)
        assertEquals(8L, entidad.existencias)
        val restaurado = entidad.aDominio()
        assertEquals(producto, restaurado)
        assertEquals(producto.nombre, restaurado.nombre)
        assertEquals(producto.precio, restaurado.precio)
        assertEquals(producto.categoria, restaurado.categoria)
    }

    @Test fun clienteNormalizadoSeRecuperaSinAlterarSusDatos() {
        val casos = listOf(
            Cliente(" Ana  María ", "912345678", " ANA@Example.cl ", null),
            Cliente(null, "+56 9 1234 5678", "sin.nombre@example.cl", "Calle Ficticia 5"),
            Cliente("Bruno", "+12 345 678 9012", "bruno@example.cl", " "),
            Cliente("Carla", "inválido", "carla@example.cl", "Pasaje 1")
        )
        for (cliente in casos) {
            val entidad = cliente.aEntidad()
            assertEquals(claveIdentidad(cliente.nombre), entidad.claveNombre)
            assertEquals(claveIdentidad(cliente.correo), entidad.claveCorreo)
            val restaurado = entidad.copy(id = 3).aDominio()
            assertEquals(cliente, restaurado)
            assertEquals(listOf(cliente.nombre, cliente.telefono, cliente.correo, cliente.direccion),
                listOf(restaurado.nombre, restaurado.telefono, restaurado.correo, restaurado.direccion))
        }
    }

    @Test fun clavesDeIdentidadCoincidenConLaIgualdadDelDominio() {
        val a = Cliente(" ANA ", null, "ANA@example.cl", "Otra")
        val b = Cliente("ana", "912345678", "ana@example.cl", null)
        assertEquals(a, b)
        assertEquals(a.aEntidad().claveNombre to a.aEntidad().claveCorreo, b.aEntidad().claveNombre to b.aEntidad().claveCorreo)
        val p = Producto("PELOTA", 1, CategoriaProducto.JUGUETES)
        val q = Producto(" pelota ", 2, CategoriaProducto.JUGUETES)
        assertEquals(p, q)
        assertEquals(p.aEntidad(0).claveNombre, q.aEntidad(0).claveNombre)
    }

    @Test fun pedidoConservaDesgloseImportesExactosTasaYFecha() {
        val caro = Producto("Caro", Long.MAX_VALUE / 4, CategoriaProducto.OTROS)
        val sesion = ClinicaVeterinaria(mapOf(caro to 10L, Producto("Alimento", 5_900, CategoriaProducto.ALIMENTOS) to 10L))
        sesion.registrarCliente("Ana", null, "ana@example.cl", null)
        val (_, alimento) = sesion.productosRegistrados()
        sesion.agregarAlCarrito(alimento, 4)
        val pedido = sesion.confirmarPedido(sesion.clientesRegistrados().single())

        val fecha = LocalDate.of(2026, 12, 10)
        val entidad = entidadPedido(7, clienteId = 1, fecha = fecha, tasaIva = tasaIva, importes = pedido.importes).copy(id = 5)
        assertEquals("2026-12-10", entidad.fecha)
        assertEquals("0.19", entidad.tasaIva)
        assertEquals(0, BigDecimal(entidad.tasaIva).compareTo(tasaIva))
        val lineas = pedido.detalle.mapIndexed { posicion, linea -> linea.aEntidad(5, posicion, productoId = 2) }
        val restaurado = entidad.aDominio(pedido.cliente, lineas.reversed())

        assertEquals("PED-007", restaurado.idPedido)
        assertEquals(fecha, restaurado.fecha)
        assertEquals(Importes(23_600, 2_360, 4_036, 25_276), restaurado.importes)
        assertEquals(pedido.detalle, restaurado.detalle)
        assertEquals(listOf(LineaPedido(alimento, 4)), restaurado.productos)
        assertEquals(5_900L, restaurado.productos.single().producto.precio)

        val extremo = Importes(Long.MAX_VALUE, 1, Long.MAX_VALUE - 1, Long.MAX_VALUE, 0)
        assertEquals(extremo, entidadPedido(1, 1, fecha, tasaIva, extremo).aDominio(pedido.cliente, lineas).importes)
        assertTrue(caro.precio > Int.MAX_VALUE)
        assertEquals(caro.precio, caro.aEntidad(1).aDominio().precio)
    }
}

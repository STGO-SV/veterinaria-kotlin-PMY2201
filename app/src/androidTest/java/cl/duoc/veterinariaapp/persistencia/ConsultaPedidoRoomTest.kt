package cl.duoc.veterinariaapp.persistencia

import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.abrirRepositorio
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.huella
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import java.math.BigDecimal
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Consulta de un pedido por identificador sobre Room real (caso A20, consulta R01). Usa un archivo
 * SQLite propio en disco, con datos ficticios, que se elimina al terminar.
 */
@RunWith(AndroidJUnit4::class)
class ConsultaPedidoRoomTest {
    private val nombre = nombreBaseDePrueba()
    private val abiertas = mutableListOf<BaseDatosClinica>()

    @After fun limpiar() {
        abiertas.forEach { it.close() }
        eliminarBase(nombre)
    }

    private fun abrir(): RepositorioClinicaPersistente {
        val (baseDatos, repositorio) = abrirRepositorio(nombre)
        abiertas += baseDatos
        return repositorio
    }

    @Test fun consultaElPedidoHistoricoPorIdentificadorTrasReabrirYModificarElCatalogo() {
        val repositorio = abrir()
        val producto = catalogoInicial().keys.first()
        repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null)
        val cliente = repositorio.clientesRegistrados().single()
        repositorio.agregarAlCarrito(producto, 4)
        val confirmado = repositorio.confirmarPedido(cliente)
        repositorio.agregarAlCarrito(producto, 1)
        repositorio.confirmarPedido(cliente)

        abiertas.last().openHelper.writableDatabase.execSQL(
            "UPDATE productos SET precio_neto = 99999, nombre = 'Renombrado' WHERE clave_nombre = 'antiparasitario (gatos y perros)'"
        )
        abiertas.removeAt(0).close()
        val reabierto = abrir()
        val revision = reabierto.revision.value
        val huella = reabierto.huella()

        val consultado = checkNotNull(reabierto.pedido("PED-001"))
        assertEquals(confirmado.huella(), consultado.huella())
        assertEquals(Importes(23_600, 2_360, 4_036, 25_276), consultado.importes)
        assertEquals(BigDecimal("0.19"), consultado.tasaImpuesto)
        assertEquals("Antiparasitario (gatos y perros)", consultado.detalle.single().linea.producto.nombre)
        assertEquals(5_900L, consultado.detalle.single().linea.producto.precio)
        assertEquals(reabierto.pedidosConfirmados().first().huella(), consultado.huella())
        assertEquals("PED-002", reabierto.pedido("PED-002")?.idPedido)

        assertNull(reabierto.pedido("PED-003"))
        assertNull(reabierto.pedido("PED-1"))
        assertNull(reabierto.pedido("1; DROP TABLE pedidos"))
        assertEquals("Las consultas no publican revisiones", revision, reabierto.revision.value)
        assertEquals(huella, reabierto.huella())
    }
}

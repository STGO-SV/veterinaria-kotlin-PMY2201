package cl.duoc.veterinariaapp.persistencia

import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.abrirRepositorio
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.StockInsuficiente
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.huella
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compatibilidad de contratos: la misma secuencia de operaciones produce los mismos resultados,
 * revisiones y errores en la implementación en memoria y en la persistente.
 */
@RunWith(AndroidJUnit4::class)
class ContratoRepositoriosTest {
    @Test fun memoriaYRoomCumplenElMismoContrato() {
        val nombre = nombreBaseDePrueba()
        val (baseDatos, persistente) = abrirRepositorio(nombre)
        try {
            val enMemoria = ClinicaVeterinaria()
            assertEquals(recorrer(enMemoria, enMemoria, enMemoria), recorrer(persistente, persistente, persistente))
        } finally {
            baseDatos.close()
            eliminarBase(nombre)
        }
    }

    private fun <T> recorrer(registro: T, catalogo: RepositorioCatalogo, resumen: RepositorioResumen): List<Any?>
        where T : RepositorioRegistro {
        val resultados = mutableListOf<Any?>()
        fun anotar(valor: Any?) {
            resultados += valor
            resultados += registro.revision.value
        }
        val (antiparasitario, alimento) = catalogoInicial().keys.toList()
        anotar(catalogo.catalogo())
        anotar(registro.registrarCliente(" Ana de prueba ", "912345678", "ana@example.cl", null))
        anotar(registro.registrarCliente("ANA DE PRUEBA", null, "ANA@example.cl", null))
        anotar(catalogo.registrarProducto(Producto("Correa de prueba", 2_500, CategoriaProducto.OTROS), 2))
        anotar(catalogo.registrarProducto(Producto("correa de PRUEBA", 1, CategoriaProducto.OTROS), 9))
        anotar(runCatching { registro.seleccionarCliente(Cliente("Nadie", null, "nadie@example.cl", null)) }.exceptionOrNull()?.javaClass)
        anotar(registro.seleccionarCliente(Cliente("ana de prueba", null, "ana@example.cl", null)).correo)
        registro.agregarAlCarrito(antiparasitario, 3)
        registro.agregarAlCarrito(alimento, 1)
        registro.modificarCantidad(antiparasitario, 4)
        registro.modificarCantidad(antiparasitario, 4)
        anotar(registro.carritoActual())
        anotar(runCatching { registro.agregarAlCarrito(alimento, 12) }.exceptionOrNull()?.let { (it as StockInsuficiente).faltantes })
        anotar(runCatching { registro.modificarCantidad(Producto("Otro", 1, CategoriaProducto.OTROS), 1) }.exceptionOrNull()?.javaClass)
        anotar(registro.cotizar())
        val cliente = registro.clienteSeleccionado()!!
        anotar(registro.confirmarPedido(cliente).huella())
        anotar(runCatching { registro.confirmarPedido(cliente) }.exceptionOrNull()?.javaClass)
        anotar(registro.quitarDelCarrito(alimento))
        registro.vaciarCarrito()
        anotar(catalogo.catalogo())
        anotar(resumen.resumen().let { listOf(it.totalClientes, it.totalPedidos, it.ultimoCliente?.correo) })
        anotar(registro.huella())
        assertThrows(IllegalArgumentException::class.java) { registro.cotizar() }
        return resultados
    }
}

package cl.duoc.veterinariaapp

import androidx.lifecycle.SavedStateHandle
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioPedidos
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

/**
 * Estados de [DetallePedidoViewModel] (U13 a U18). El hilo principal y el dispatcher de
 * almacenamiento se simulan con colas para verificar en qué contexto ocurre cada lectura.
 */
class DetallePedidoViewModelTest {
    private val principal = Cola("principal")
    private val almacenamiento = Cola("almacenamiento")
    private val scope = CoroutineScope(SupervisorJob() + principal)
    private val clinica = ClinicaVeterinaria()
    private val pedido: Pedido

    init {
        clinica.registrarCliente("Ana", null, "ana@example.cl", null)
        clinica.agregarAlCarrito(catalogoInicial().keys.first(), 4)
        pedido = clinica.confirmarPedido(clinica.clientesRegistrados().single())
    }

    @After fun cerrar() = scope.cancel()

    /** Repositorio de solo consulta que registra cada lectura y el contexto en que ocurre. */
    private inner class Espia(private val fallar: () -> Boolean = { false }) : RepositorioPedidos {
        val lecturas = mutableListOf<String>()
        override val revision = clinica.revision
        override fun pedido(idPedido: String): Pedido? {
            lecturas += "$idPedido@${Cola.actual}"
            if (fallar()) throw IllegalStateException("Fallo simulado del almacenamiento")
            return clinica.pedido(idPedido)
        }
    }

    private fun modelo(repositorio: RepositorioPedidos, vararg extras: Pair<String, Any?>) =
        DetallePedidoViewModel(repositorio, SavedStateHandle(mapOf(*extras)), scope, almacenamiento, preparar = {})

    @Test fun recuperaElPedidoFueraDelHiloPrincipal() {
        val espia = Espia()
        val detalle = modelo(espia, DetallePedidoActivity.EXTRA_ID_PEDIDO to pedido.idPedido)
        assertEquals(EstadoDetallePedido.Cargando, detalle.estado.value)
        principal.ejecutar()
        assertTrue("Ninguna lectura en el hilo principal", espia.lecturas.isEmpty())
        ejecutarTodo()
        assertEquals(listOf("PED-001@almacenamiento"), espia.lecturas)
        val cargado = detalle.estado.value as EstadoDetallePedido.Cargado
        assertSame(pedido, cargado.pedido)
        assertEquals(pedido.importes, cargado.pedido.importes)
    }

    @Test fun identificadorAusenteNoConsultaElRepositorio() {
        val espia = Espia()
        val detalle = modelo(espia)
        ejecutarTodo()
        assertEquals(EstadoDetallePedido.IdentificadorAusente, detalle.estado.value)
        assertTrue(espia.lecturas.isEmpty())
        val nulo = modelo(espia, DetallePedidoActivity.EXTRA_ID_PEDIDO to null)
        ejecutarTodo()
        assertEquals(EstadoDetallePedido.IdentificadorAusente, nulo.estado.value)
        assertTrue(espia.lecturas.isEmpty())
    }

    @Test fun identificadoresInvalidosNoConsultanElRepositorio() {
        val espia = Espia()
        val invalidos: List<Any> = listOf("", "PED-1", "ped-001", "PED-001 ", "1", "PED-000", "' OR 1=1 --", 1, 1L, listOf("PED-001"))
        for (valor in invalidos) {
            val detalle = modelo(espia, DetallePedidoActivity.EXTRA_ID_PEDIDO to valor)
            ejecutarTodo()
            assertEquals("Valor $valor", EstadoDetallePedido.IdentificadorInvalido, detalle.estado.value)
        }
        assertTrue(espia.lecturas.isEmpty())
        assertEquals(SolicitudDetalle.Valida("PED-001"), interpretarSolicitudDetalle("PED-001"))
    }

    @Test fun pedidoInexistente() {
        val detalle = modelo(Espia(), DetallePedidoActivity.EXTRA_ID_PEDIDO to "PED-999")
        ejecutarTodo()
        assertEquals(EstadoDetallePedido.Inexistente("PED-999"), detalle.estado.value)
    }

    @Test fun errorDeLecturaYReintento() {
        var fallar = true
        val espia = Espia { fallar }
        val detalle = modelo(espia, DetallePedidoActivity.EXTRA_ID_PEDIDO to "PED-001")
        ejecutarTodo()
        assertEquals(EstadoDetallePedido.Error("PED-001"), detalle.estado.value)

        fallar = false
        detalle.reintentar()
        assertEquals(EstadoDetallePedido.Cargando, detalle.estado.value)
        ejecutarTodo()
        assertSame(pedido, (detalle.estado.value as EstadoDetallePedido.Cargado).pedido)
        detalle.reintentar()
        ejecutarTodo()
        assertEquals("Reintentar sin error no relee", 2, espia.lecturas.size)
    }

    @Test fun procesarEntradasNoModificaDatosComerciales() {
        val revision = clinica.revision.value
        val antes = clinica.registro()
        val entradas: List<Any?> = listOf(null, "PED-001", "PED-999", "PED-1", 7, "veterinariaapp://pedidos")
        for (valor in entradas) {
            modelo(clinica, DetallePedidoActivity.EXTRA_ID_PEDIDO to valor)
            ejecutarTodo()
        }
        assertEquals(revision, clinica.revision.value)
        assertEquals(antes, clinica.registro())
    }

    /**
     * U36 (Fase 5): el cambio de estado se solicita fuera del hilo principal solo para transiciones
     * admitidas, y el pedido se vuelve a leer únicamente cuando el repositorio confirma el cambio.
     */
    @Test fun elCambioDeEstadoSeSolicitaFueraDelHiloPrincipalYRecargaTrasConfirmarse() {
        val solicitudes = mutableListOf<String>()
        val espia = Espia()
        val detalle = DetallePedidoViewModel(
            espia, SavedStateHandle(mapOf(DetallePedidoActivity.EXTRA_ID_PEDIDO to pedido.idPedido)), scope, almacenamiento,
            preparar = {}, solicitudEstado = { id, nuevo -> solicitudes += "$id:$nuevo@${Cola.actual}" }
        )
        ejecutarTodo()
        detalle.cambiarEstado(EstadoPedido.ENTREGADO)
        ejecutarTodo()
        assertTrue("Transición no admitida: sin solicitud", solicitudes.isEmpty())
        detalle.cambiarEstado(EstadoPedido.EN_PREPARACION)
        ejecutarTodo()
        assertEquals(listOf("PED-001:EN_PREPARACION@almacenamiento"), solicitudes)
        assertEquals("Sin confirmación no se relee", 1, espia.lecturas.size)
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.EN_PREPARACION)
        ejecutarTodo()
        assertEquals(2, espia.lecturas.size)
        assertEquals(EstadoPedido.EN_PREPARACION, (detalle.estado.value as EstadoDetallePedido.Cargado).pedido.estado)
    }

    private fun ejecutarTodo() {
        while (principal.pendiente() || almacenamiento.pendiente()) {
            principal.ejecutar()
            almacenamiento.ejecutar()
        }
    }

    private class Cola(private val nombre: String) : CoroutineDispatcher() {
        private val pendientes = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            pendientes.addLast(block)
        }
        fun pendiente() = pendientes.isNotEmpty()
        fun ejecutar() {
            while (pendientes.isNotEmpty()) {
                val anterior = actual
                actual = nombre
                try {
                    pendientes.removeFirst().run()
                } finally {
                    actual = anterior
                }
            }
        }

        companion object {
            var actual = "sin cola"
        }
    }
}

package cl.duoc.veterinariaapp.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

/** Selección compartida de cliente en la implementación en memoria (hallazgo H2). */
class SeleccionClienteTest {
    @Test fun seleccionaLaFichaRegistradaYPublicaUnaRevisionSoloSiCambia() {
        val sesion = ClinicaVeterinaria(emptyMap())
        sesion.registrarCliente("Ana", null, "ana@example.cl", null)
        sesion.registrarCliente("Bruno", null, "bruno@example.cl", null)
        val (ana, bruno) = sesion.clientesRegistrados()
        assertNull(sesion.clienteSeleccionado())
        val revision = sesion.revision.value

        assertSame(ana, sesion.seleccionarCliente(Cliente(" ANA ", "912345678", "ANA@example.cl", "Otra")))
        assertSame(ana, sesion.clienteSeleccionado())
        assertSame(ana, sesion.registro().clienteSeleccionado)
        assertEquals(revision + 1, sesion.revision.value)

        sesion.seleccionarCliente(ana)
        assertEquals(revision + 1, sesion.revision.value)
        sesion.seleccionarCliente(bruno)
        assertSame(bruno, sesion.clienteSeleccionado())
        assertEquals(revision + 2, sesion.revision.value)
    }

    @Test fun rechazaClientesNoRegistradosYConservaLaSeleccionVigente() {
        val sesion = ClinicaVeterinaria(emptyMap())
        sesion.registrarCliente("Ana", null, "ana@example.cl", null)
        val ana = sesion.seleccionarCliente(sesion.clientesRegistrados().single())
        val revision = sesion.revision.value
        assertThrows(IllegalArgumentException::class.java) {
            sesion.seleccionarCliente(Cliente("Otro", null, "otro@example.cl", null))
        }
        assertSame(ana, sesion.clienteSeleccionado())
        assertEquals(revision, sesion.revision.value)
    }
}

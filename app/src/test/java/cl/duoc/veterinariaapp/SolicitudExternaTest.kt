package cl.duoc.veterinariaapp

import org.junit.Assert.assertEquals
import org.junit.Test

/** Validación de las solicitudes externas recibidas por MainActivity (U09 a U12). */
class SolicitudExternaTest {
    private val ver = "android.intent.action.VIEW"
    private val principal = "android.intent.action.MAIN"
    private val historial = SolicitudExterna.Aceptada(DestinoExterno.HISTORIAL_PEDIDOS)

    @Test fun elArranqueOrdinarioNoSolicitaNavegacion() {
        assertEquals(SolicitudExterna.Ninguna, interpretarSolicitudExterna(principal, null))
        assertEquals(SolicitudExterna.Ninguna, interpretarSolicitudExterna(null, null))
    }

    @Test fun aceptaExclusivamenteLaUriAutorizada() {
        assertEquals(ENLACE_HISTORIAL, "veterinariaapp://pedidos")
        assertEquals(historial, interpretarSolicitudExterna(ver, "veterinariaapp://pedidos"))
        assertEquals(historial, interpretarSolicitudExterna(ver, "veterinariaapp://pedidos/"))
    }

    @Test fun rechazaEsquemasHostsYRutasNoAutorizados() {
        val rechazadas = listOf(
            "veterinariaapp://clientes",
            "veterinariaapp://carrito",
            "veterinariaapp://pedidos/PED-001",
            "veterinariaapp://pedidos/confirmar",
            "veterinariaapp://pedidos//",
            "veterinariaapp://pedidos/../clientes",
            "veterinariaapp://PEDIDOS",
            "VETERINARIAAPP://pedidos",
            "veterinariaapp://pedidos.example.cl",
            "veterinariaapp:pedidos",
            "veterinariaapp:///pedidos",
            "veterinariaapp://",
            "https://pedidos",
            "http://veterinariaapp/pedidos",
            "intent://pedidos#Intent;scheme=veterinariaapp;end",
            "file:///data/data/cl.duoc.veterinariaapp/databases/veterinaria.db",
            "content://cl.duoc.veterinariaapp/pedidos",
            "",
            " veterinariaapp://pedidos"
        )
        for (uri in rechazadas) {
            assertEquals("Debe rechazarse «$uri»", SolicitudExterna.Rechazada, interpretarSolicitudExterna(ver, uri))
        }
    }

    @Test fun rechazaParametrosPuertoUsuarioFragmentoYEntradasMalformadas() {
        val rechazadas = listOf(
            "veterinariaapp://pedidos?accion=confirmar",
            "veterinariaapp://pedidos?cliente=1",
            "veterinariaapp://pedidos?",
            "veterinariaapp://pedidos#PED-001",
            "veterinariaapp://pedidos#",
            "veterinariaapp://pedidos:8080",
            "veterinariaapp://pedidos:",
            "veterinariaapp://usuario@pedidos",
            "veterinariaapp://usuario:clave@pedidos",
            "veterinariaapp://pedidos/%2e%2e",
            "veterinariaapp://ped idos",
            "veterinariaapp://pedidos\n",
            "veterinariaapp://[::1]",
            "veterinariaapp://pedidos/" + "a".repeat(200),
            "%%%"
        )
        for (uri in rechazadas) {
            assertEquals("Debe rechazarse «$uri»", SolicitudExterna.Rechazada, interpretarSolicitudExterna(ver, uri))
        }
    }

    @Test fun rechazaAccionesNoAutorizadas() {
        val otras = listOf(
            principal to "veterinariaapp://pedidos",
            null to "veterinariaapp://pedidos",
            "android.intent.action.SEND" to "veterinariaapp://pedidos",
            "android.intent.action.EDIT" to "veterinariaapp://pedidos",
            "android.intent.action.DELETE" to "veterinariaapp://pedidos",
            "android.intent.action.SEND" to null,
            "cl.duoc.veterinariaapp.CONFIRMAR_PEDIDO" to null,
            ver to null
        )
        for ((accion, datos) in otras) {
            assertEquals("Debe rechazarse $accion $datos", SolicitudExterna.Rechazada, interpretarSolicitudExterna(accion, datos))
        }
    }
}

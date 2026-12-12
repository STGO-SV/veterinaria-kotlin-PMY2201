package cl.duoc.veterinariaapp

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.datos.EstadoPedido
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Fase 5: Service de estados de pedidos, avisos locales y receptor de alimentación (A39 a A43).
 *
 * El grafo aislado solicita los cambios a [ServicioEstadoPedidos], como el productivo. El permiso de
 * notificaciones se concede antes de cada caso (Android 13+); la denegación, que revocaría el permiso
 * y finalizaría el proceso de la prueba, se comprueba con el procedimiento ADB de la fase. Los avisos
 * se leen con `NotificationManager.getActiveNotifications`, que devuelve solo los de esta aplicación.
 */
@RunWith(AndroidJUnit4::class)
class AvisosFase5Test {
    private val grafo = GrafoConRepositorio(conServicio = true)
    private val compose = createEmptyComposeRule()

    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)

    private val gestor = contextoAplicacion.getSystemService(NotificationManager::class.java)

    @Before fun preparar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(contextoAplicacion.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        gestor.cancelAll()
    }

    @After fun limpiar() = gestor.cancelAll()

    private fun avisos(etiqueta: String): List<StatusBarNotification> = gestor.activeNotifications.filter { it.tag == etiqueta }

    private fun esperarAviso(etiqueta: String, titulo: String, segundos: Long = 10): StatusBarNotification? {
        val limite = System.currentTimeMillis() + segundos * 1000
        while (System.currentTimeMillis() < limite) {
            avisos(etiqueta).firstOrNull { it.notification.extras.getString(Notification.EXTRA_TITLE) == titulo }?.let { return it }
            Thread.sleep(200)
        }
        return null
    }

    private fun texto(aviso: StatusBarNotification): String =
        listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT).joinToString(" ") { aviso.notification.extras.getCharSequence(it).toString() }

    /**
     * A39 y A40: la transición solicitada desde el detalle se persiste y el Service publica el aviso de
     * EN_PREPARACION y luego el de LISTO_PARA_RETIRO, sin datos personales. La recreación de la
     * Activity no repite la solicitud ni genera avisos.
     */
    @Test fun laTransicionDesdeElDetalleGeneraElAvisoDelServicio() {
        grafo.sembrarPedidos()
        val escenario = ActivityScenario.launch<DetallePedidoActivity>(DetallePedidoActivity.intencion(contextoAplicacion, "PED-001"))
        try {
            compose.waitUntil(10_000) { compose.onAllNodesWithTagExists("detalle_avanzar") }
            compose.onNodeWithTag("detalle_avanzar").performClick()
            val aviso = assertNotNull_("Aviso de EN_PREPARACION", esperarAviso(AvisosLocales.ETIQUETA_PEDIDO, "PED-001: En preparación"))
            assertEquals(1, aviso.id)
            assertEquals("PED-001: En preparación El pedido se está preparando.", texto(aviso))
            for (dato in listOf(CLIENTE_FICTICIO, CORREO_FICTICIO, TELEFONO_FICTICIO, DIRECCION_FICTICIA)) {
                assertFalse("Sin datos personales", texto(aviso).contains(dato))
            }
            assertNotNull("Abre el historial", aviso.notification.contentIntent)
            assertEquals(EstadoPedido.EN_PREPARACION, grafo.repositorio.pedido("PED-001")?.estado)
            compose.waitUntil(10_000) { compose.onAllNodesWithTextExists("Estado: En preparación") }

            gestor.cancelAll()
            val revision = grafo.repositorio.revision.value
            escenario.recreate()
            compose.waitForIdle()
            Thread.sleep(2_000)
            assertTrue("La recreación no genera avisos", avisos(AvisosLocales.ETIQUETA_PEDIDO).isEmpty())
            assertEquals(revision, grafo.repositorio.revision.value)

            compose.waitUntil(10_000) { compose.onAllNodesWithTagExists("detalle_avanzar") }
            compose.onNodeWithTag("detalle_avanzar").performClick()
            assertNotNull("Aviso de LISTO_PARA_RETIRO", esperarAviso(AvisosLocales.ETIQUETA_PEDIDO, "PED-001: Listo para retiro"))
            assertEquals(EstadoPedido.LISTO_PARA_RETIRO, grafo.repositorio.pedido("PED-001")?.estado)
            compose.onNodeWithText("Estado: Listo para retiro").assertExists()
        } finally {
            escenario.close()
        }
    }

    /**
     * A41: una transición no permitida, una solicitud sin la acción propia o con un pedido inexistente
     * no modifican datos ni generan avisos; dos solicitudes idénticas aplican una sola transición.
     */
    @Test fun lasSolicitudesNoPermitidasODuplicadasNoGeneranAvisosAdicionales() {
        grafo.sembrarPedidos()
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            val antes = grafo.repositorio.estadoComercial()
            contextoAplicacion.startService(ServicioEstadoPedidos.solicitud(contextoAplicacion, "PED-001", EstadoPedido.ENTREGADO))
            contextoAplicacion.startService(ServicioEstadoPedidos.solicitud(contextoAplicacion, "PED-999", EstadoPedido.EN_PREPARACION))
            contextoAplicacion.startService(
                Intent(contextoAplicacion, ServicioEstadoPedidos::class.java).setAction("otra.accion")
                    .putExtra(ServicioEstadoPedidos.EXTRA_ID_PEDIDO, "PED-001")
                    .putExtra(ServicioEstadoPedidos.EXTRA_ESTADO, EstadoPedido.EN_PREPARACION.name)
            )
            Thread.sleep(3_000)
            assertTrue("Sin avisos", avisos(AvisosLocales.ETIQUETA_PEDIDO).isEmpty())
            assertEquals(antes, grafo.repositorio.estadoComercial())
            assertEquals(EstadoPedido.CONFIRMADO, grafo.repositorio.pedido("PED-001")?.estado)

            val revision = grafo.repositorio.revision.value
            repeat(2) {
                contextoAplicacion.startService(ServicioEstadoPedidos.solicitud(contextoAplicacion, "PED-002", EstadoPedido.EN_PREPARACION))
            }
            assertNotNull(esperarAviso(AvisosLocales.ETIQUETA_PEDIDO, "PED-002: En preparación"))
            Thread.sleep(2_000)
            assertEquals("Una sola transición confirmada", revision + 1, grafo.repositorio.revision.value)
            assertEquals(1, avisos(AvisosLocales.ETIQUETA_PEDIDO).size)
        } finally {
            principal.close()
        }
    }

    /** A42: el receptor ignora acciones no admitidas y, ante la conexión, publica su aviso sin tocar datos. */
    @Test fun elReceptorValidaLaAccionYNoModificaDatos() {
        grafo.sembrarPedidos()
        val antes = grafo.repositorio.estadoComercial()
        val receptor = ReceptorAlimentacion()
        receptor.onReceive(contextoAplicacion, Intent(Intent.ACTION_POWER_DISCONNECTED))
        receptor.onReceive(contextoAplicacion, Intent("cl.duoc.veterinariaapp.OTRA"))
        receptor.onReceive(contextoAplicacion, null)
        Thread.sleep(1_000)
        assertTrue(avisos(AvisosLocales.ETIQUETA_ALIMENTACION).isEmpty())
        receptor.onReceive(contextoAplicacion, Intent(Intent.ACTION_POWER_CONNECTED))
        assertNotNull(esperarAviso(AvisosLocales.ETIQUETA_ALIMENTACION, "Alimentación conectada"))
        assertEquals(antes, grafo.repositorio.estadoComercial())
    }

    /** A43: una aplicación (sin privilegios de sistema) no puede emitir el broadcast protegido del sistema. */
    @Test fun unaAplicacionNoPuedeSimularLaConexionALaAlimentacion() {
        assertThrows(SecurityException::class.java) {
            contextoAplicacion.sendBroadcast(Intent(Intent.ACTION_POWER_CONNECTED))
        }
        Thread.sleep(1_000)
        assertTrue(avisos(AvisosLocales.ETIQUETA_ALIMENTACION).isEmpty())
    }

    private fun <T : Any> assertNotNull_(mensaje: String, valor: T?): T {
        assertNotNull(mensaje, valor)
        return valor!!
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTagExists(etiqueta: String): Boolean =
    onAllNodes(androidx.compose.ui.test.hasTestTag(etiqueta)).fetchSemanticsNodes().isNotEmpty()

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextExists(texto: String): Boolean =
    onAllNodes(androidx.compose.ui.test.hasText(texto)).fetchSemanticsNodes().isNotEmpty()

package cl.duoc.veterinariaapp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import cl.duoc.veterinariaapp.datos.SolicitudCita
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.Duration

/**
 * Corrección de la limitación L1 de Fase 3 (casos A31 a A34): la URI `veterinariaapp://pedidos`
 * llega a la misma instancia de [MainActivity] y muestra el historial aunque [AgendaActivity] o
 * [DetallePedidoActivity] estén visibles. Se usa un Intent implícito, que el sistema resuelve con el
 * filtro declarado por [EnlaceExternoActivity], como lo haría otra aplicación.
 */
@RunWith(AndroidJUnit4::class)
class EnlaceAgendaTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoConRepositorio()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val paquete = contextoAplicacion.packageName

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.sembrarPedidos()
        grafo.repositorio.registrarCita(
            SolicitudCita(grafo.repositorio.clientesRegistrados().single(), "Luna", "Control anual",
                java.time.Instant.now().plus(Duration.ofDays(1)))
        )
    }

    /** A31: con AgendaActivity visible, el enlace muestra el historial en la misma MainActivity. */
    @Test fun conLaAgendaVisibleElEnlaceMuestraElHistorial() {
        val antes = grafo.repositorio.estadoComercial()
        val citas = grafo.repositorio.citas()
        val escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val principal = esperar<MainActivity>()
            abrirPestana("AGENDA")
            compose.onNodeWithTag("abrir_agenda").performScrollTo().performClick()
            esperar<AgendaActivity>()

            enviarEnlace(ENLACE_HISTORIAL)
            verificarHistorial(principal)
            // Aperturas consecutivas: un segundo enlace no duplica MainActivity ni cambia datos.
            enviarEnlace(ENLACE_HISTORIAL)
            verificarHistorial(principal)
            assertEquals(antes, grafo.repositorio.estadoComercial())
            assertEquals(citas, grafo.repositorio.citas())

            // Recreación posterior: no repite el enlace ni pierde la sección.
            escenario.recreate()
            compose.onNodeWithTag("pestana_PEDIDOS").assertIsSelected()
            compose.onNodeWithText("Historial de pedidos").performScrollTo().assertIsDisplayed()
        } finally {
            escenario.close()
        }
    }

    /** A32: con DetallePedidoActivity visible, el enlace muestra el historial y cierra el detalle. */
    @Test fun conElDetalleVisibleElEnlaceMuestraElHistorial() {
        val antes = grafo.repositorio.estadoComercial()
        val escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val principal = esperar<MainActivity>()
            abrirPestana("PEDIDOS")
            compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))
            compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().performClick()
            esperar<DetallePedidoActivity>()
            compose.onNodeWithText("Pedido PED-001").assertIsDisplayed()

            enviarEnlace(ENLACE_HISTORIAL)
            verificarHistorial(principal)
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            escenario.close()
        }
    }

    /** A33: un enlace no admitido recibido con la agenda visible se rechaza sin mutaciones. */
    @Test fun unEnlaceInvalidoConLaAgendaVisibleSeRechazaSinMutaciones() {
        val antes = grafo.repositorio.estadoComercial()
        val citas = grafo.repositorio.citas()
        val escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val principal = esperar<MainActivity>()
            abrirPestana("AGENDA")
            compose.onNodeWithTag("abrir_agenda").performScrollTo().performClick()
            esperar<AgendaActivity>()
            enviarEnlace("veterinariaapp://pedidos?accion=cancelar&cita=1")
            compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is MainActivity }
            assertSame(principal, actividadReanudada())
            compose.onNode(hasText("Enlace no admitido") and hasAnyAncestor(isDialog())).assertIsDisplayed()
            compose.onNode(hasText("Entendido") and hasAnyAncestor(isDialog())).performClick()
            assertEquals(antes, grafo.repositorio.estadoComercial())
            assertEquals(citas, grafo.repositorio.citas())
        } finally {
            escenario.close()
        }
    }

    /** A34: el receptor reenvía solo la acción y la URI, con flags fijos; descarta extras, ClipData y flags del emisor. */
    @Test fun elReenvioNoPropagaExtrasNiFlagsDelEmisor() {
        val recibido = Intent(Intent.ACTION_VIEW, Uri.parse(ENLACE_HISTORIAL))
            .putExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO, "PED-001")
            .putExtra("accion", "vaciar_carrito")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
            .apply { clipData = android.content.ClipData.newRawUri("adjunto", Uri.parse("content://otra.app/archivo")) }
        val reenviado = reenvioAMainActivity(contextoAplicacion, recibido)
        assertEquals(android.content.ComponentName(contextoAplicacion, MainActivity::class.java), reenviado.component)
        assertEquals(Intent.ACTION_VIEW, reenviado.action)
        assertEquals(Uri.parse(ENLACE_HISTORIAL), reenviado.data)
        assertEquals(null, reenviado.extras)
        assertEquals(null, reenviado.clipData)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP, reenviado.flags)
        assertTrue(reenviado.categories.isNullOrEmpty())
    }

    /** Intent implícito como el de otra aplicación; se limita al paquete para no abrir el selector. */
    private fun enviarEnlace(uri: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(paquete)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO, "PED-002")
        contextoAplicacion.startActivity(intent)
    }

    private fun verificarHistorial(principal: MainActivity) {
        compose.waitUntil(timeoutMillis = 10_000) {
            actividadReanudada() is MainActivity &&
                actividadesVivas().none { it is AgendaActivity || it is DetallePedidoActivity || it is EnlaceExternoActivity }
        }
        assertSame("La misma instancia recibe el enlace", principal, actividadReanudada())
        assertEquals("Una sola MainActivity", 1, actividadesVivas().count { it is MainActivity })
        assertTrue("Sin el receptor en la pila", actividadesVivas().none { it is EnlaceExternoActivity })
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Historial de pedidos")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("pestana_PEDIDOS").assertIsSelected()
        compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))
        compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().assertIsDisplayed()
    }

    private fun actividadesVivas(): List<Activity> {
        val vivas = mutableListOf<Activity>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val registro = ActivityLifecycleMonitorRegistry.getInstance()
            for (etapa in listOf(Stage.PRE_ON_CREATE, Stage.CREATED, Stage.STARTED, Stage.RESUMED, Stage.PAUSED, Stage.STOPPED, Stage.RESTARTED)) {
                vivas += registro.getActivitiesInStage(etapa)
            }
        }
        return vivas
    }

    private inline fun <reified T> esperar(): T {
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is T }
        return actividadReanudada() as T
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.performClick().assertIsSelected()
    }
}

package cl.duoc.veterinariaapp

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.assertCountEquals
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
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Intent Filter de `veterinariaapp://pedidos` y tratamiento de solicitudes externas en MainActivity
 * (casos A14 a A17). Las solicitudes se entregan a MainActivity con un Intent explícito, como podría
 * hacerlo cualquier aplicación por estar exportada; la resolución mediante el filtro se verifica con
 * PackageManager y, desde fuera del proceso, con ADB.
 */
@RunWith(AndroidJUnit4::class)
class EnlaceExternoTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoConRepositorio()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val paquete = contextoAplicacion.packageName

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.sembrarPedidos()
    }

    /** A14: resolución del filtro y exportación de los componentes propios (adaptada en Fase 4). */
    @Test fun laUriAutorizadaSeResuelveAMainActivityYElDetalleNoEstaExportado() {
        val gestor = contextoAplicacion.packageManager
        val ver = Intent(Intent.ACTION_VIEW, Uri.parse(ENLACE_HISTORIAL)).addCategory(Intent.CATEGORY_BROWSABLE)
        val propias = gestor.queryIntentActivities(ver, 0).filter { it.activityInfo.packageName == paquete }
        // Fase 4: el filtro pasó de MainActivity a su receptor EnlaceExternoActivity, que reenvía el
        // enlace a MainActivity. Se conserva la exigencia de un único destino propio.
        assertEquals(listOf(EnlaceExternoActivity::class.java.name), propias.map { it.activityInfo.name })

        for (uri in listOf("veterinariaapp://clientes", "https://pedidos", "veterinariaapp:pedidos")) {
            val otra = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE)
            assertTrue("«$uri» no debe resolverse a la aplicación",
                gestor.queryIntentActivities(otra, 0).none { it.activityInfo.packageName == paquete })
        }
        val enviar = Intent(Intent.ACTION_SEND).setType("text/plain")
        assertTrue(gestor.queryIntentActivities(enviar, 0).none { it.activityInfo.packageName == paquete })

        val detalle = gestor.getActivityInfo(ComponentName(paquete, DetallePedidoActivity::class.java.name), 0)
        assertFalse("DetallePedidoActivity no se exporta", detalle.exported)
        val principal = gestor.getActivityInfo(ComponentName(paquete, MainActivity::class.java.name), PackageManager.GET_META_DATA)
        assertTrue("MainActivity se exporta por el launcher", principal.exported)
        val receptor = gestor.getActivityInfo(ComponentName(paquete, EnlaceExternoActivity::class.java.name), 0)
        assertTrue("El receptor del enlace se exporta", receptor.exported)
    }

    /** A15 y A17: apertura del historial con la aplicación cerrada, sin mutaciones ni efectos repetidos. */
    @Test fun laUriAutorizadaAbreElHistorialSinModificarDatos() {
        val antes = grafo.repositorio.estadoComercial()
        val escenario = ActivityScenario.launch<MainActivity>(
            enlace(ENLACE_HISTORIAL)
                // Extras arbitrarios: deben ignorarse.
                .putExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO, "PED-001")
                .putExtra("accion", "confirmar")
        )
        try {
            esperarSeccion("PEDIDOS")
            compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))
            compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().assertIsDisplayed()
            compose.onAllNodes(isDialog()).assertCountEquals(0)
            assertTrue("No se abre el detalle", actividadReanudada() is MainActivity)

            // Tras navegar a otra sección, una recreación no vuelve a aplicar el enlace.
            abrirPestana("CLIENTES")
            escenario.recreate()
            compose.onNodeWithTag("pestana_CLIENTES").assertIsSelected()
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            escenario.close()
        }
    }

    /** A15: con la aplicación abierta, un Intent nuevo reutilizado por la instancia superior (onNewIntent). */
    @Test fun conLaAplicacionAbiertaElEnlaceNavegaAlHistorial() {
        val antes = grafo.repositorio.estadoComercial()
        val escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            compose.onNodeWithTag("pestana_CLIENTES").assertIsSelected()
            escenario.onActivity { actividad ->
                actividad.startActivity(enlace(ENLACE_HISTORIAL).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
            esperarSeccion("PEDIDOS")
            assertEquals(Lifecycle.State.RESUMED, escenario.state)
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            escenario.close()
        }
    }

    /** A16 y A17: rechazo controlado de URI y acciones no autorizadas. */
    @Test fun lasSolicitudesNoAutorizadasSeRechazanSinMutaciones() {
        val antes = grafo.repositorio.estadoComercial()
        val rechazadas = listOf(
            enlace("veterinariaapp://pedidos/PED-001"),
            enlace("veterinariaapp://pedidos?accion=confirmar&cliente=1"),
            enlace("veterinariaapp://pedidos#vaciar"),
            enlace("veterinariaapp://clientes"),
            enlace("veterinariaapp://pedidos:8080"),
            Intent("cl.duoc.veterinariaapp.CONFIRMAR_PEDIDO").setClassName(paquete, MainActivity::class.java.name)
                .putExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO, "PED-001"),
            Intent(Intent.ACTION_SEND).setClassName(paquete, MainActivity::class.java.name)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT, "vaciar carrito")
        )
        for (intent in rechazadas) {
            val escenario = ActivityScenario.launch<MainActivity>(intent)
            try {
                compose.onNode(hasText("Enlace no admitido") and hasAnyAncestor(isDialog())).assertIsDisplayed()
                assertEquals(Lifecycle.State.RESUMED, escenario.state)
                assertTrue(actividadReanudada() is MainActivity)
                // El aviso persiste tras una recreación sin repetir el procesamiento.
                escenario.recreate()
                compose.onNode(hasText("Enlace no admitido") and hasAnyAncestor(isDialog())).assertIsDisplayed()
                compose.onNode(hasText("Entendido") and hasAnyAncestor(isDialog())).performClick()
                compose.onAllNodes(isDialog()).assertCountEquals(0)
                compose.onNodeWithTag("pestana_CLIENTES").assertIsSelected()
                compose.onNodeWithText("Seleccionado: $CLIENTE_FICTICIO ($CORREO_FICTICIO)").performScrollTo().assertIsDisplayed()
            } finally {
                escenario.close()
            }
            assertEquals("Sin mutaciones: $intent", antes, grafo.repositorio.estadoComercial())
        }
    }

    private fun enlace(uri: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setClassName(paquete, MainActivity::class.java.name)

    private fun esperarSeccion(destino: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Historial de pedidos")).fetchSemanticsNodes().isNotEmpty() || destino != "PEDIDOS"
        }
        compose.onNodeWithTag("pestana_$destino").assertIsSelected()
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.assertIsDisplayed().performClick().assertIsSelected()
    }
}

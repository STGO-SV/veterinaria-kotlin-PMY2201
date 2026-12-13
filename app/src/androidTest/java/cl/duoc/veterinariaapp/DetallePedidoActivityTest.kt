package cl.duoc.veterinariaapp

import android.app.UiAutomation
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * DetallePedidoActivity sobre almacenamiento Room real (base aislada en disco): navegación explícita,
 * recuperación por identificador, ciclo de vida y acción de compartir (casos A01 a A13 y A20).
 */
@RunWith(AndroidJUnit4::class)
class DetallePedidoActivityTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoConRepositorio()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val instrumentacion = InstrumentationRegistry.getInstrumentation()

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.sembrarPedidos()
    }

    /** A01, A02, A03 y A20. */
    @Test fun abreElDetalleDesdeElHistorialMedianteUnIntentExplicito() {
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            abrirPestana("PEDIDOS")
            compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))
            compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().assertIsDisplayed().performClick()
            val detalle = esperarDetalle()

            val intent = detalle.intent
            assertEquals(DetallePedidoActivity::class.java.name, intent.component?.className)
            assertEquals(contextoAplicacion.packageName, intent.component?.packageName)
            assertNull("Sin acción implícita", intent.action)
            assertNull("Sin URI", intent.data)
            assertEquals(setOf(DetallePedidoActivity.EXTRA_ID_PEDIDO), intent.extras?.keySet())
            assertEquals("PED-001", intent.getStringExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO))
            assertSame(grafo.dependencias, (detalle.application as VeterinariaApplication).dependencias)

            verificarPed001()
            compose.onAllNodes(hasText("Pedido PED-002")).assertCountEquals(0)
        } finally {
            principal.close()
        }
    }

    /** A04 y A05: retorno con el botón superior y con el retroceso del sistema. */
    @Test fun alVolverConservaLaSeccionLaSeleccionYLosDatos() {
        val antes = grafo.repositorio.estadoComercial()
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            compose.onNodeWithText("Seleccionado: $CLIENTE_FICTICIO ($CORREO_FICTICIO)").performScrollTo().assertIsDisplayed()
            abrirPestana("PEDIDOS")
            val instancia = actividadPrincipal(principal)

            compose.onNodeWithText("Abrir pedido PED-002").performScrollTo().performClick()
            esperarDetalle()
            compose.onNodeWithContentDescription("Volver").assertIsDisplayed().performClick()
            esperarPrincipal(instancia)

            compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))

            compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().performClick()
            esperarDetalle()
            pressBack()
            esperarPrincipal(instancia)

            assertEquals(Lifecycle.State.RESUMED, principal.state)
            compose.onNodeWithTag("pestana_PEDIDOS").assertIsSelected()
            compose.onAllNodes(hasText("PED-001")).assertCountEquals(1)
            compose.onAllNodes(hasText("PED-002")).assertCountEquals(1)
            abrirPestana("CARRITO")
            compose.onNodeWithText("Seleccionado: $CLIENTE_FICTICIO ($CORREO_FICTICIO)").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
            assertEquals(antes, grafo.repositorio.estadoComercial())
            assertEquals(CORREO_FICTICIO, grafo.repositorio.clienteSeleccionado()?.correo)
        } finally {
            principal.close()
        }
    }

    /** A06 y A07: recreación y cambio de orientación de DetallePedidoActivity. */
    @Test fun recreacionYRotacionConservanElPedido() {
        val escenario = ActivityScenario.launch<DetallePedidoActivity>(
            DetallePedidoActivity.intencion(contextoAplicacion, "PED-001")
        )
        val automatizacion = instrumentacion.uiAutomation
        try {
            verificarPed001()
            escenario.recreate()
            verificarPed001()

            val inicial = esperarDetalle()
            val orientacion = inicial.resources.configuration.orientation
            val rotacion = if (orientacion == Configuration.ORIENTATION_LANDSCAPE) {
                UiAutomation.ROTATION_FREEZE_0
            } else {
                UiAutomation.ROTATION_FREEZE_90
            }
            assertTrue(automatizacion.setRotation(rotacion))
            compose.waitUntil(timeoutMillis = 10_000) {
                val actual = actividadReanudada()
                actual is DetallePedidoActivity && actual !== inicial &&
                    actual.resources.configuration.orientation != orientacion
            }
            verificarPed001()
            assertEquals("PED-001", esperarDetalle().intent.getStringExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO))
        } finally {
            automatizacion.setRotation(UiAutomation.ROTATION_UNFREEZE)
            escenario.close()
        }
    }

    /** A08: identificador ausente. */
    @Test fun identificadorAusente() = verificarProblema(
        Intent(contextoAplicacion, DetallePedidoActivity::class.java),
        "No se indicó qué pedido mostrar. Vuelve al historial y elige un pedido."
    )

    /** A09: identificadores inválidos, por formato y por tipo. */
    @Test fun identificadorInvalido() {
        val mensaje = "El identificador del pedido no es válido. Vuelve al historial y elige un pedido."
        verificarProblema(DetallePedidoActivity.intencion(contextoAplicacion, "PED-1"), mensaje)
        verificarProblema(DetallePedidoActivity.intencion(contextoAplicacion, "1 OR 1=1"), mensaje)
        verificarProblema(
            Intent(contextoAplicacion, DetallePedidoActivity::class.java).putExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO, 1),
            mensaje
        )
    }

    /** A10: pedido inexistente. */
    @Test fun pedidoInexistente() = verificarProblema(
        DetallePedidoActivity.intencion(contextoAplicacion, "PED-999"),
        "No existe un pedido confirmado con el identificador PED-999."
    )

    /** A11, A12 y A13: Intent implícito de compartir, sin abrir aplicaciones de terceros. */
    @Test fun compartirEmiteElSelectorConElResumenSinDatosPersonales() {
        val antes = grafo.repositorio.estadoComercial()
        val monitor = MonitorDeIntents(Intent.ACTION_CHOOSER)
        instrumentacion.addMonitor(monitor)
        val escenario = ActivityScenario.launch<DetallePedidoActivity>(
            DetallePedidoActivity.intencion(contextoAplicacion, "PED-001")
        )
        try {
            compose.onNodeWithText("Compartir pedido").assertIsDisplayed()
            compose.onNode(hasContentDescription("Compartir el resumen del pedido PED-001 con otra aplicación"))
                .assertIsDisplayed().performClick()
            compose.waitUntil(timeoutMillis = 5_000) { monitor.capturado != null }

            val selector = checkNotNull(monitor.capturado)
            assertEquals(Intent.ACTION_CHOOSER, selector.action)
            assertEquals("Compartir pedido mediante", selector.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString())
            val envio = checkNotNull(IntentCompat.getParcelableExtra(selector, Intent.EXTRA_INTENT, Intent::class.java))
            assertEquals(Intent.ACTION_SEND, envio.action)
            assertEquals("text/plain", envio.type)
            assertNull("Sin aplicación impuesta", envio.component)
            assertNull("Sin paquete impuesto", envio.`package`)
            assertNull("Sin URI de contenido", envio.data)
            assertEquals(0, envio.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            assertEquals("Pedido PED-001 de VeterinariaApp", envio.getStringExtra(Intent.EXTRA_SUBJECT))

            val texto = checkNotNull(envio.getStringExtra(Intent.EXTRA_TEXT))
            assertEquals(resumenCompartidoPedido(checkNotNull(grafo.repositorio.pedido("PED-001"))), texto)
            assertTrue(texto.startsWith("VeterinariaApp - Pedido PED-001\n"))
            for (fragmento in listOf("4 x \$8.000 CLP", "Descuento por cantidad: \$3.200 CLP", "1 x \$2.000 CLP", "Total: \$36.652 CLP")) {
                assertTrue("Debe incluir «$fragmento»", texto.contains(fragmento))
            }
            for (personal in listOf(CLIENTE_FICTICIO, "Ficticio", CORREO_FICTICIO, "@", TELEFONO_FICTICIO, DIRECCION_FICTICIA)) {
                assertFalse("No debe incluir «$personal»", texto.contains(personal))
            }

            assertEquals(Lifecycle.State.RESUMED, escenario.state)
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            instrumentacion.removeMonitor(monitor)
            escenario.close()
        }
    }

    private fun verificarProblema(intent: Intent, mensaje: String) {
        val antes = grafo.repositorio.estadoComercial()
        val escenario = ActivityScenario.launch<DetallePedidoActivity>(intent)
        try {
            compose.onNodeWithText(mensaje).assertIsDisplayed()
            assertEquals("La Activity no se cierra ante la entrada inválida", Lifecycle.State.RESUMED, escenario.state)
            compose.onNodeWithText("Volver al historial").assertIsDisplayed().performClick()
            compose.waitUntil(timeoutMillis = 5_000) { escenario.state == Lifecycle.State.DESTROYED }
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            escenario.close()
        }
    }

    private fun verificarPed001() {
        val lista = compose.onNodeWithTag("detalle_pedido")
        // Fase 5: la tarjeta de estado alarga el detalle; la lista restaurada puede conservar el
        // desplazamiento anterior, por lo que se vuelve al encabezado antes de comprobarlo.
        lista.performScrollToNode(hasText("Pedido PED-001"))
        compose.onNodeWithText("Pedido PED-001").assertIsDisplayed()
        compose.onNodeWithText("Cliente: $CLIENTE_FICTICIO").assertIsDisplayed()
        val esperados = listOf(
            ALIMENTO, "Cantidad: 4 × \$8.000 CLP", "Subtotal neto del artículo: \$32.000 CLP",
            "Descuento por cantidad: \$3.200 CLP",
            PELOTA, "Cantidad: 1 × \$2.000 CLP", "Subtotal neto del artículo: \$2.000 CLP",
            "Subtotal neto: \$34.000 CLP", "Descuento aplicado al pedido: \$3.200 CLP",
            "IVA (19%): \$5.852 CLP", "Total: \$36.652 CLP"
        )
        for (texto in esperados) {
            lista.performScrollToNode(hasText(texto))
            compose.onNodeWithText(texto).assertIsDisplayed()
        }
        compose.onAllNodes(hasTestTag("detalle_linea_2")).assertCountEquals(0)
    }

    private fun esperarDetalle(): DetallePedidoActivity {
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is DetallePedidoActivity }
        return actividadReanudada() as DetallePedidoActivity
    }

    private fun esperarPrincipal(instancia: MainActivity) {
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() === instancia }
        compose.waitUntil(timeoutMillis = 10_000) { !compose.onNodeWithTag("detalle_pedido").isDisplayed() }
    }

    private fun actividadPrincipal(escenario: ActivityScenario<MainActivity>): MainActivity {
        var actividad: MainActivity? = null
        escenario.onActivity { actividad = it }
        return checkNotNull(actividad)
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.assertIsDisplayed().performClick().assertIsSelected()
    }
}

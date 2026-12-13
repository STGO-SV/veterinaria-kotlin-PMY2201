package cl.duoc.veterinariaapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.datos.EstadoPedido
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Fase 7: requisitos de interfaz sobre MainActivity con almacenamiento Room aislado (I01 a I05).
 * La responsividad del historial se comprueba en `NavegacionSemana6Test` (I06).
 */
@RunWith(AndroidJUnit4::class)
class InterfazFase7Test {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoConRepositorio()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.sembrarPedidos()
    }

    private fun conPrincipal(prueba: () -> Unit) {
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            prueba()
        } finally {
            principal.close()
        }
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.assertIsDisplayed().performClick().assertIsSelected()
    }

    private val historial get() = compose.onNode(hasTestTag("panel_principal") and hasScrollToNodeAction())

    /** I01 y I02: logotipo (Image) y descripción visibles; los controles de navegación cambian de sección. */
    @Test fun muestraLaIdentidadYNavegaDesdeLaPantallaPrincipal() = conPrincipal {
        compose.onNode(hasTestTag("logotipo") and hasContentDescription("Logotipo de VeterinariaApp")).assertIsDisplayed()
        compose.onNodeWithTag("descripcion_aplicacion").performScrollTo().assertIsDisplayed()
        abrirPestana("PEDIDOS")
        compose.onNodeWithText("Historial de pedidos").assertIsDisplayed()
        abrirPestana("CARRITO")
        compose.onNodeWithText("Revisar pedido").performScrollTo().assertIsDisplayed()
    }

    /** I03: la cantidad se valida mientras se escribe, con mensajes claros, y el pedido se confirma. */
    @Test fun validaLaCantidadEnTiempoRealYConfirmaElPedido() = conPrincipal {
        val pelota = grafo.repositorio.catalogo().productos.single { it.nombre == PELOTA }
        val disponibles = grafo.repositorio.catalogo().existencias.getValue(pelota)
        abrirPestana("PRODUCTOS")
        abrirPestana("CARRITO")
        val campo = compose.onNodeWithTag("cantidad_$PELOTA").performScrollTo()
        val aplicar = compose.onNodeWithText("Aplicar cantidad")
        val rango = "Ingresa una cantidad de 1 a 100 unidades por artículo."
        for (invalida in listOf("0", "abc", "101")) {
            campo.performTextReplacement(invalida)
            compose.onNodeWithText(rango).performScrollTo().assertIsDisplayed()
        }
        if (disponibles < 100) {
            campo.performTextReplacement((disponibles + 1).toString())
            compose.onNodeWithText("Solo hay $disponibles unidades disponibles.").performScrollTo().assertIsDisplayed()
        }
        campo.performTextReplacement("2")
        compose.onAllNodes(hasText(rango)).fetchSemanticsNodes().let { assertEquals(0, it.size) }
        closeSoftKeyboard()
        aplicar.performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Unidades en el carrito: 2").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Confirmar pedido").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Pedido PED-003 confirmado.").performScrollTo().assertIsDisplayed()
        assertEquals(listOf(2), checkNotNull(grafo.repositorio.pedido("PED-003")).detalle.map { (linea, _) -> linea.cantidad })
    }

    /** I04: el historial (LazyColumn) muestra identificador, cliente y estado, y se actualiza al cambiar el estado. */
    @Test fun elHistorialSeActualizaYOcultaLasAccionesDeLosPedidosTerminales() = conPrincipal {
        abrirPestana("PEDIDOS")
        historial.performScrollToNode(hasTestTag("gestionar_pedido_PED-002"))
        compose.onNodeWithTag("gestionar_pedido_PED-002").assertIsDisplayed()
        historial.performScrollToNode(hasText("PED-002"))
        compose.onAllNodes(hasText("Cliente: $CLIENTE_FICTICIO")).onFirst().assertIsDisplayed()

        grafo.repositorio.cambiarEstadoPedido("PED-002", EstadoPedido.CANCELADO)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasTestTag("sin_acciones_PED-002")).fetchSemanticsNodes().isNotEmpty()
        }
        historial.performScrollToNode(hasTestTag("sin_acciones_PED-002"))
        compose.onNodeWithText("Estado: Cancelado").assertIsDisplayed()
        compose.onNodeWithText("Estado final: el pedido no admite más cambios.").assertIsDisplayed()
        compose.onAllNodes(hasTestTag("gestionar_pedido_PED-002")).fetchSemanticsNodes().let { assertEquals(0, it.size) }
        compose.onNodeWithTag("abrir_pedido_PED-002").assertIsDisplayed()
    }

    /** I05: el acceso a actualizar o cancelar abre el detalle del pedido, donde están las transiciones. */
    @Test fun elAccesoAActualizarOCancelarAbreElDetalle() = conPrincipal {
        abrirPestana("PEDIDOS")
        historial.performScrollToNode(hasTestTag("gestionar_pedido_PED-001"))
        compose.onNodeWithTag("gestionar_pedido_PED-001").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is DetallePedidoActivity }
        assertEquals("PED-001", (actividadReanudada() as DetallePedidoActivity).intent.getStringExtra(DetallePedidoActivity.EXTRA_ID_PEDIDO))
        compose.onNode(hasTestTag("detalle_pedido") and hasScrollToNodeAction()).performScrollToNode(hasTestTag("detalle_cancelar"))
        compose.onNodeWithTag("detalle_avanzar").assertIsDisplayed()
        compose.onNodeWithTag("detalle_cancelar").assertIsDisplayed()
    }
}

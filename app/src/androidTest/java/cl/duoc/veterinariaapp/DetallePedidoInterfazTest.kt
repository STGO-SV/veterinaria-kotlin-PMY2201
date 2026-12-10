package cl.duoc.veterinariaapp

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.DarkMode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DetalleLineaPedido
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Presentación de la pantalla de detalle en configuraciones forzadas (casos A18 y A19) y de sus
 * estados de carga y error. Los datos se construyen en memoria: estas pruebas verifican la interfaz,
 * no el almacenamiento, que cubre [DetallePedidoActivityTest].
 */
@RunWith(AndroidJUnit4::class)
class DetallePedidoInterfazTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    /** Pedido con doce líneas para comprobar el desplazamiento diferido. */
    private val pedido: Pedido = run {
        val detalle = (1..12).map { indice ->
            val producto = Producto("Producto ficticio de nombre extenso número $indice", 1_000L * indice, CategoriaProducto.OTROS)
            DetalleLineaPedido(LineaPedido(producto, 1), ImportesLinea(1_000L * indice, false, 0))
        }
        Pedido.restaurar(
            "PED-012",
            Cliente("Cliente Ficticio Interfaz", null, "interfaz@example.cl", null),
            detalle,
            LocalDate.of(2026, 12, 10),
            Importes(78_000, 0, 14_820, 92_820)
        )
    }

    private fun mostrar(configuracion: DeviceConfigurationOverride, estado: EstadoDetallePedido = EstadoDetallePedido.Cargado(pedido)) {
        compose.setContent {
            DeviceConfigurationOverride(configuracion) {
                TemaClinica {
                    PantallaDetallePedido(estado, remember { SnackbarHostState() }, volver = {}, reintentar = {}, compartir = {})
                }
            }
        }
    }

    private fun recorrerContenido() {
        val lista = compose.onNodeWithTag("detalle_pedido")
        val textos = listOf(
            "Pedido PED-012", "Compartir pedido",
            "Producto ficticio de nombre extenso número 1", "Producto ficticio de nombre extenso número 12",
            "Subtotal neto: \$78.000 CLP", "IVA (19%): \$14.820 CLP", "Total: \$92.820 CLP"
        )
        val area = lista.getBoundsInRoot()
        for (texto in textos) {
            lista.performScrollToNode(hasText(texto))
            val nodo = compose.onNodeWithText(texto).assertIsDisplayed().getBoundsInRoot()
            assertTrue("«$texto» no debe exceder el ancho", nodo.left >= area.left && nodo.right <= area.right)
        }
        compose.onNodeWithContentDescription("Volver").assertIsDisplayed()
    }

    /**
     * Ancho del encabezado y margen izquierdo, como fracción del área de la lista. Son independientes
     * de la escala que aplica ForcedSize cuando el tamaño forzado supera la pantalla del dispositivo.
     */
    private fun proporciones(): Pair<Float, Float> {
        compose.onNodeWithTag("detalle_pedido").performScrollToNode(hasText("Pedido PED-012"))
        val area = compose.onNodeWithTag("detalle_pedido").getBoundsInRoot()
        val encabezado = compose.onNodeWithTag("detalle_encabezado").getBoundsInRoot()
        val total = (area.right - area.left).value
        return (encabezado.right - encabezado.left).value / total to (encabezado.left - area.left).value / total
    }

    /** A18: ventana estrecha. */
    @Test fun ventanaEstrecha() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)))
        recorrerContenido()
        // Márgenes de 16 dp: el encabezado ocupa 288 de 320 dp.
        val (ancho, _) = proporciones()
        assertEquals(288f / 320f, ancho, 0.01f)
    }

    /** A18: ventana amplia; el contenido se limita a 640 dp y se centra. */
    @Test fun ventanaAmpliaLimitaYCentraElContenido() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(1200.dp, 800.dp)))
        recorrerContenido()
        // 640 de 1200 dp, centrado: 280 dp a cada lado.
        val (ancho, margen) = proporciones()
        assertEquals(640f / 1200f, ancho, 0.01f)
        assertEquals(280f / 1200f, margen, 0.01f)
    }

    /** A19: orientación horizontal de teléfono (poca altura) con tema oscuro. */
    @Test fun horizontalConTemaOscuro() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(800.dp, 360.dp)) then DeviceConfigurationOverride.DarkMode(true))
        recorrerContenido()
    }

    /** A19: fuente ampliada al 200 % en ventana estrecha. */
    @Test fun fuenteAmpliada() {
        mostrar(
            DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f)
        )
        recorrerContenido()
    }

    @Test fun estadosDeCargaYError() {
        mostrar(DeviceConfigurationOverride.FontScale(1.5f), EstadoDetallePedido.Cargando)
        compose.onNodeWithText("Cargando el pedido…").assertIsDisplayed()
    }

    @Test fun estadoDeErrorOfreceReintentarYVolver() {
        mostrar(DeviceConfigurationOverride.FontScale(1f), EstadoDetallePedido.Error("PED-001"))
        compose.onNodeWithText("No se pudo leer el pedido PED-001. No se realizaron cambios; intenta nuevamente.").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertIsDisplayed()
        compose.onNodeWithText("Volver al historial").assertIsDisplayed()
    }
}

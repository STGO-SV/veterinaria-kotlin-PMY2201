package cl.duoc.veterinariaapp

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.DarkMode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * Presentación de la agenda en distintas configuraciones (casos A27 a A30): ventana estrecha y amplia,
 * orientación horizontal, tema oscuro y fuente ampliada. Se compone [PantallaAgenda] con un estado
 * fijo; el almacenamiento lo cubre [AgendaActivityTest].
 */
@RunWith(AndroidJUnit4::class)
class AgendaInterfazTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val ahora = LocalDate.now(ZONA_CLINICA).atTime(9, 0).atZone(ZONA_CLINICA).toInstant()
    private val cliente = Cliente("Cliente Ficticio Interfaz Agenda", null, "interfaz.agenda@example.cl", null)

    private val citas: List<Cita> = listOf(
        Cita(1, cliente, "Mascota con un nombre ficticio extenso", "Control anual con revisión dental completa",
            ahora.plus(Duration.ofHours(2)), DuracionCita.MIN_45, EstadoCita.PROGRAMADA, "Observación ficticia de prueba"),
        Cita(2, cliente, "Toby", "Vacunación", ahora.minus(Duration.ofMinutes(30)), DuracionCita.MIN_30, EstadoCita.PROGRAMADA),
        Cita(3, cliente, "Kira", "Curación", ahora.minus(Duration.ofDays(1)), DuracionCita.MIN_15, EstadoCita.CANCELADA),
        Cita(4, cliente, "Nala", "Desparasitación", ahora.minus(Duration.ofDays(2)), DuracionCita.MIN_60, EstadoCita.ATENDIDA)
    )

    private val listado = EstadoAgenda(fase = FaseAgenda.LISTA, citas = citas, clientes = listOf(cliente), ahora = ahora)

    private fun mostrar(configuracion: DeviceConfigurationOverride, estado: EstadoAgenda = listado) {
        compose.setContent {
            DeviceConfigurationOverride(configuracion) {
                TemaClinica { Box(Modifier.fillMaxSize().testTag("ventana")) { PantallaAgenda(estado, AccionesAgenda()) } }
            }
        }
    }

    /** Recorre el listado: cada elemento queda visible, dentro del ancho y con objetivos táctiles de 48 dp. */
    private fun recorrerListado() {
        val lista = compose.onNodeWithTag("agenda_listado")
        val area = lista.getBoundsInRoot()
        val etiquetas = listOf("agenda_nueva", "agenda_filtro_CANCELADAS", "grupo_PROXIMAS", "cita_1", "reprogramar_1",
            "cancelar_1", "grupo_PENDIENTES", "atender_2", "grupo_HISTORIAL", "cita_3", "cita_4")
        for (etiqueta in etiquetas) {
            lista.performScrollToNode(hasTestTag(etiqueta))
            val nodo = compose.onNodeWithTag(etiqueta).assertIsDisplayed().getBoundsInRoot()
            assertTrue("«$etiqueta» no debe exceder el ancho", nodo.left >= area.left && nodo.right <= area.right)
            if (!etiqueta.startsWith("grupo_") && !etiqueta.startsWith("cita_")) {
                assertTrue("«$etiqueta» mide al menos 48 dp de alto", (nodo.bottom - nodo.top).value >= 47.5f)
            }
        }
        // El estado se informa con texto, además del color.
        lista.performScrollToNode(hasText("Estado: Cancelada"))
        compose.onNodeWithText("Estado: Cancelada").assertIsDisplayed()
    }

    /** A27: ventana estrecha; el listado ocupa todo el ancho. */
    @Test fun ventanaEstrecha() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)))
        recorrerListado()
        assertEquals(1f, proporciones().first, 0.01f)
    }

    /** A27: ventana amplia; el listado se limita a 680 dp y se centra. */
    @Test fun ventanaAmpliaLimitaYCentraElListado() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(1200.dp, 800.dp)))
        recorrerListado()
        val (ancho, margen) = proporciones()
        assertEquals(680f / 1200f, ancho, 0.01f)
        assertEquals(260f / 1200f, margen, 0.01f)
    }

    /** Ancho y margen izquierdo del listado como fracción de la ventana, independientes de la escala de ForcedSize. */
    private fun proporciones(): Pair<Float, Float> {
        val ventana = compose.onNodeWithTag("ventana").getBoundsInRoot()
        val lista = compose.onNodeWithTag("agenda_listado").getBoundsInRoot()
        val total = (ventana.right - ventana.left).value
        return (lista.right - lista.left).value / total to (lista.left - ventana.left).value / total
    }

    /** A28: orientación horizontal de teléfono con tema oscuro. */
    @Test fun horizontalConTemaOscuro() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(800.dp, 360.dp)) then DeviceConfigurationOverride.DarkMode(true))
        recorrerListado()
    }

    /** A29: fuente ampliada al 200 % en ventana estrecha. */
    @Test fun fuenteAmpliada() {
        mostrar(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f))
        recorrerListado()
    }

    /** A30: formulario con errores asociados a sus campos, fuente ampliada y altura reducida. */
    @Test fun formularioConFuenteAmpliadaYPocaAltura() {
        val formulario = FormularioCita(mascota = " ", fecha = LocalDate.now(ZONA_CLINICA), hora = LocalTime.of(8, 0), intentado = true)
        mostrar(
            DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 360.dp)) then DeviceConfigurationOverride.FontScale(1.5f),
            listado.copy(formulario = formulario)
        )
        compose.onNode(hasText("Registrar cita") and isHeading()).assertIsDisplayed()
        for (texto in listOf(
            "Elige un cliente registrado.",
            "Ingresa el nombre de la mascota (hasta 40 caracteres, con al menos una letra).",
            "Ingresa el motivo de la consulta (de 3 a 120 caracteres, con al menos una letra).",
            "La fecha y hora de inicio deben ser posteriores al momento actual."
        )) {
            compose.onNodeWithText(texto).performScrollTo().assertIsDisplayed()
        }
        val guardar = compose.onNodeWithTag("agenda_guardar").performScrollTo().assertIsDisplayed().getBoundsInRoot()
        assertTrue((guardar.bottom - guardar.top).value >= 47.5f)
        compose.onNodeWithTag("duracion_60").performScrollTo().assertIsDisplayed()
    }

    @Test fun estadoDeCarga() {
        mostrar(DeviceConfigurationOverride.FontScale(1f), EstadoAgenda(fase = FaseAgenda.CARGANDO))
        compose.onNodeWithText("Cargando la agenda…").assertIsDisplayed()
    }

    @Test fun estadoDeErrorOfreceReintentar() {
        mostrar(DeviceConfigurationOverride.FontScale(1f), EstadoAgenda(fase = FaseAgenda.ERROR))
        compose.onNodeWithText("No se pudo leer la agenda. No se realizaron cambios.").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertIsDisplayed()
    }
}

package cl.duoc.veterinariaapp

import android.content.ComponentName
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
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
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * AgendaActivity sobre Room real (base aislada en disco) con un reloj controlable fijado hoy a las
 * 08:00 de Santiago: el selector de fecha propone hoy y las horas posteriores son futuras para la
 * agenda, sin depender de una fecha absoluta (casos A21 a A26).
 */
@RunWith(AndroidJUnit4::class)
class AgendaActivityTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoAgenda()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val hoy: LocalDate = LocalDate.now(ZONA_CLINICA)

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.reloj.instante = hoy.atTime(8, 0).atZone(ZONA_CLINICA).toInstant()
    }

    private fun aLas(hora: Int, minuto: Int = 0) = hoy.atTime(hora, minuto).atZone(ZONA_CLINICA).toInstant()

    private fun registrarDirecto(mascota: String, hora: Int, minuto: Int = 0, duracion: DuracionCita = DuracionCita.MIN_30) =
        grafo.repositorio.registrarCita(
            SolicitudCita(grafo.repositorio.clientesRegistrados().first(), mascota, "Control anual", aLas(hora, minuto), duracion)
        )

    /** A21 y A26: apertura con Intent explícito, componente no exportado y regreso sin pérdida de estado. */
    @Test fun abreLaAgendaDesdeMainActivityYRegresaConElEstadoComercialIntacto() {
        grafo.sembrarClientes()
        val repo = grafo.repositorio
        val cliente = repo.seleccionarCliente(repo.clientesRegistrados()[1])
        repo.agregarAlCarrito(repo.catalogo().productos.first(), 2)
        val antes = repo.estadoComercial()

        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            val inicial = esperar<MainActivity>()
            abrirAgendaDesdeMain()
            val agenda = esperar<AgendaActivity>()
            assertEquals(ComponentName(contextoAplicacion, AgendaActivity::class.java), agenda.intent.component)
            assertNull(agenda.intent.action)
            assertNull(agenda.intent.data)
            assertTrue("Sin extras", agenda.intent.extras?.isEmpty ?: true)
            assertSame(grafo.dependencias, (agenda.application as VeterinariaApplication).dependencias)
            assertFalse("AgendaActivity no se exporta", contextoAplicacion.packageManager
                .getActivityInfo(ComponentName(contextoAplicacion, AgendaActivity::class.java), 0).exported)

            compose.onNodeWithText("Agenda veterinaria").assertIsDisplayed()
            compose.onNodeWithTag("agenda_vacia").assertIsDisplayed()
            compose.onNodeWithText("Todavía no hay citas registradas.").assertIsDisplayed()

            compose.onNodeWithTag("agenda_volver").performClick()
            val vuelta = esperar<MainActivity>()
            assertSame("Se conserva la instancia de MainActivity", inicial, vuelta)
            compose.onNodeWithTag("pestana_AGENDA").assertIsSelected()
            assertEquals(antes, repo.estadoComercial())
            assertEquals(cliente, repo.clienteSeleccionado())
        } finally {
            principal.close()
        }
    }

    /** A22: sin clientes, la agenda informa la condición y lleva a la sección Clientes. */
    @Test fun sinClientesOfreceIrALaSeccionClientes() {
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            abrirAgendaDesdeMain()
            esperar<AgendaActivity>()
            compose.onNodeWithTag("agenda_sin_clientes").assertIsDisplayed()
            compose.onAllNodes(hasTestTag("agenda_nueva")).assertCountEquals(0)
            compose.onNodeWithText("Ir a Clientes").performClick()
            esperar<MainActivity>()
            compose.onNodeWithTag("pestana_CLIENTES").assertIsSelected()
            compose.onNodeWithText("Guardar cliente").performScrollTo().assertIsDisplayed()
        } finally {
            principal.close()
        }
    }

    /** A23: registro con selectores de cliente, fecha y hora, validación reactiva y rechazo de un horario ocupado. */
    @Test fun registraUnaCitaYRechazaUnHorarioIncompatible() {
        grafo.sembrarClientes()
        val antes = grafo.repositorio.estadoComercial()
        val agenda = ActivityScenario.launch(AgendaActivity::class.java)
        try {
            nuevaCita()
            compose.onNode(hasText("Registrar cita") and isHeading()).assertIsDisplayed()
            // Validación reactiva: guardar sin datos muestra los errores y no registra nada.
            guardar()
            compose.onNodeWithText("Elige un cliente registrado.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Ingresa el nombre de la mascota (hasta 40 caracteres, con al menos una letra).").assertExists()
            compose.onNodeWithText("Elige la hora de inicio.").assertExists()
            assertTrue(grafo.repositorio.citas().isEmpty())

            elegirCliente(CLIENTE_AGENDA_2, CORREO_AGENDA_2)
            compose.onNodeWithText("Elige un cliente registrado.").assertDoesNotExist()
            escribir("campo_mascota", "Luna")
            escribir("campo_motivo", "Control anual")
            elegirFechaPropuesta()
            elegirHora(11, 30)
            compose.onNodeWithTag("elegir_hora_valor").assertTextoIgual("11:30")
            compose.onNodeWithText("Horario disponible.").performScrollTo().assertIsDisplayed()
            guardar()

            compose.onNodeWithText("Cita de Luna registrada.").assertIsDisplayed()
            val cita = grafo.repositorio.citas().single()
            assertEquals(aLas(11, 30), cita.inicio)
            assertEquals(CORREO_AGENDA_2, cita.cliente.correo)
            tarjeta(cita.id)
            compose.onNodeWithText("Estado: Programada").assertIsDisplayed()
            compose.onNodeWithText("Horario: 11:30 a 12:00 (30 min)").assertIsDisplayed()
            compose.onNodeWithText("Cliente: $CLIENTE_AGENDA_2").assertIsDisplayed()

            // Horario incompatible: 11:45 con 30 minutos se superpone con 11:30–12:00.
            nuevaCita()
            elegirCliente(CLIENTE_AGENDA, CORREO_AGENDA)
            escribir("campo_mascota", "Milo")
            escribir("campo_motivo", "Vacunación")
            elegirFechaPropuesta()
            elegirHora(11, 45)
            compose.onNodeWithText("El horario se superpone con otra cita programada. Elige otra hora o duración.")
                .performScrollTo().assertIsDisplayed()
            guardar()
            compose.onNodeWithText("El horario se superpone con la cita programada de Luna. No se realizaron cambios; el formulario se conserva.")
                .assertIsDisplayed()
            compose.onNodeWithTag("campo_mascota").assert(hasText("Milo"))
            assertEquals(1, grafo.repositorio.citas().size)
            // Ajustar la duración y la hora resuelve el conflicto sin reingresar los datos.
            elegirHora(12, 0)
            compose.onNodeWithTag("duracion_15").performScrollTo().performClick()
            guardar()
            compose.onNodeWithText("Cita de Milo registrada.").assertIsDisplayed()
            assertEquals(listOf("Luna", "Milo"), grafo.repositorio.citas().map { it.mascota })
            assertEquals("Sin cambios comerciales", antes, grafo.repositorio.estadoComercial())
        } finally {
            agenda.close()
        }
    }

    /** A24: reprogramación, cancelación y atención con confirmación; filtros e historial. */
    @Test fun reprogramaCancelaYAtiendeConConfirmacionYFiltra() {
        grafo.sembrarClientes()
        val atender = registrarDirecto("Toby", 10)
        val cancelar = registrarDirecto("Kira", 12)
        val antes = grafo.repositorio.estadoComercial()
        val agenda = ActivityScenario.launch(AgendaActivity::class.java)
        try {
            tarjeta(cancelar.id)
            compose.onNodeWithTag("reprogramar_${cancelar.id}").performScrollTo().performClick()
            compose.onNode(hasText("Reprogramar cita") and isHeading()).assertIsDisplayed()
            elegirHora(14, 0)
            compose.onNodeWithTag("duracion_60").performScrollTo().performClick()
            guardar()
            compose.onNodeWithText("Cita de Kira reprogramada.").assertIsDisplayed()
            assertEquals(aLas(14), grafo.repositorio.cita(cancelar.id)?.inicio)
            assertEquals(DuracionCita.MIN_60, grafo.repositorio.cita(cancelar.id)?.duracion)

            // La atención no se ofrece antes de la hora de inicio.
            tarjeta(atender.id)
            compose.onAllNodes(hasTestTag("atender_${atender.id}")).assertCountEquals(0)
            grafo.reloj.adelantar(Duration.ofHours(2))  // 10:00: la cita de Toby ya comenzó

            compose.onNodeWithTag("cancelar_${cancelar.id}").performScrollTo().performClick()
            compose.onNodeWithText("¿Cancelar la cita?").assertIsDisplayed()
            compose.onNodeWithText("Volver").performClick()
            assertEquals(EstadoCita.PROGRAMADA, grafo.repositorio.cita(cancelar.id)?.estado)
            compose.onNodeWithTag("cancelar_${cancelar.id}").performScrollTo().performClick()
            compose.onNodeWithTag("confirmar_accion").performClick()
            compose.onNodeWithText("Cita de Kira cancelada.").assertIsDisplayed()
            assertEquals(EstadoCita.CANCELADA, grafo.repositorio.cita(cancelar.id)?.estado)

            tarjeta(atender.id)
            compose.onNodeWithTag("atender_${atender.id}").performScrollTo().performClick()
            compose.onNodeWithText("¿Marcar la cita como atendida?").assertIsDisplayed()
            compose.onNodeWithTag("confirmar_accion").performClick()
            compose.onNodeWithText("Cita de Toby registrada como atendida.").assertIsDisplayed()
            assertEquals(EstadoCita.ATENDIDA, grafo.repositorio.cita(atender.id)?.estado)

            // Historial: las citas terminales siguen visibles y sin acciones.
            compose.onNodeWithTag("agenda_filtro_ATENDIDAS").performScrollTo().performClick()
            tarjeta(atender.id)
            compose.onNodeWithText("Estado: Atendida").assertIsDisplayed()
            compose.onAllNodes(hasTestTag("cita_${cancelar.id}")).assertCountEquals(0)
            compose.onAllNodes(hasTestTag("reprogramar_${atender.id}")).assertCountEquals(0)
            compose.onNodeWithTag("agenda_filtro_CANCELADAS").performScrollTo().performClick()
            tarjeta(cancelar.id)
            compose.onNodeWithText("Estado: Cancelada").assertIsDisplayed()
            compose.onNodeWithTag("agenda_filtro_PROGRAMADAS").performScrollTo().performClick()
            compose.onNodeWithText("No hay citas con el filtro seleccionado.").assertIsDisplayed()
            compose.onNodeWithTag("agenda_filtro_TODAS").performScrollTo().performClick()
            compose.onNodeWithTag("agenda_listado").performScrollToNode(hasTestTag("grupo_HISTORIAL"))
            compose.onNodeWithText("Historial (2)").assertIsDisplayed()
            assertEquals(antes, grafo.repositorio.estadoComercial())
        } finally {
            agenda.close()
        }
    }

    /** A25: recreación (filtro y borrador) y recuperación desde Room tras reiniciar el grafo. */
    @Test fun conservaElEstadoAlRecrearYRecuperaLasCitasDesdeRoom() {
        grafo.sembrarClientes()
        val cita = registrarDirecto("Nala", 15, 15, DuracionCita.MIN_45)
        val agenda = ActivityScenario.launch(AgendaActivity::class.java)
        try {
            compose.onNodeWithTag("agenda_filtro_PROGRAMADAS").performScrollTo().performClick()
            nuevaCita()
            escribir("campo_mascota", "Borrador")
            closeSoftKeyboard()
            agenda.recreate()
            compose.onNodeWithTag("campo_mascota").assert(hasText("Borrador"))
            compose.onNodeWithTag("agenda_volver").performClick()
            compose.onNodeWithTag("agenda_filtro_PROGRAMADAS").performScrollTo().assertIsSelected()
            tarjeta(cita.id)
        } finally {
            agenda.close()
        }

        grafo.reiniciarGrafo()
        val reabierta = ActivityScenario.launch(AgendaActivity::class.java)
        try {
            tarjeta(cita.id)
            compose.onNodeWithText("Horario: 15:15 a 16:00 (45 min)").assertIsDisplayed()
            compose.onNodeWithText("Estado: Programada").assertIsDisplayed()
        } finally {
            reabierta.close()
        }
    }

    private fun abrirAgendaDesdeMain() {
        val pestana = compose.onNodeWithTag("pestana_AGENDA")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.performClick().assertIsSelected()
        compose.onNodeWithTag("abrir_agenda").performScrollTo().performClick()
    }

    private inline fun <reified T> esperar(): T {
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is T }
        return actividadReanudada() as T
    }

    /** La acción «Nueva cita» está en la cabecera del listado diferido: se desplaza hasta ella antes de tocarla. */
    private fun nuevaCita() {
        compose.onNodeWithTag("agenda_listado").performScrollToNode(hasTestTag("agenda_nueva"))
        compose.onNodeWithTag("agenda_nueva").performClick()
    }

    private fun guardar() = compose.onNodeWithTag("agenda_guardar").performScrollTo().performClick()

    /**
     * Escribe en un campo y cierra el teclado. Con `adjustResize`, el teclado aparece de forma
     * asíncrona y reduce la ventana; cerrarlo evita que oculte un elemento después de desplazarse a él.
     */
    private fun escribir(etiqueta: String, texto: String) {
        compose.onNodeWithTag(etiqueta).performScrollTo().performTextReplacement(texto)
        closeSoftKeyboard()
        compose.waitForIdle()
    }

    private fun elegirCliente(nombre: String, correo: String) {
        compose.onNodeWithTag("campo_cliente").performScrollTo().performClick()
        compose.onNode(hasText("$nombre ($correo)") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithTag("campo_cliente").assert(hasText("$nombre ($correo)"))
    }

    /** Abre el selector de fecha y acepta la fecha propuesta (hoy según el reloj de la agenda). */
    private fun elegirFechaPropuesta() {
        compose.onNodeWithTag("elegir_fecha").performScrollTo().performClick()
        compose.onNodeWithTag("fecha_aceptar").performClick()
        compose.onNodeWithTag("elegir_fecha_valor").assertTextoIgual(hoy.format(formatoFechaCita))
    }

    /** Abre el selector de hora, cambia al ingreso con teclado y confirma [hora]:[minuto]. */
    private fun elegirHora(hora: Int, minuto: Int) {
        compose.onNodeWithTag("elegir_hora").performScrollTo().performClick()
        compose.onNodeWithTag("hora_modo").performClick()
        val campos = compose.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        campos[0].performTextReplacement("%02d".format(hora))
        campos[1].performTextReplacement("%02d".format(minuto))
        compose.onNodeWithTag("hora_aceptar").performClick()
        compose.onNodeWithTag("elegir_hora_valor").assertTextoIgual(LocalTime.of(hora, minuto).format(formatoHoraCita))
    }

    private fun tarjeta(id: Long) {
        compose.onNodeWithTag("agenda_listado").performScrollToNode(hasTestTag("cita_$id"))
        compose.onNodeWithTag("cita_$id").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertTextoIgual(texto: String) = assert(hasText(texto))
}

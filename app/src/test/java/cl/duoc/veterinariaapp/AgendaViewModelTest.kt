package cl.duoc.veterinariaapp

import androidx.lifecycle.SavedStateHandle
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.FiltroCitas
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioAgenda
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Reloj controlable de las pruebas de presentación. */
internal class RelojDePrueba(var instante: Instant) : Clock() {
    override fun getZone(): ZoneId = ZONA_CLINICA
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = instante
}

/**
 * Presentación de la agenda ([AgendaViewModel], casos U19 a U26). Las corrutinas se ejecutan sin
 * confinar para que cada operación termine antes de la aserción siguiente; el reloj es controlable.
 */
class AgendaViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val reloj = RelojDePrueba(Instant.parse("2031-05-12T13:00:00Z"))
    private val clinica = ClinicaVeterinaria(reloj = reloj)

    init {
        clinica.registrarCliente("Cliente Uno", null, "uno@example.cl", null)
        clinica.registrarCliente("Cliente Dos", null, "dos@example.cl", null)
    }

    @After fun cerrar() = scope.cancel()

    private fun modelo(repositorio: RepositorioAgenda = clinica, guardado: SavedStateHandle = SavedStateHandle()) =
        AgendaViewModel(repositorio, guardado, reloj, scope, Dispatchers.Unconfined, pulso = null)

    /** Fecha y hora locales a [minutos] del "ahora" de prueba. */
    private fun AgendaViewModel.programarEn(minutos: Long) {
        val local = reloj.instante.plus(Duration.ofMinutes(minutos)).atZone(ZONA_CLINICA)
        elegirFecha(local.toLocalDate())
        elegirHora(local.toLocalTime())
    }

    private fun AgendaViewModel.completar(mascota: String = "Luna", minutos: Long = 120) {
        nuevaCita()
        elegirCliente(clinica.clientesRegistrados()[1])
        editarMascota(mascota)
        editarMotivo("Control anual")
        programarEn(minutos)
    }

    /** U19: validación reactiva; los errores se muestran al editar o al intentar guardar. */
    @Test fun validaElFormularioDeFormaReactiva() {
        val agenda = modelo()
        assertEquals(FaseAgenda.LISTA, agenda.estado.value.fase)
        agenda.nuevaCita()
        val inicial = agenda.estado.value
        assertNotNull(inicial.formulario)
        assertEquals(setOf(CampoCita.CLIENTE, CampoCita.MASCOTA, CampoCita.MOTIVO, CampoCita.HORA), inicial.errores.keys)
        assertTrue("Sin errores visibles antes de editar", inicial.erroresVisibles.isEmpty())

        agenda.editarMascota("  ")
        assertEquals(mapOf(CampoCita.MASCOTA to R.string.agenda_error_mascota), agenda.estado.value.erroresVisibles)
        agenda.editarMascota("Luna")
        assertTrue(agenda.estado.value.erroresVisibles.isEmpty())

        agenda.programarEn(-30)
        assertEquals(R.string.agenda_error_pasada, agenda.estado.value.erroresVisibles[CampoCita.HORA])

        agenda.guardar()
        val intentado = agenda.estado.value
        assertEquals(setOf(CampoCita.CLIENTE, CampoCita.MOTIVO, CampoCita.HORA), intentado.erroresVisibles.keys)
        assertNotNull("El formulario sigue abierto", intentado.formulario)
        assertTrue("No se registró nada", clinica.citas().isEmpty())
    }

    /** U20: registro válido; la agenda no altera el cliente seleccionado para compras. */
    @Test fun registraSinModificarLaSeleccionComercial() {
        val compras = clinica.seleccionarCliente(clinica.clientesRegistrados()[0])
        val agenda = modelo()
        agenda.nuevaCita()
        assertEquals("El cliente de compras es el valor inicial", compras, agenda.estado.value.clienteFormulario)
        agenda.completar()
        assertEquals(Disponibilidad.DISPONIBLE, agenda.estado.value.disponibilidad)
        agenda.guardar()

        val estado = agenda.estado.value
        assertNull(estado.formulario)
        assertEquals(AvisoAgenda(R.string.agenda_cita_registrada, argumento = "Luna"), estado.aviso)
        val cita = estado.citas.single()
        assertEquals("dos@example.cl", cita.cliente.correo)
        assertEquals(EstadoCita.PROGRAMADA, cita.estado)
        assertEquals(compras, clinica.clienteSeleccionado())
    }

    /** U21: un conflicto surgido entre la edición y la confirmación conserva el formulario. */
    @Test fun conservaElFormularioAnteUnConflictoDeDisponibilidad() {
        val agenda = modelo()
        agenda.completar(mascota = "Milo", minutos = 180)
        agenda.editarObservaciones("Viene en ayunas")
        assertEquals(Disponibilidad.DISPONIBLE, agenda.estado.value.disponibilidad)
        val borrador = agenda.estado.value.formulario

        // Otro componente ocupa el horario antes de confirmar.
        val ocupante = clinica.registrarCita(
            SolicitudCita(clinica.clientesRegistrados()[0], "Kira", "Vacuna", reloj.instante.plus(Duration.ofMinutes(170)))
        )
        assertEquals(Disponibilidad.OCUPADO, agenda.estado.value.disponibilidad)
        agenda.guardar()
        val estado = agenda.estado.value
        assertEquals(AvisoAgenda(R.string.agenda_rechazo_solapamiento, error = true, argumento = "Kira"), estado.aviso)
        assertEquals(borrador?.copy(intentado = true), estado.formulario)
        assertEquals(listOf(ocupante.id), clinica.citas().map(Cita::id))
        assertEquals(false, estado.operando)

        agenda.elegirDuracion(DuracionCita.MIN_15)
        agenda.programarEn(240)
        agenda.guardar()
        assertNull(agenda.estado.value.formulario)
        assertEquals(2, clinica.citas().size)
    }

    /** U22: cancelar y atender exigen confirmación explícita. */
    @Test fun cancelarYAtenderRequierenConfirmacion() {
        val cita = clinica.registrarCita(SolicitudCita(clinica.clientesRegistrados()[0], "Toby", "Control", reloj.instante.plus(Duration.ofMinutes(30))))
        val agenda = modelo()
        agenda.confirmar()
        assertEquals("Sin confirmación pendiente no ocurre nada", EstadoCita.PROGRAMADA, clinica.cita(cita.id)?.estado)

        agenda.solicitarCancelacion(cita)
        assertEquals(ConfirmacionCita.Cancelar(cita), agenda.estado.value.confirmacion)
        assertEquals(EstadoCita.PROGRAMADA, clinica.cita(cita.id)?.estado)
        agenda.descartarConfirmacion()
        assertNull(agenda.estado.value.confirmacion)
        assertEquals(EstadoCita.PROGRAMADA, clinica.cita(cita.id)?.estado)

        agenda.solicitarAtencion(cita)
        agenda.confirmar()
        assertEquals(AvisoAgenda(R.string.agenda_rechazo_anticipada, error = true), agenda.estado.value.aviso)
        assertEquals(EstadoCita.PROGRAMADA, clinica.cita(cita.id)?.estado)

        reloj.instante = reloj.instante.plus(Duration.ofMinutes(30))
        agenda.solicitarAtencion(cita)
        agenda.confirmar()
        assertEquals(EstadoCita.ATENDIDA, agenda.estado.value.citas.single().estado)
        assertEquals(AvisoAgenda(R.string.agenda_cita_atendida, argumento = "Toby"), agenda.estado.value.aviso)
    }

    /** U23: la reprogramación parte de los datos actuales y conserva el identificador. */
    @Test fun reprogramaDesdeElFormulario() {
        val cita = clinica.registrarCita(SolicitudCita(clinica.clientesRegistrados()[0], "Nina", "Control", reloj.instante.plus(Duration.ofMinutes(60))))
        val agenda = modelo()
        agenda.reprogramar(cita)
        val formulario = checkNotNull(agenda.estado.value.formulario)
        assertEquals(ModoFormulario.Reprogramar(cita.id), formulario.modo)
        assertEquals(cita.inicio.atZone(ZONA_CLINICA).toLocalTime(), formulario.hora)
        assertTrue("En reprogramación no se validan los datos no editables", agenda.estado.value.errores.isEmpty())
        assertEquals("El mismo intervalo no choca consigo mismo", Disponibilidad.DISPONIBLE, agenda.estado.value.disponibilidad)
        agenda.programarEn(300)
        agenda.elegirDuracion(DuracionCita.MIN_60)
        agenda.guardar()
        val reprogramada = agenda.estado.value.citas.single()
        assertEquals(cita.id, reprogramada.id)
        assertEquals(DuracionCita.MIN_60, reprogramada.duracion)
        assertEquals(reloj.instante.plus(Duration.ofMinutes(300)), reprogramada.inicio)
        assertEquals(listOf(cita.mascota, cita.motivo, cita.cliente), listOf(reprogramada.mascota, reprogramada.motivo, reprogramada.cliente))
    }

    /** U24: el filtro y el borrador se restauran desde el estado guardado. */
    @Test fun restauraElFiltroYElBorradorDesdeElEstadoGuardado() {
        val guardado = SavedStateHandle()
        val primero = modelo(guardado = guardado)
        primero.filtrar(FiltroCitas.CANCELADAS)
        primero.completar(mascota = "Borrador")
        primero.elegirDuracion(DuracionCita.MIN_45)
        val borrador = primero.estado.value.formulario

        val restaurado = modelo(guardado = guardado)
        assertEquals(FiltroCitas.CANCELADAS, restaurado.estado.value.filtro)
        assertEquals(borrador, restaurado.estado.value.formulario)
        restaurado.cerrarFormulario()
        assertNull(modelo(guardado = guardado).estado.value.formulario)
        assertTrue("El borrador no se guarda en la base", clinica.citas().isEmpty())
    }

    /** U25: una hora local inexistente por el cambio de horario se informa en el campo Hora. */
    @Test fun informaHorasLocalesInexistentes() {
        val salto = generateSequence(ZONA_CLINICA.rules.nextTransition(reloj.instante)) { ZONA_CLINICA.rules.nextTransition(it.instant) }
            .first { it.isGap }
        reloj.instante = salto.instant.minus(Duration.ofDays(2))
        val agenda = modelo()
        agenda.nuevaCita()
        val inexistente = salto.dateTimeBefore.plusMinutes(15)
        agenda.elegirFecha(inexistente.toLocalDate())
        agenda.elegirHora(inexistente.toLocalTime())
        assertEquals(R.string.agenda_error_hora_inexistente, agenda.estado.value.erroresVisibles[CampoCita.HORA])
        assertNull(agenda.estado.value.disponibilidad)
    }

    /** U26: error de lectura y reintento. */
    @Test fun informaElErrorDeLecturaYPermiteReintentar() {
        var fallar = true
        val repositorio = object : RepositorioAgenda by clinica {
            override fun citas(): List<Cita> = if (fallar) throw IllegalStateException("Fallo simulado") else clinica.citas()
        }
        val agenda = modelo(repositorio)
        assertEquals(FaseAgenda.ERROR, agenda.estado.value.fase)
        fallar = false
        agenda.reintentar()
        assertEquals(FaseAgenda.LISTA, agenda.estado.value.fase)
        assertEquals(2, agenda.estado.value.clientes.size)
    }
}

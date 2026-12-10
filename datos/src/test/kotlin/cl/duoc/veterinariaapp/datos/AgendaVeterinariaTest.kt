package cl.duoc.veterinariaapp.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Reloj controlable: las pruebas fijan y adelantan "ahora" sin depender de la fecha real. */
internal class RelojAjustable(var instante: Instant) : Clock() {
    override fun getZone(): ZoneId = ZONA_CLINICA
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = instante
    fun adelantar(duracion: Duration) {
        instante = instante.plus(duracion)
    }
}

/**
 * Reglas de la agenda (casos G01 a G16, G19 a G21, G23 y G26) sobre la implementación de referencia
 * en memoria. Las mismas reglas se verifican sobre Room en las pruebas instrumentadas.
 */
class AgendaVeterinariaTest {
    // Instante de referencia arbitrario: las reglas solo dependen de la diferencia con el reloj.
    private val reloj = RelojAjustable(Instant.parse("2031-03-10T12:00:00Z"))
    private val agenda = ClinicaVeterinaria(emptyMap(), reloj = reloj)
    private val cliente: Cliente

    init {
        check(agenda.registrarCliente("Cliente Agenda", "912345678", "agenda@example.cl", null))
        cliente = agenda.clientesRegistrados().single()
    }

    /** Instante a [minutos] del "ahora" del reloj de prueba. */
    private fun en(minutos: Long): Instant = reloj.instante.plus(Duration.ofMinutes(minutos))

    private fun solicitud(
        inicio: Instant = en(60),
        duracion: DuracionCita = DuracionCita.MIN_30,
        mascota: String = "Luna",
        motivo: String = "Control anual",
        observaciones: String? = null,
        para: Cliente = cliente
    ) = SolicitudCita(para, mascota, motivo, inicio, duracion, observaciones)

    private fun rechazo(motivo: MotivoRechazoCita, accion: () -> Unit) {
        val error = assertThrows(RechazoCita::class.java) { accion() }
        assertEquals(motivo, error.motivo)
    }

    /** G01: registro válido, normalización y estado inicial PROGRAMADA. */
    @Test fun registraUnaCitaValidaComoProgramada() {
        val revision = agenda.revision.value
        val cita = agenda.registrarCita(solicitud(mascota = "  Luna   Gris ", motivo = " Control\tanual ", observaciones = "  "))
        assertEquals(1L, cita.id)
        assertEquals(cliente, cita.cliente)
        assertEquals("Luna Gris", cita.mascota)
        assertEquals("Control anual", cita.motivo)
        assertNull(cita.observaciones)
        assertEquals(DuracionCita.MIN_30, cita.duracion)
        assertEquals(en(90), cita.fin)
        assertEquals(EstadoCita.PROGRAMADA, cita.estado)
        assertEquals(listOf(cita), agenda.citas())
        assertEquals(cita, agenda.cita(1))
        assertEquals(revision + 1, agenda.revision.value)
        assertEquals(DuracionCita.MIN_30, SolicitudCita(cliente, "Luna", "Control", en(5)).duracion)
    }

    /** G02: un cliente no registrado no puede tener citas. */
    @Test fun rechazaUnClienteInexistente() {
        val desconocido = Cliente("Otra Persona", null, "otra@example.cl", null)
        rechazo(MotivoRechazoCita.CLIENTE_INEXISTENTE) { agenda.registrarCita(solicitud(para = desconocido)) }
        assertTrue(agenda.citas().isEmpty())
    }

    /** G03 y G04: nombre de mascota y motivo inválidos; las observaciones demasiado largas también. */
    @Test fun rechazaMascotaMotivoYObservacionesInvalidos() {
        for (mascota in listOf("", "   ", "1234", "x".repeat(41), "Lu\u0000na")) {
            rechazo(MotivoRechazoCita.MASCOTA_INVALIDA) { agenda.registrarCita(solicitud(mascota = mascota)) }
        }
        for (motivo in listOf("", "ab", "  .. ", "m".repeat(121), "Con\u0007trol")) {
            rechazo(MotivoRechazoCita.MOTIVO_INVALIDO) { agenda.registrarCita(solicitud(motivo = motivo)) }
        }
        rechazo(MotivoRechazoCita.OBSERVACIONES_INVALIDAS) { agenda.registrarCita(solicitud(observaciones = "o".repeat(501))) }
        assertTrue(agenda.citas().isEmpty())
        assertEquals("Ñandú 2", mascotaValida("Ñandú 2"))
        assertEquals("x".repeat(40), mascotaValida("x".repeat(40)))
        assertEquals(ObservacionesCita("Línea 1\nLínea 2"), observacionesValidas(" Línea 1\nLínea 2 "))
    }

    /** G05: el inicio debe ser estrictamente posterior a "ahora". */
    @Test fun rechazaFechasPasadasOActuales() {
        rechazo(MotivoRechazoCita.FECHA_PASADA) { agenda.registrarCita(solicitud(inicio = en(-1))) }
        rechazo(MotivoRechazoCita.FECHA_PASADA) { agenda.registrarCita(solicitud(inicio = en(0))) }
        assertEquals(EstadoCita.PROGRAMADA, agenda.registrarCita(solicitud(inicio = en(1))).estado)
    }

    /** G06: solo se admiten 15, 30, 45 y 60 minutos. */
    @Test fun admiteSoloLasDuracionesAutorizadas() {
        assertEquals(listOf(15, 30, 45, 60), DuracionCita.entries.map { it.minutos })
        assertEquals(DuracionCita.MIN_30, DuracionCita.PREDETERMINADA)
        for (minutos in listOf(0, -15, 10, 20, 90, 120)) {
            assertNull(DuracionCita.desdeMinutos(minutos))
            rechazo(MotivoRechazoCita.DURACION_INVALIDA) { duracionValida(minutos) }
        }
        assertEquals(DuracionCita.MIN_45, duracionValida(45))
    }

    /** G07 y G08: intervalos semiabiertos `[inicio, fin)`. */
    @Test fun rechazaSolapamientosYAceptaIntervalosConsecutivos() {
        val base = agenda.registrarCita(solicitud(inicio = en(60)))  // minutos 60 a 90
        // Minutos desde "ahora" y duración de cada solicitud incompatible con 60–90.
        for ((minutos, duracion) in listOf(
            75L to DuracionCita.MIN_30,  // empieza dentro
            45L to DuracionCita.MIN_60,  // la contiene
            60L to DuracionCita.MIN_15,  // contenida, mismo inicio
            50L to DuracionCita.MIN_15   // termina dentro
        )) {
            val error = assertThrows(RechazoCita::class.java) {
                agenda.registrarCita(solicitud(inicio = en(minutos), duracion = duracion, mascota = "Otra"))
            }
            assertEquals(MotivoRechazoCita.SOLAPAMIENTO, error.motivo)
            assertEquals(base.id, error.conflicto?.id)
        }
        assertFalse(agenda.disponible(en(75), DuracionCita.MIN_30))
        val despues = agenda.registrarCita(solicitud(inicio = en(90), mascota = "Siguiente"))  // 90 a 120: comparte el límite
        val antes = agenda.registrarCita(solicitud(inicio = en(30), mascota = "Anterior"))     // 30 a 60: comparte el límite
        assertEquals(listOf(antes, base, despues), agenda.citas())
        assertTrue(agenda.disponible(en(120), DuracionCita.MIN_60))
    }

    /** G09 y G10: la reprogramación conserva identificador, estado y demás datos. */
    @Test fun reprogramaConservandoLosDatosYSinConflictoConsigoMisma() {
        val cita = agenda.registrarCita(solicitud(inicio = en(60), observaciones = "Trae carnet"))
        val revision = agenda.revision.value
        assertEquals(cita, agenda.reprogramarCita(cita.id, cita.inicio, cita.duracion))
        assertEquals("Mismo intervalo: sin cambios efectivos", revision, agenda.revision.value)

        val solapadaConsigo = agenda.reprogramarCita(cita.id, en(75), DuracionCita.MIN_60)
        assertEquals(cita.id, solapadaConsigo.id)
        assertEquals(EstadoCita.PROGRAMADA, solapadaConsigo.estado)
        assertEquals(listOf(cita.cliente, cita.mascota, cita.motivo, cita.observaciones),
            listOf(solapadaConsigo.cliente, solapadaConsigo.mascota, solapadaConsigo.motivo, solapadaConsigo.observaciones))
        assertEquals(en(75), solapadaConsigo.inicio)
        assertEquals(DuracionCita.MIN_60, solapadaConsigo.duracion)
        assertEquals(listOf(solapadaConsigo), agenda.citas())
        assertEquals(revision + 1, agenda.revision.value)
        rechazo(MotivoRechazoCita.FECHA_PASADA) { agenda.reprogramarCita(cita.id, en(-5), DuracionCita.MIN_30) }
        rechazo(MotivoRechazoCita.CITA_INEXISTENTE) { agenda.reprogramarCita(99, en(500), DuracionCita.MIN_30) }
    }

    /** G11: una reprogramación incompatible se rechaza sin modificaciones parciales. */
    @Test fun rechazaUnaReprogramacionIncompatible() {
        val primera = agenda.registrarCita(solicitud(inicio = en(60)))
        val segunda = agenda.registrarCita(solicitud(inicio = en(120), mascota = "Milo"))
        val revision = agenda.revision.value
        val error = assertThrows(RechazoCita::class.java) { agenda.reprogramarCita(segunda.id, en(70), DuracionCita.MIN_45) }
        assertEquals(MotivoRechazoCita.SOLAPAMIENTO, error.motivo)
        assertEquals(primera.id, error.conflicto?.id)
        assertEquals(segunda, agenda.cita(segunda.id))
        assertEquals(revision, agenda.revision.value)
    }

    /** G12 y G13: la cancelación conserva la cita y libera su intervalo. */
    @Test fun cancelaYLiberaElIntervalo() {
        val cita = agenda.registrarCita(solicitud(inicio = en(60)))
        val cancelada = agenda.cancelarCita(cita.id)
        assertEquals(EstadoCita.CANCELADA, cancelada.estado)
        assertEquals(cancelada, agenda.cita(cita.id))
        assertTrue(agenda.disponible(en(60), DuracionCita.MIN_30))
        val nueva = agenda.registrarCita(solicitud(inicio = en(60), mascota = "Reemplazo"))
        assertEquals(listOf(cancelada, nueva).map { it.id }.toSet(), agenda.citas().map { it.id }.toSet())
    }

    /** G14 y G15: la atención exige una acción explícita y que la hora de inicio haya llegado. */
    @Test fun atiendeSoloDesdeLaHoraDeInicio() {
        val cita = agenda.registrarCita(solicitud(inicio = en(30)))
        rechazo(MotivoRechazoCita.ATENCION_ANTICIPADA) { agenda.atenderCita(cita.id) }
        reloj.adelantar(Duration.ofMinutes(29))
        rechazo(MotivoRechazoCita.ATENCION_ANTICIPADA) { agenda.atenderCita(cita.id) }
        reloj.adelantar(Duration.ofHours(5))
        // El paso del tiempo no cambia el estado por sí solo.
        assertEquals(EstadoCita.PROGRAMADA, agenda.cita(cita.id)?.estado)
        assertEquals(EstadoCita.ATENDIDA, agenda.atenderCita(cita.id).estado)
        assertEquals(EstadoCita.ATENDIDA, agenda.cita(cita.id)?.estado)
        assertTrue("Una cita atendida no ocupa el intervalo", agenda.disponible(cita.inicio.plus(Duration.ofDays(1)), DuracionCita.MIN_30))
    }

    /** G16: las citas atendidas y canceladas son terminales. */
    @Test fun rechazaTransicionesDesdeEstadosTerminales() {
        val atendida = agenda.registrarCita(solicitud(inicio = en(10)))
        val cancelada = agenda.registrarCita(solicitud(inicio = en(100), mascota = "Kira"))
        reloj.adelantar(Duration.ofMinutes(10))
        agenda.atenderCita(atendida.id)
        agenda.cancelarCita(cancelada.id)
        val revision = agenda.revision.value
        val antes = agenda.citas()
        for (id in listOf(atendida.id, cancelada.id)) {
            rechazo(MotivoRechazoCita.ESTADO_NO_PERMITIDO) { agenda.atenderCita(id) }
            rechazo(MotivoRechazoCita.ESTADO_NO_PERMITIDO) { agenda.cancelarCita(id) }
            rechazo(MotivoRechazoCita.ESTADO_NO_PERMITIDO) { agenda.reprogramarCita(id, en(500), DuracionCita.MIN_30) }
        }
        assertEquals(antes, agenda.citas())
        assertEquals(revision, agenda.revision.value)
    }

    /** G19: registros concurrentes incompatibles; solo uno se confirma. */
    @Test fun registrosConcurrentesIncompatiblesProducenUnaSolaCita() {
        val hilos = 8
        val barrera = CyclicBarrier(hilos)
        val ejecutor = Executors.newFixedThreadPool(hilos)
        try {
            val resultados = (0 until hilos).map { indice ->
                ejecutor.submit(Callable {
                    barrera.await()
                    runCatching { agenda.registrarCita(solicitud(inicio = en(60L + indice), mascota = "Mascota $indice")) }
                })
            }.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, resultados.count { it.isSuccess })
            assertTrue(resultados.filter { it.isFailure }.all { (it.exceptionOrNull() as RechazoCita).motivo == MotivoRechazoCita.SOLAPAMIENTO })
            assertEquals(1, agenda.citas().size)
        } finally {
            ejecutor.shutdownNow()
        }
    }

    /** G20: reprogramaciones concurrentes hacia el mismo horario; solo una se confirma. */
    @Test fun reprogramacionesConcurrentesNoProducenSolapamientos() {
        val citas = (0 until 6).map { agenda.registrarCita(solicitud(inicio = en(200L + it * 60), mascota = "M$it")) }
        val barrera = CyclicBarrier(citas.size)
        val ejecutor = Executors.newFixedThreadPool(citas.size)
        try {
            val resultados = citas.map { cita ->
                ejecutor.submit(Callable {
                    barrera.await()
                    runCatching { agenda.reprogramarCita(cita.id, en(60), DuracionCita.MIN_45) }
                })
            }.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, resultados.count { it.isSuccess })
            val programadas = agenda.citas().filter { it.estado == EstadoCita.PROGRAMADA }
            for (a in programadas) for (b in programadas) {
                if (a.id < b.id) assertFalse("$a y $b se solapan", a.seSolapaCon(b.inicio, b.fin))
            }
        } finally {
            ejecutor.shutdownNow()
        }
    }

    /** G21: filtros y orden (próximas, pendientes de registrar e historial). */
    @Test fun ordenaYFiltraLasCitas() {
        val tarde = agenda.registrarCita(solicitud(inicio = en(300), mascota = "Tarde"))
        val pronto = agenda.registrarCita(solicitud(inicio = en(40), mascota = "Pronto"))
        val vencida = agenda.registrarCita(solicitud(inicio = en(16), duracion = DuracionCita.MIN_15, mascota = "Vencida"))
        val atendida = agenda.registrarCita(solicitud(inicio = en(1), duracion = DuracionCita.MIN_15, mascota = "Atendida"))
        val cancelada = agenda.registrarCita(solicitud(inicio = en(100), mascota = "Cancelada"))
        agenda.cancelarCita(cancelada.id)
        reloj.adelantar(Duration.ofMinutes(20))
        agenda.atenderCita(atendida.id)
        val ahora = reloj.instant()
        val todas = agenda.citas()

        val grupos = clasificarCitas(todas, FiltroCitas.TODAS, ahora)
        assertEquals(listOf(GrupoCitas.PROXIMAS, GrupoCitas.PENDIENTES, GrupoCitas.HISTORIAL), grupos.map { it.first })
        assertEquals(listOf(pronto.id, tarde.id), grupos[0].second.map { it.id })
        assertEquals("La cita vencida sigue visible y programada", listOf(vencida.id), grupos[1].second.map { it.id })
        assertEquals("Historial: la más reciente primero", listOf(cancelada.id, atendida.id), grupos[2].second.map { it.id })

        assertEquals(listOf(pronto.id, tarde.id, vencida.id),
            clasificarCitas(todas, FiltroCitas.PROGRAMADAS, ahora).flatMap { it.second }.map { it.id })
        assertEquals(listOf(atendida.id), clasificarCitas(todas, FiltroCitas.ATENDIDAS, ahora).flatMap { it.second }.map { it.id })
        assertEquals(listOf(cancelada.id), clasificarCitas(todas, FiltroCitas.CANCELADAS, ahora).flatMap { it.second }.map { it.id })
        assertTrue(clasificarCitas(emptyList(), FiltroCitas.TODAS, ahora).isEmpty())
        assertEquals(listOf(pronto.id, tarde.id), agenda.programadasDesde(ahora).map { it.id })
        assertEquals(todas.sortedWith(compareBy({ it.inicio }, { it.id })), todas)
    }

    /** G23: la revisión cambia solo tras mutaciones confirmadas. */
    @Test fun publicaRevisionSoloTrasCambiosConfirmados() {
        var revision = agenda.revision.value
        val cita = agenda.registrarCita(solicitud())
        assertEquals(++revision, agenda.revision.value)
        runCatching { agenda.registrarCita(solicitud(mascota = "Choque")) }
        runCatching { agenda.registrarCita(solicitud(inicio = en(-10))) }
        assertEquals(revision, agenda.revision.value)
        agenda.cancelarCita(cita.id)
        assertEquals(++revision, agenda.revision.value)
    }

    /** G26: horas locales inexistentes o ambiguas por los cambios de horario de America/Santiago. */
    @Test fun informaHorasLocalesInexistentesYAmbiguas() {
        val reglas = ZONA_CLINICA.rules
        assertFalse("La zona tiene reglas variables, no un desplazamiento fijo", reglas.isFixedOffset)
        // Se buscan las transiciones a partir del reloj de prueba, sin fechas absolutas.
        var instante = reloj.instante
        var salto: java.time.zone.ZoneOffsetTransition? = null
        var retroceso: java.time.zone.ZoneOffsetTransition? = null
        while (salto == null || retroceso == null) {
            val transicion = checkNotNull(reglas.nextTransition(instante))
            if (transicion.isGap) salto = salto ?: transicion else retroceso = retroceso ?: transicion
            instante = transicion.instant
        }
        val inexistente = salto.dateTimeBefore.plusMinutes(30)
        assertEquals(HoraLocal.Inexistente, resolverHoraLocal(inexistente.toLocalDate(), inexistente.toLocalTime()))
        rechazo(MotivoRechazoCita.HORA_LOCAL_INEXISTENTE) { inicioLocal(inexistente.toLocalDate(), inexistente.toLocalTime()) }

        val ambigua = retroceso.dateTimeAfter.plusMinutes(30)
        assertEquals(HoraLocal.Ambigua, resolverHoraLocal(ambigua.toLocalDate(), ambigua.toLocalTime()))
        rechazo(MotivoRechazoCita.HORA_LOCAL_AMBIGUA) { inicioLocal(ambigua.toLocalDate(), ambigua.toLocalTime()) }

        // Una hora ordinaria se convierte con el desplazamiento vigente ese día.
        val ordinaria = salto.dateTimeAfter.plusDays(2)
        val valida = resolverHoraLocal(ordinaria.toLocalDate(), ordinaria.toLocalTime()) as HoraLocal.Valida
        assertEquals(ordinaria.atZone(ZONA_CLINICA).toInstant(), valida.instante)

        // Una cita que cruza el cambio de hora ocupa su duración real: 30 minutos.
        reloj.instante = salto.instant.minus(Duration.ofDays(1))
        val cruce = agenda.registrarCita(solicitud(inicio = salto.instant.minus(Duration.ofMinutes(15))))
        assertEquals(Duration.ofMinutes(30), Duration.between(cruce.inicio, cruce.fin))
        assertTrue(agenda.disponible(cruce.fin, DuracionCita.MIN_15))
    }
}

package cl.duoc.veterinariaapp

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.FiltroCitas
import cl.duoc.veterinariaapp.datos.GrupoCitas
import cl.duoc.veterinariaapp.datos.HoraLocal
import cl.duoc.veterinariaapp.datos.MotivoRechazoCita
import cl.duoc.veterinariaapp.datos.RechazoCita
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import cl.duoc.veterinariaapp.datos.clasificarCitas
import cl.duoc.veterinariaapp.datos.inicioFuturo
import cl.duoc.veterinariaapp.datos.mascotaValida
import cl.duoc.veterinariaapp.datos.motivoValido
import cl.duoc.veterinariaapp.datos.observacionesValidas
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioAgenda
import cl.duoc.veterinariaapp.datos.resolverHoraLocal
import cl.duoc.veterinariaapp.utilidades.claveIdentidad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Fase de la lectura del listado de citas. */
internal enum class FaseAgenda { CARGANDO, LISTA, ERROR }

/** Formulario abierto: registro de una cita nueva o reprogramación de una existente. */
internal sealed interface ModoFormulario {
    data object Nueva : ModoFormulario
    data class Reprogramar(val idCita: Long) : ModoFormulario
}

/** Campos del formulario que pueden mostrar un error asociado. */
internal enum class CampoCita { CLIENTE, MASCOTA, MOTIVO, FECHA, HORA, OBSERVACIONES }

/**
 * Borrador del formulario. Es estado transitorio de la pantalla: se conserva en el [SavedStateHandle]
 * del ViewModel (recreación de la Activity y finalización del proceso), pero no se guarda en la base.
 * [clienteClave] identifica al cliente por su nombre y correo normalizados.
 */
internal data class FormularioCita(
    val modo: ModoFormulario = ModoFormulario.Nueva,
    val clienteClave: String? = null,
    val mascota: String = "",
    val motivo: String = "",
    val fecha: LocalDate? = null,
    val hora: LocalTime? = null,
    val duracion: DuracionCita = DuracionCita.PREDETERMINADA,
    val observaciones: String = "",
    /** Se activa al intentar guardar: muestra también los errores de los campos aún no editados. */
    val intentado: Boolean = false,
    val editados: Set<CampoCita> = emptySet()
)

/** Disponibilidad informativa del horario elegido, consultada mientras se edita. */
internal enum class Disponibilidad { VERIFICANDO, DISPONIBLE, OCUPADO }

/** Acción irreversible pendiente de confirmación. */
internal sealed interface ConfirmacionCita {
    val cita: Cita
    data class Atender(override val cita: Cita) : ConfirmacionCita
    data class Cancelar(override val cita: Cita) : ConfirmacionCita
}

/** Mensaje del resultado de una operación; [error] distingue rechazos de confirmaciones. */
internal data class AvisoAgenda(@param:StringRes val recurso: Int, val error: Boolean = false, val argumento: String? = null)

internal data class EstadoAgenda(
    val fase: FaseAgenda = FaseAgenda.CARGANDO,
    val citas: List<Cita> = emptyList(),
    val clientes: List<Cliente> = emptyList(),
    val filtro: FiltroCitas = FiltroCitas.TODAS,
    val ahora: Instant = Instant.EPOCH,
    val formulario: FormularioCita? = null,
    val disponibilidad: Disponibilidad? = null,
    val operando: Boolean = false,
    val confirmacion: ConfirmacionCita? = null,
    val aviso: AvisoAgenda? = null
) {
    /** Listado agrupado según [filtro]: próximas, pendientes de registrar e historial. */
    val grupos: List<Pair<GrupoCitas, List<Cita>>> get() = clasificarCitas(citas, filtro, ahora)

    val clienteFormulario: Cliente? get() = formulario?.clienteClave?.let { clave -> clientes.firstOrNull { it.clave() == clave } }

    /** Errores de campo del formulario abierto, calculados con las reglas de dominio. */
    val errores: Map<CampoCita, Int> get() = formulario?.let { erroresFormulario(it, clienteFormulario, ahora) }.orEmpty()

    /** Errores que se muestran: los de campos editados o todos tras intentar guardar. */
    val erroresVisibles: Map<CampoCita, Int>
        get() {
            val actual = formulario ?: return emptyMap()
            return errores.filterKeys { actual.intentado || it in actual.editados }
        }
}

internal fun Cliente.clave(): String = claveIdentidad(nombre) + "\u0000" + claveIdentidad(correo)

/** Errores de campo del formulario. La disponibilidad no es un error de campo: se informa aparte. */
internal fun erroresFormulario(formulario: FormularioCita, cliente: Cliente?, ahora: Instant): Map<CampoCita, Int> {
    val errores = linkedMapOf<CampoCita, Int>()
    if (formulario.modo == ModoFormulario.Nueva) {
        if (cliente == null) errores[CampoCita.CLIENTE] = R.string.agenda_error_cliente
        if (mascotaValida(formulario.mascota) == null) errores[CampoCita.MASCOTA] = R.string.agenda_error_mascota
        if (motivoValido(formulario.motivo) == null) errores[CampoCita.MOTIVO] = R.string.agenda_error_motivo
        if (observacionesValidas(formulario.observaciones) == null) {
            errores[CampoCita.OBSERVACIONES] = R.string.agenda_error_observaciones
        }
    }
    val fecha = formulario.fecha
    val hora = formulario.hora
    if (fecha == null) errores[CampoCita.FECHA] = R.string.agenda_error_fecha
    if (hora == null) {
        errores[CampoCita.HORA] = R.string.agenda_error_hora
    } else if (fecha != null) {
        when (val local = resolverHoraLocal(fecha, hora)) {
            HoraLocal.Inexistente -> errores[CampoCita.HORA] = R.string.agenda_error_hora_inexistente
            HoraLocal.Ambigua -> errores[CampoCita.HORA] = R.string.agenda_error_hora_ambigua
            is HoraLocal.Valida -> if (!inicioFuturo(local.instante, ahora)) errores[CampoCita.HORA] = R.string.agenda_error_pasada
        }
    }
    return errores
}

/** Instante de inicio del formulario si fecha y hora corresponden a un único instante. */
private fun FormularioCita.inicio(): Instant? {
    val fecha = fecha ?: return null
    val hora = hora ?: return null
    return (resolverHoraLocal(fecha, hora) as? HoraLocal.Valida)?.instante
}

/**
 * ViewModel de [AgendaActivity].
 *
 * - Lee la agenda y los clientes del repositorio compartido en [almacenamiento] y vuelve a leerlos
 *   cada vez que cambia la revisión, que solo avanza después de confirmar una mutación.
 * - Las mutaciones se serializan con [operaciones]; mientras una está en curso se ignoran nuevas
 *   solicitudes ([EstadoAgenda.operando]). Los rechazos del dominio se informan sin cerrar el
 *   formulario, de modo que su contenido se conserva.
 * - El filtro y el borrador del formulario se guardan en [estadoGuardado].
 * - [reloj] determina "ahora" para la validación y para clasificar las citas; [pulso] (milisegundos)
 *   actualiza ese instante periódicamente mientras el ViewModel existe. Ninguna cita cambia de
 *   estado por el paso del tiempo.
 * - El cliente seleccionado para compras solo se usa como valor inicial del formulario y nunca se
 *   modifica desde la agenda.
 */
internal class AgendaViewModel(
    private val repositorio: RepositorioAgenda,
    private val estadoGuardado: SavedStateHandle,
    private val reloj: Clock = Clock.system(ZONA_CLINICA),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val almacenamiento: CoroutineDispatcher = Dispatchers.IO,
    pulso: Long? = 30_000L
) : ViewModel(scope) {
    private val mutableEstado = MutableStateFlow(
        EstadoAgenda(
            filtro = estadoGuardado.get<String>(CLAVE_FILTRO)?.let { nombre -> FiltroCitas.entries.firstOrNull { it.name == nombre } }
                ?: FiltroCitas.TODAS,
            ahora = reloj.instant(),
            formulario = restaurarFormulario(estadoGuardado)
        )
    )
    val estado = mutableEstado.asStateFlow()
    private val operaciones = Mutex()
    private var verificacion: Job? = null

    init {
        viewModelScope.launch {
            repositorio.revision.collect { leer() }
        }
        if (pulso != null) {
            viewModelScope.launch {
                while (true) {
                    delay(pulso)
                    mutableEstado.update { it.copy(ahora = reloj.instant()) }
                }
            }
        }
    }

    fun reintentar() {
        viewModelScope.launch { leer() }
    }

    fun filtrar(filtro: FiltroCitas) {
        estadoGuardado[CLAVE_FILTRO] = filtro.name
        mutableEstado.update { it.copy(filtro = filtro) }
    }

    /**
     * Abre el formulario de registro. El cliente inicial es el seleccionado para compras, si existe;
     * elegir otro en la agenda no altera esa selección.
     */
    fun nuevaCita() {
        if (estado.value.formulario != null) return
        viewModelScope.launch {
            val seleccionado = try {
                withContext(almacenamiento) { repositorio.clienteSeleccionado() }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                null
            }
            editar { FormularioCita(clienteClave = seleccionado?.clave(), fecha = LocalDate.now(reloj.withZone(ZONA_CLINICA))) }
        }
    }

    /** Abre la reprogramación de [cita] con su fecha, hora y duración actuales. */
    fun reprogramar(cita: Cita) {
        if (estado.value.operando) return
        val local = cita.inicio.atZone(ZONA_CLINICA)
        editar {
            FormularioCita(
                modo = ModoFormulario.Reprogramar(cita.id),
                clienteClave = cita.cliente.clave(),
                mascota = cita.mascota,
                motivo = cita.motivo,
                fecha = local.toLocalDate(),
                hora = local.toLocalTime().withSecond(0).withNano(0),
                duracion = cita.duracion,
                observaciones = cita.observaciones.orEmpty()
            )
        }
        verificarDisponibilidad()
    }

    fun cerrarFormulario() {
        verificacion?.cancel()
        estadoGuardado.remove<Boolean>(PREFIJO)
        mutableEstado.update { it.copy(formulario = null, disponibilidad = null) }
    }

    fun elegirCliente(cliente: Cliente) = cambiar(CampoCita.CLIENTE) { it.copy(clienteClave = cliente.clave()) }
    fun editarMascota(texto: String) = cambiar(CampoCita.MASCOTA) { it.copy(mascota = texto.take(LIMITE_ENTRADA)) }
    fun editarMotivo(texto: String) = cambiar(CampoCita.MOTIVO) { it.copy(motivo = texto.take(LIMITE_ENTRADA * 3)) }
    fun editarObservaciones(texto: String) =
        cambiar(CampoCita.OBSERVACIONES) { it.copy(observaciones = texto.take(LIMITE_ENTRADA * 13)) }
    fun elegirFecha(fecha: LocalDate) = cambiar(CampoCita.FECHA) { it.copy(fecha = fecha) }
    fun elegirHora(hora: LocalTime) = cambiar(CampoCita.HORA) { it.copy(hora = hora.withSecond(0).withNano(0)) }
    fun elegirDuracion(duracion: DuracionCita) = cambiar(null) { it.copy(duracion = duracion) }

    /**
     * Registra o reprograma según el modo del formulario. Si hay errores de campo no consulta el
     * repositorio; si el repositorio rechaza la operación (por ejemplo, porque otra cita ocupó el
     * horario entretanto) el formulario queda abierto con su contenido.
     */
    fun guardar() {
        val actual = estado.value
        val formulario = actual.formulario ?: return
        if (actual.operando) return
        val conIntento = formulario.copy(intentado = true)
        editar { conIntento }
        val vigente = estado.value
        if (vigente.errores.isNotEmpty()) return
        val inicio = checkNotNull(conIntento.inicio())
        when (val modo = conIntento.modo) {
            ModoFormulario.Nueva -> {
                val cliente = checkNotNull(vigente.clienteFormulario)
                operar(cerrar = true) {
                    val cita = repositorio.registrarCita(
                        SolicitudCita(cliente, conIntento.mascota, conIntento.motivo, inicio, conIntento.duracion, conIntento.observaciones)
                    )
                    AvisoAgenda(R.string.agenda_cita_registrada, argumento = cita.mascota)
                }
            }
            is ModoFormulario.Reprogramar -> operar(cerrar = true) {
                val cita = repositorio.reprogramarCita(modo.idCita, inicio, conIntento.duracion)
                AvisoAgenda(R.string.agenda_cita_reprogramada, argumento = cita.mascota)
            }
        }
    }

    fun solicitarAtencion(cita: Cita) {
        if (!estado.value.operando) mutableEstado.update { it.copy(confirmacion = ConfirmacionCita.Atender(cita)) }
    }

    fun solicitarCancelacion(cita: Cita) {
        if (!estado.value.operando) mutableEstado.update { it.copy(confirmacion = ConfirmacionCita.Cancelar(cita)) }
    }

    fun descartarConfirmacion() = mutableEstado.update { it.copy(confirmacion = null) }

    /** Ejecuta la acción confirmada por el usuario. Sin confirmación previa no hace nada. */
    fun confirmar() {
        val pendiente = estado.value.confirmacion ?: return
        mutableEstado.update { it.copy(confirmacion = null) }
        when (pendiente) {
            is ConfirmacionCita.Atender -> operar(cerrar = false) {
                AvisoAgenda(R.string.agenda_cita_atendida, argumento = repositorio.atenderCita(pendiente.cita.id).mascota)
            }
            is ConfirmacionCita.Cancelar -> operar(cerrar = false) {
                AvisoAgenda(R.string.agenda_cita_cancelada, argumento = repositorio.cancelarCita(pendiente.cita.id).mascota)
            }
        }
    }

    fun limpiarAviso() = mutableEstado.update { it.copy(aviso = null) }

    private fun operar(cerrar: Boolean, accion: () -> AvisoAgenda) {
        mutableEstado.update { it.copy(operando = true, aviso = null) }
        viewModelScope.launch {
            try {
                operaciones.withLock {
                    val aviso = withContext(almacenamiento) {
                        try {
                            accion()
                        } catch (rechazo: RechazoCita) {
                            avisoRechazo(rechazo)
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (_: Exception) {
                            AvisoAgenda(R.string.agenda_error_almacenamiento, error = true)
                        }
                    }
                    if (cerrar && !aviso.error) cerrarFormulario()
                    mutableEstado.update { it.copy(aviso = aviso, ahora = reloj.instant()) }
                    // La revisión ya publicada provoca otra lectura; esta asegura el listado aunque la operación no cambiara datos.
                    leer()
                    if (aviso.error) verificarDisponibilidad()
                }
            } finally {
                mutableEstado.update { it.copy(operando = false) }
            }
        }
    }

    private suspend fun leer() {
        try {
            val (citas, clientes) = withContext(almacenamiento) { repositorio.citas() to repositorio.clientesRegistrados() }
            mutableEstado.update { it.copy(fase = FaseAgenda.LISTA, citas = citas, clientes = clientes, ahora = reloj.instant()) }
            verificarDisponibilidad()
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (_: Exception) {
            mutableEstado.update { if (it.fase == FaseAgenda.LISTA) it else it.copy(fase = FaseAgenda.ERROR) }
        }
    }

    private fun cambiar(campo: CampoCita?, cambio: (FormularioCita) -> FormularioCita) {
        if (estado.value.operando) return
        editar { actual -> cambio(actual).let { if (campo == null) it else it.copy(editados = it.editados + campo) } }
        mutableEstado.update { if (it.aviso?.error == true) it.copy(aviso = null) else it }
        verificarDisponibilidad()
    }

    private fun editar(cambio: (FormularioCita) -> FormularioCita) {
        mutableEstado.update { actual ->
            val formulario = cambio(actual.formulario ?: FormularioCita())
            guardarFormulario(estadoGuardado, formulario)
            actual.copy(formulario = formulario)
        }
    }

    /** Consulta informativa de disponibilidad; la operación definitiva vuelve a comprobarla en su transacción. */
    private fun verificarDisponibilidad() {
        verificacion?.cancel()
        val formulario = estado.value.formulario
        val inicio = formulario?.inicio()
        if (formulario == null || inicio == null || !inicioFuturo(inicio, reloj.instant())) {
            mutableEstado.update { it.copy(disponibilidad = null) }
            return
        }
        val excluir = (formulario.modo as? ModoFormulario.Reprogramar)?.idCita
        mutableEstado.update { it.copy(disponibilidad = Disponibilidad.VERIFICANDO) }
        verificacion = viewModelScope.launch {
            val libre = try {
                withContext(almacenamiento) { repositorio.disponible(inicio, formulario.duracion, excluir) }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                null
            }
            mutableEstado.update {
                it.copy(disponibilidad = when (libre) {
                    true -> Disponibilidad.DISPONIBLE
                    false -> Disponibilidad.OCUPADO
                    null -> null
                })
            }
        }
    }

    private companion object {
        const val CLAVE_FILTRO = "agenda.filtro"
        const val LIMITE_ENTRADA = 40
    }
}

private fun avisoRechazo(rechazo: RechazoCita): AvisoAgenda = when (rechazo.motivo) {
    MotivoRechazoCita.SOLAPAMIENTO -> AvisoAgenda(R.string.agenda_rechazo_solapamiento, true, rechazo.conflicto?.mascota)
    MotivoRechazoCita.FECHA_PASADA -> AvisoAgenda(R.string.agenda_error_pasada, true)
    MotivoRechazoCita.ATENCION_ANTICIPADA -> AvisoAgenda(R.string.agenda_rechazo_anticipada, true)
    MotivoRechazoCita.ESTADO_NO_PERMITIDO, MotivoRechazoCita.CITA_INEXISTENTE -> AvisoAgenda(R.string.agenda_rechazo_estado, true)
    MotivoRechazoCita.CLIENTE_INEXISTENTE -> AvisoAgenda(R.string.agenda_error_cliente, true)
    MotivoRechazoCita.HORA_LOCAL_INEXISTENTE -> AvisoAgenda(R.string.agenda_error_hora_inexistente, true)
    MotivoRechazoCita.HORA_LOCAL_AMBIGUA -> AvisoAgenda(R.string.agenda_error_hora_ambigua, true)
    else -> AvisoAgenda(R.string.agenda_rechazo_datos, true)
}

/*
 * Representación del borrador en el SavedStateHandle mediante tipos primitivos: la fecha como día
 * epoch, la hora como minuto del día y la duración en minutos.
 */
private const val PREFIJO = "agenda.formulario"

private fun guardarFormulario(guardado: SavedStateHandle, f: FormularioCita) {
    guardado[PREFIJO] = true
    guardado["$PREFIJO.reprogramar"] = (f.modo as? ModoFormulario.Reprogramar)?.idCita ?: -1L
    guardado["$PREFIJO.cliente"] = f.clienteClave
    guardado["$PREFIJO.mascota"] = f.mascota
    guardado["$PREFIJO.motivo"] = f.motivo
    guardado["$PREFIJO.fecha"] = f.fecha?.toEpochDay() ?: Long.MIN_VALUE
    guardado["$PREFIJO.hora"] = f.hora?.let { it.hour * 60 + it.minute } ?: -1
    guardado["$PREFIJO.duracion"] = f.duracion.minutos
    guardado["$PREFIJO.observaciones"] = f.observaciones
    guardado["$PREFIJO.intentado"] = f.intentado
    guardado["$PREFIJO.editados"] = ArrayList(f.editados.map { it.name })
}

private fun restaurarFormulario(guardado: SavedStateHandle): FormularioCita? {
    if (guardado.get<Boolean>(PREFIJO) != true) return null
    val reprogramar = guardado.get<Long>("$PREFIJO.reprogramar") ?: -1L
    val fecha = guardado.get<Long>("$PREFIJO.fecha")?.takeIf { it != Long.MIN_VALUE }
    val hora = guardado.get<Int>("$PREFIJO.hora")?.takeIf { it in 0 until 24 * 60 }
    return FormularioCita(
        modo = if (reprogramar > 0) ModoFormulario.Reprogramar(reprogramar) else ModoFormulario.Nueva,
        clienteClave = guardado["$PREFIJO.cliente"],
        mascota = guardado["$PREFIJO.mascota"] ?: "",
        motivo = guardado["$PREFIJO.motivo"] ?: "",
        fecha = fecha?.let(LocalDate::ofEpochDay),
        hora = hora?.let { LocalTime.of(it / 60, it % 60) },
        duracion = guardado.get<Int>("$PREFIJO.duracion")?.let(DuracionCita::desdeMinutos) ?: DuracionCita.PREDETERMINADA,
        observaciones = guardado["$PREFIJO.observaciones"] ?: "",
        intentado = guardado["$PREFIJO.intentado"] ?: false,
        editados = guardado.get<ArrayList<String>>("$PREFIJO.editados").orEmpty()
            .mapNotNull { nombre -> CampoCita.entries.firstOrNull { it.name == nombre } }.toSet()
    )
}

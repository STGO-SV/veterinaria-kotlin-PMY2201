package cl.duoc.veterinariaapp.datos

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/*
 * Reglas de negocio de la agenda veterinaria. Son funciones puras: no acceden al almacenamiento ni al
 * reloj del sistema, por lo que las comparten la implementación en memoria (ClinicaVeterinaria) y la
 * persistente (Room), que las invocan dentro de su sección crítica o transacción.
 */

const val LONGITUD_MAXIMA_MASCOTA = 40
const val LONGITUD_MINIMA_MOTIVO = 3
const val LONGITUD_MAXIMA_MOTIVO = 120
const val LONGITUD_MAXIMA_OBSERVACIONES = 500

/** Causa de rechazo de una operación de agenda. */
enum class MotivoRechazoCita {
    CLIENTE_INEXISTENTE,
    MASCOTA_INVALIDA,
    MOTIVO_INVALIDO,
    OBSERVACIONES_INVALIDAS,
    FECHA_PASADA,
    DURACION_INVALIDA,
    HORA_LOCAL_INEXISTENTE,
    HORA_LOCAL_AMBIGUA,
    SOLAPAMIENTO,
    CITA_INEXISTENTE,
    ESTADO_NO_PERMITIDO,
    ATENCION_ANTICIPADA
}

/**
 * Rechazo de una operación de agenda. Ninguna operación rechazada modifica datos. El mensaje solo
 * contiene la causa, nunca datos personales; [conflicto] identifica la cita que impide un registro o
 * una reprogramación por [MotivoRechazoCita.SOLAPAMIENTO].
 */
class RechazoCita(val motivo: MotivoRechazoCita, val conflicto: Cita? = null) : RuntimeException(motivo.name)

private val espacios = Regex("\\s+")

/** Texto sin espacios sobrantes; `null` si contiene caracteres de control distintos de espacios. */
private fun normalizar(texto: String): String? {
    if (texto.any { it.isISOControl() && !it.isWhitespace() }) return null
    return texto.trim().replace(espacios, " ")
}

/** Nombre de mascota normalizado: de 1 a [LONGITUD_MAXIMA_MASCOTA] caracteres y al menos una letra. */
fun mascotaValida(texto: String): String? =
    normalizar(texto)?.takeIf { it.length in 1..LONGITUD_MAXIMA_MASCOTA && it.any(Char::isLetter) }

/** Motivo normalizado: de [LONGITUD_MINIMA_MOTIVO] a [LONGITUD_MAXIMA_MOTIVO] caracteres con alguna letra. */
fun motivoValido(texto: String): String? =
    normalizar(texto)?.takeIf { it.length in LONGITUD_MINIMA_MOTIVO..LONGITUD_MAXIMA_MOTIVO && it.any(Char::isLetter) }

/**
 * Observaciones opcionales. Un texto vacío equivale a no informarlas ([ObservacionesCita.valor] nulo).
 * Se conservan los saltos de línea; se rechazan otros caracteres de control y los textos de más de
 * [LONGITUD_MAXIMA_OBSERVACIONES] caracteres.
 */
data class ObservacionesCita(val valor: String?)

fun observacionesValidas(texto: String?): ObservacionesCita? {
    val recortado = texto?.trim().orEmpty()
    if (recortado.isEmpty()) return ObservacionesCita(null)
    if (recortado.any { it.isISOControl() && it != '\n' }) return null
    return recortado.takeIf { it.length <= LONGITUD_MAXIMA_OBSERVACIONES }?.let(::ObservacionesCita)
}

/** Resultado de convertir una fecha y hora locales de la clínica en un instante. */
sealed interface HoraLocal {
    data class Valida(val instante: Instant) : HoraLocal
    /** La hora no existe en la zona (salto del horario de verano). */
    data object Inexistente : HoraLocal
    /** La hora ocurre dos veces en la zona (retroceso del horario de verano). */
    data object Ambigua : HoraLocal
}

/**
 * Convierte [fecha] y [hora] locales de [zona] en un instante, sin ajustes implícitos: una hora local
 * inexistente o ambigua por un cambio de horario se informa en lugar de desplazarse o de elegir uno
 * de sus dos desplazamientos.
 */
fun resolverHoraLocal(fecha: LocalDate, hora: LocalTime, zona: ZoneId = ZONA_CLINICA): HoraLocal {
    val local = LocalDateTime.of(fecha, hora)
    val desplazamientos = zona.rules.getValidOffsets(local)
    return when (desplazamientos.size) {
        0 -> HoraLocal.Inexistente
        1 -> HoraLocal.Valida(local.toInstant(desplazamientos.single()))
        else -> HoraLocal.Ambigua
    }
}

/** Instante de [fecha] y [hora] locales o [RechazoCita] si no corresponde a un único instante. */
fun inicioLocal(fecha: LocalDate, hora: LocalTime, zona: ZoneId = ZONA_CLINICA): Instant =
    when (val resultado = resolverHoraLocal(fecha, hora, zona)) {
        is HoraLocal.Valida -> resultado.instante
        HoraLocal.Inexistente -> throw RechazoCita(MotivoRechazoCita.HORA_LOCAL_INEXISTENTE)
        HoraLocal.Ambigua -> throw RechazoCita(MotivoRechazoCita.HORA_LOCAL_AMBIGUA)
    }

/** Duración admitida de [minutos] o [RechazoCita] con [MotivoRechazoCita.DURACION_INVALIDA]. */
fun duracionValida(minutos: Int): DuracionCita =
    DuracionCita.desdeMinutos(minutos) ?: throw RechazoCita(MotivoRechazoCita.DURACION_INVALIDA)

/** Un inicio es válido para registrar o reprogramar si es estrictamente posterior a [ahora]. */
fun inicioFuturo(inicio: Instant, ahora: Instant): Boolean = inicio.isAfter(ahora)

/**
 * Valida y normaliza los datos de una cita nueva. La existencia del cliente y la disponibilidad se
 * comprueban aparte, dentro de la transacción del repositorio.
 */
fun validarSolicitudCita(solicitud: SolicitudCita, ahora: Instant): SolicitudCita {
    val mascota = mascotaValida(solicitud.mascota) ?: throw RechazoCita(MotivoRechazoCita.MASCOTA_INVALIDA)
    val motivo = motivoValido(solicitud.motivo) ?: throw RechazoCita(MotivoRechazoCita.MOTIVO_INVALIDO)
    val observaciones = observacionesValidas(solicitud.observaciones)
        ?: throw RechazoCita(MotivoRechazoCita.OBSERVACIONES_INVALIDAS)
    if (!inicioFuturo(solicitud.inicio, ahora)) throw RechazoCita(MotivoRechazoCita.FECHA_PASADA)
    return solicitud.copy(mascota = mascota, motivo = motivo, observaciones = observaciones.valor)
}

/**
 * Exige que `[inicio, inicio + duracion)` no se solape con ninguna cita programada de [ocupadas],
 * excepto la cita [excluir] (la propia cita, al reprogramarla). Las citas atendidas y canceladas no
 * ocupan la agenda aunque figuren en [ocupadas].
 */
fun exigirDisponibilidad(inicio: Instant, duracion: DuracionCita, ocupadas: Collection<Cita>, excluir: Long? = null) {
    val fin = inicio.plus(duracion.duracion)
    val conflicto = ocupadas.firstOrNull {
        it.id != excluir && it.estado == EstadoCita.PROGRAMADA && it.seSolapaCon(inicio, fin)
    }
    if (conflicto != null) throw RechazoCita(MotivoRechazoCita.SOLAPAMIENTO, conflicto)
}

fun exigirCita(cita: Cita?): Cita = cita ?: throw RechazoCita(MotivoRechazoCita.CITA_INEXISTENTE)

private fun exigirProgramada(cita: Cita) {
    if (cita.estado != EstadoCita.PROGRAMADA) throw RechazoCita(MotivoRechazoCita.ESTADO_NO_PERMITIDO)
}

/**
 * Cita reprogramada: conserva el identificador, el estado y los demás datos. La disponibilidad del
 * nuevo intervalo se comprueba aparte con [exigirDisponibilidad] excluyendo la propia cita.
 */
fun prepararReprogramacion(cita: Cita, inicio: Instant, duracion: DuracionCita, ahora: Instant): Cita {
    exigirProgramada(cita)
    if (!inicioFuturo(inicio, ahora)) throw RechazoCita(MotivoRechazoCita.FECHA_PASADA)
    return cita.copia(inicio = inicio, duracion = duracion)
}

/**
 * Atención explícita: solo una cita programada cuya hora de inicio ya llegó. El paso del tiempo no
 * cambia por sí solo el estado de ninguna cita.
 */
fun prepararAtencion(cita: Cita, ahora: Instant): Cita {
    exigirProgramada(cita)
    if (ahora.isBefore(cita.inicio)) throw RechazoCita(MotivoRechazoCita.ATENCION_ANTICIPADA)
    return cita.copia(estado = EstadoCita.ATENDIDA)
}

/** Cancelación explícita de una cita programada. La cita se conserva y deja de ocupar su intervalo. */
fun prepararCancelacion(cita: Cita): Cita {
    exigirProgramada(cita)
    return cita.copia(estado = EstadoCita.CANCELADA)
}

/** Filtros del listado de citas. */
enum class FiltroCitas { TODAS, PROGRAMADAS, ATENDIDAS, CANCELADAS }

/**
 * Grupos del listado:
 * - [PROXIMAS]: programadas cuyo inicio aún no llega, de la más próxima a la más lejana;
 * - [PENDIENTES]: programadas cuyo inicio ya llegó y que siguen sin registrarse como atendidas o
 *   canceladas, de la más antigua a la más reciente. No cambian de estado por sí solas;
 * - [HISTORIAL]: atendidas y canceladas, de la más reciente a la más antigua.
 */
enum class GrupoCitas { PROXIMAS, PENDIENTES, HISTORIAL }

/**
 * Agrupa y ordena [citas] según [filtro] respecto de [ahora]. Omite los grupos vacíos. Los empates de
 * hora se resuelven por identificador para que el orden sea estable.
 */
fun clasificarCitas(citas: List<Cita>, filtro: FiltroCitas, ahora: Instant): List<Pair<GrupoCitas, List<Cita>>> {
    val incluidas = citas.filter {
        when (filtro) {
            FiltroCitas.TODAS -> true
            FiltroCitas.PROGRAMADAS -> it.estado == EstadoCita.PROGRAMADA
            FiltroCitas.ATENDIDAS -> it.estado == EstadoCita.ATENDIDA
            FiltroCitas.CANCELADAS -> it.estado == EstadoCita.CANCELADA
        }
    }
    val ascendente = compareBy<Cita>({ it.inicio }, { it.id })
    val (programadas, historial) = incluidas.partition { it.estado == EstadoCita.PROGRAMADA }
    val (proximas, pendientes) = programadas.partition { it.inicio.isAfter(ahora) }
    return listOf(
        GrupoCitas.PROXIMAS to proximas.sortedWith(ascendente),
        GrupoCitas.PENDIENTES to pendientes.sortedWith(ascendente),
        GrupoCitas.HISTORIAL to historial.sortedWith(ascendente.reversed())
    ).filter { it.second.isNotEmpty() }
}

/**
 * Citas programadas cuyo inicio es posterior a [desde], en orden cronológico. Es la consulta prevista
 * para una fase posterior de recordatorios.
 */
fun programadasFuturas(citas: Collection<Cita>, desde: Instant): List<Cita> =
    citas.filter { it.estado == EstadoCita.PROGRAMADA && it.inicio.isAfter(desde) }
        .sortedWith(compareBy({ it.inicio }, { it.id }))

package cl.duoc.veterinariaapp.datos

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Zona horaria de referencia de la agenda y de las fechas comerciales de la clínica. Es una zona
 * regional (con sus reglas de horario de verano), no un desplazamiento UTC fijo.
 */
val ZONA_CLINICA: ZoneId = ZoneId.of("America/Santiago")

/**
 * Estados de una cita. [PROGRAMADA] es el único estado que admite cambios; [ATENDIDA] y [CANCELADA]
 * son terminales y se conservan como historial.
 */
enum class EstadoCita { PROGRAMADA, ATENDIDA, CANCELADA }

/** Duraciones admitidas. La predeterminada es [MIN_30]. */
enum class DuracionCita(val minutos: Int) {
    MIN_15(15), MIN_30(30), MIN_45(45), MIN_60(60);

    val duracion: Duration get() = Duration.ofMinutes(minutos.toLong())

    companion object {
        val PREDETERMINADA = MIN_30

        /** Duración correspondiente a [minutos], o `null` si no es una de las admitidas. */
        fun desdeMinutos(minutos: Int): DuracionCita? = entries.firstOrNull { it.minutos == minutos }
    }
}

/**
 * Cita veterinaria.
 *
 * - [id]: identificador estable asignado por el repositorio al registrar la cita; no cambia al
 *   reprogramarla ni al cambiar de estado.
 * - [cliente]: ficha del cliente registrado. La cita no copia sus datos de contacto; la
 *   implementación persistente guarda solo la clave foránea del cliente.
 * - [mascota]: nombre de la mascota atendida. No existe una entidad de mascotas.
 * - [inicio]: instante de inicio (UTC). Su fecha y hora locales se interpretan en [ZONA_CLINICA].
 * - El intervalo ocupado es `[inicio, fin)`: inclusivo en el inicio y exclusivo en el término.
 */
class Cita(
    val id: Long,
    val cliente: Cliente,
    val mascota: String,
    val motivo: String,
    val inicio: Instant,
    val duracion: DuracionCita,
    val estado: EstadoCita,
    val observaciones: String? = null
) {
    val fin: Instant get() = inicio.plus(duracion.duracion)

    /** Intervalos semiabiertos: dos citas consecutivas pueden compartir el límite sin solaparse. */
    fun seSolapaCon(otroInicio: Instant, otroFin: Instant): Boolean = inicio < otroFin && otroInicio < fin

    fun copia(
        inicio: Instant = this.inicio,
        duracion: DuracionCita = this.duracion,
        estado: EstadoCita = this.estado
    ): Cita = Cita(id, cliente, mascota, motivo, inicio, duracion, estado, observaciones)

    override fun equals(other: Any?): Boolean = other is Cita && id == other.id && cliente == other.cliente &&
        mascota == other.mascota && motivo == other.motivo && inicio == other.inicio && duracion == other.duracion &&
        estado == other.estado && observaciones == other.observaciones

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "Cita(id=$id, inicio=$inicio, duracion=$duracion, estado=$estado)"
}

/**
 * Datos de una cita nueva tal como los ingresa el usuario. [observaciones] vacías equivalen a no
 * informarlas. La validación corresponde a [validarSolicitudCita].
 */
data class SolicitudCita(
    val cliente: Cliente,
    val mascota: String,
    val motivo: String,
    val inicio: Instant,
    val duracion: DuracionCita = DuracionCita.PREDETERMINADA,
    val observaciones: String? = null
)

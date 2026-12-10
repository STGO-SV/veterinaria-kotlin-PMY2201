package cl.duoc.veterinariaapp

import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import cl.duoc.veterinariaapp.persistencia.BaseDatosClinica
import cl.duoc.veterinariaapp.persistencia.RepositorioClinicaPersistente
import org.junit.rules.ExternalResource
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * Infraestructura de las pruebas instrumentadas de agenda (Fase 4). Los datos son ficticios.
 */

/**
 * Reloj controlable. Parte del instante real truncado al minuto para que los selectores de fecha de
 * la interfaz (que solo admiten hoy y días posteriores) coincidan con él; las pruebas lo adelantan
 * explícitamente y nunca dependen de una fecha absoluta.
 */
internal class RelojAjustable(@Volatile var instante: Instant = Instant.now().truncatedTo(ChronoUnit.MINUTES)) : Clock() {
    override fun getZone(): ZoneId = ZONA_CLINICA
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = instante
    fun adelantar(duracion: Duration) {
        instante = instante.plus(duracion)
    }
}

/**
 * Grafo persistente aislado, como [GrafoConRepositorio], cuyo repositorio y cuya agenda usan un
 * [RelojAjustable]. Todas las Activities de la prueba obtienen sus ViewModels de este grafo.
 */
internal class GrafoAgenda : ExternalResource() {
    val nombre = nombreBaseDePrueba()
    val despachador = DespachadorObservado()
    val reloj = RelojAjustable()
    lateinit var baseDatos: BaseDatosClinica
        private set
    lateinit var repositorio: RepositorioClinicaPersistente
        private set
    lateinit var dependencias: DependenciasClinica
        private set
    private lateinit var aplicacion: VeterinariaApplication
    private lateinit var anteriores: DependenciasClinica

    override fun before() {
        eliminarBase(nombre)
        aplicacion = contextoAplicacion as VeterinariaApplication
        crearGrafo()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { anteriores = aplicacion.dependencias }
        instalar()
    }

    /** Cierra el grafo y crea otro sobre el mismo archivo, como al iniciar un proceso nuevo. */
    fun reiniciarGrafo() {
        dependencias.close()
        crearGrafo()
        instalar()
    }

    override fun after() {
        cerrarActividades()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { aplicacion.dependencias = anteriores }
        dependencias.close()
        eliminarBase(nombre)
    }

    /** Registra los clientes ficticios de la agenda y devuelve el estado comercial resultante. */
    fun sembrarClientes() {
        check(repositorio.registrarCliente(CLIENTE_AGENDA, TELEFONO_FICTICIO, CORREO_AGENDA, null))
        check(repositorio.registrarCliente(CLIENTE_AGENDA_2, null, CORREO_AGENDA_2, null))
    }

    private fun crearGrafo() {
        baseDatos = BaseDatosClinica.crear(aplicacion, nombre)
        repositorio = RepositorioClinicaPersistente(baseDatos, reloj = reloj)
        dependencias = DependenciasClinica(
            repositorio, repositorio, repositorio, despachador, baseDatos::close, agenda = repositorio, reloj = reloj
        )
    }

    private fun instalar() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { aplicacion.dependencias = dependencias }
    }
}

internal const val CLIENTE_AGENDA = "Cliente Agenda Fase4"
internal const val CORREO_AGENDA = "agenda.fase4@example.cl"
internal const val CLIENTE_AGENDA_2 = "Segundo Cliente Fase4"
internal const val CORREO_AGENDA_2 = "segundo.fase4@example.cl"

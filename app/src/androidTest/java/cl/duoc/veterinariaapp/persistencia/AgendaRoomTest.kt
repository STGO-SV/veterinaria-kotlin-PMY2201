package cl.duoc.veterinariaapp.persistencia

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.RelojAjustable
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.MotivoRechazoCita
import cl.duoc.veterinariaapp.datos.RechazoCita
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.contextoAplicacion
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.huella
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Agenda sobre Room real con una base aislada en disco (casos G17 a G20 y G22 a G24 sobre la
 * implementación persistente). El reloj es controlable: los instantes se expresan respecto de él.
 */
@RunWith(AndroidJUnit4::class)
class AgendaRoomTest {
    private val nombre = nombreBaseDePrueba()
    private val reloj = RelojAjustable()
    private lateinit var baseDatos: BaseDatosClinica
    private lateinit var repositorio: RepositorioClinicaPersistente

    @Before fun abrir() {
        eliminarBase(nombre)
        reabrir()
        check(repositorio.registrarCliente("Cliente Agenda Uno", "912345678", "uno.agenda@example.cl", null))
        check(repositorio.registrarCliente("Cliente Agenda Dos", null, "dos.agenda@example.cl", null))
    }

    @After fun cerrar() {
        baseDatos.close()
        eliminarBase(nombre)
    }

    private fun reabrir() {
        if (::baseDatos.isInitialized) baseDatos.close()
        baseDatos = BaseDatosClinica.crear(contextoAplicacion, nombre)
        repositorio = RepositorioClinicaPersistente(baseDatos, reloj = reloj)
    }

    private fun en(minutos: Long) = reloj.instante.plus(Duration.ofMinutes(minutos))

    private fun solicitud(minutos: Long, mascota: String = "Luna", duracion: DuracionCita = DuracionCita.MIN_30, cliente: Int = 0) =
        SolicitudCita(repositorio.clientesRegistrados()[cliente], mascota, "Control anual", en(minutos), duracion, "Observación ficticia")

    /** G17 y G18: las citas y sus estados se recuperan tras cerrar y reabrir la base. */
    @Test fun conservaLasCitasYSusEstadosAlReabrirLaBase() {
        val programada = repositorio.registrarCita(solicitud(120))
        val cancelada = repositorio.cancelarCita(repositorio.registrarCita(solicitud(200, "Kira")).id)
        val atendida = repositorio.registrarCita(solicitud(10, "Toby", DuracionCita.MIN_15, cliente = 1))
        reloj.adelantar(Duration.ofMinutes(10))
        val registradaAtendida = repositorio.atenderCita(atendida.id)
        val reprogramada = repositorio.reprogramarCita(programada.id, en(300), DuracionCita.MIN_60)
        val antes = repositorio.citas()
        assertEquals(listOf(registradaAtendida, cancelada, reprogramada), antes)

        reabrir()
        assertEquals(antes, repositorio.citas())
        assertEquals(reprogramada, repositorio.cita(programada.id))
        assertEquals(EstadoCita.CANCELADA, repositorio.cita(cancelada.id)?.estado)
        assertEquals(EstadoCita.ATENDIDA, repositorio.cita(atendida.id)?.estado)
        assertEquals("Observación ficticia", repositorio.cita(programada.id)?.observaciones)
        assertEquals(listOf(reprogramada), repositorio.programadasDesde(reloj.instante))
        assertTrue("La cancelada no ocupa su intervalo", repositorio.disponible(cancelada.inicio, cancelada.duracion))
        assertFalse(repositorio.disponible(en(310), DuracionCita.MIN_15))
        assertTrue("El intervalo excluido es el de la propia cita", repositorio.disponible(en(310), DuracionCita.MIN_15, excluir = programada.id))
    }

    /** G07, G08 y G11 sobre Room: solapamientos, límites compartidos y reprogramación incompatible. */
    @Test fun aplicaLasReglasDeDisponibilidadEnRoom() {
        val base = repositorio.registrarCita(solicitud(60))
        val error = assertThrows(RechazoCita::class.java) { repositorio.registrarCita(solicitud(75, "Otra")) }
        assertEquals(MotivoRechazoCita.SOLAPAMIENTO, error.motivo)
        assertEquals(base.id, error.conflicto?.id)
        val siguiente = repositorio.registrarCita(solicitud(90, "Siguiente"))
        val anterior = repositorio.registrarCita(solicitud(45, "Anterior", DuracionCita.MIN_15))
        val revision = repositorio.revision.value
        val rechazo = assertThrows(RechazoCita::class.java) { repositorio.reprogramarCita(siguiente.id, en(50), DuracionCita.MIN_45) }
        assertEquals(MotivoRechazoCita.SOLAPAMIENTO, rechazo.motivo)
        assertEquals(listOf(anterior, base, siguiente), repositorio.citas())
        assertEquals(revision, repositorio.revision.value)
        assertEquals(MotivoRechazoCita.FECHA_PASADA,
            assertThrows(RechazoCita::class.java) { repositorio.registrarCita(solicitud(-1, "Pasada")) }.motivo)
    }

    /** G19: registros concurrentes incompatibles sobre transacciones reales de SQLite. */
    @Test fun registrosConcurrentesIncompatiblesProducenUnaSolaCita() {
        val hilos = 6
        val barrera = CyclicBarrier(hilos)
        val ejecutor = Executors.newFixedThreadPool(hilos)
        try {
            val solicitudes = (0 until hilos).map { solicitud(60L + it * 5, "Mascota $it") }
            val resultados = solicitudes.map { pedido ->
                ejecutor.submit(Callable {
                    barrera.await()
                    runCatching { repositorio.registrarCita(pedido) }
                })
            }.map { it.get(30, TimeUnit.SECONDS) }
            assertEquals(1, resultados.count { it.isSuccess })
            assertTrue(resultados.mapNotNull { it.exceptionOrNull() }.all { (it as RechazoCita).motivo == MotivoRechazoCita.SOLAPAMIENTO })
            assertEquals(1, repositorio.citas().size)
        } finally {
            ejecutor.shutdownNow()
        }
    }

    /** G20 y estados concurrentes: reprogramaciones hacia el mismo horario y cancelaciones simultáneas. */
    @Test fun reprogramacionesYCancelacionesConcurrentesPreservanLaConsistencia() {
        val citas = (0 until 5).map { repositorio.registrarCita(solicitud(300L + it * 60, "M$it")) }
        val barrera = CyclicBarrier(citas.size)
        val ejecutor = Executors.newFixedThreadPool(citas.size)
        try {
            val resultados = citas.map { cita ->
                ejecutor.submit(Callable {
                    barrera.await()
                    runCatching { repositorio.reprogramarCita(cita.id, en(60), DuracionCita.MIN_45) }
                })
            }.map { it.get(30, TimeUnit.SECONDS) }
            assertEquals(1, resultados.count { it.isSuccess })
            sinSolapamientos(repositorio.citas())

            // Cancelaciones concurrentes de la misma cita: una se confirma y las demás se rechazan.
            val objetivo = resultados.first { it.isSuccess }.getOrThrow()
            val barreraCancelar = CyclicBarrier(4)
            val cancelaciones = (0 until 4).map {
                ejecutor.submit(Callable {
                    barreraCancelar.await()
                    runCatching { repositorio.cancelarCita(objetivo.id) }
                })
            }.map { it.get(30, TimeUnit.SECONDS) }
            assertEquals(1, cancelaciones.count { it.isSuccess })
            assertTrue(cancelaciones.mapNotNull { it.exceptionOrNull() }.all { (it as RechazoCita).motivo == MotivoRechazoCita.ESTADO_NO_PERMITIDO })
            assertEquals(EstadoCita.CANCELADA, repositorio.cita(objetivo.id)?.estado)
        } finally {
            ejecutor.shutdownNow()
        }
    }

    /** G22: la clave foránea impide citas huérfanas y la eliminación de clientes con citas. */
    @Test fun mantieneLaIntegridadEntreClientesYCitas() {
        val cita = repositorio.registrarCita(solicitud(60))
        val dao = baseDatos.clinica()
        assertThrows(SQLiteConstraintException::class.java) {
            dao.insertarCita(CitaEntidad(clienteId = 9_999, mascota = "Huérfana", motivo = "Sin cliente", inicio = en(500).toEpochMilli(),
                duracionMinutos = 30, estado = EstadoCita.PROGRAMADA, observaciones = null))
        }
        val clienteId = checkNotNull(dao.cita(cita.id)).clienteId
        assertThrows(SQLiteConstraintException::class.java) {
            baseDatos.openHelper.writableDatabase.execSQL("DELETE FROM clientes WHERE id = $clienteId")
        }
        assertEquals(listOf(cita), repositorio.citas())
        assertEquals(2, repositorio.clientesRegistrados().size)
        // La cita guarda solo la clave del cliente; sus datos de contacto se leen de `clientes`.
        val columnas = baseDatos.openHelper.readableDatabase.query("SELECT * FROM citas LIMIT 0").use { it.columnNames.toList() }
        assertEquals(listOf("id", "cliente_id", "mascota", "motivo", "inicio", "duracion_minutos", "estado", "observaciones"), columnas)
    }

    /** G23 y G24: revisión tras confirmar y conservación de los datos comerciales. */
    @Test fun lasOperacionesDeAgendaNoModificanDatosComerciales() {
        val cliente = repositorio.seleccionarCliente(repositorio.clientesRegistrados()[1])
        val producto = repositorio.catalogo().productos.first()
        repositorio.agregarAlCarrito(producto, 2)
        val pedido = repositorio.confirmarPedido(cliente)
        repositorio.agregarAlCarrito(producto, 1)
        val comercial = repositorio.huella() to repositorio.catalogo().existencias

        var revision = repositorio.revision.value
        val cita = repositorio.registrarCita(solicitud(30, cliente = 0))
        assertEquals(++revision, repositorio.revision.value)
        repositorio.reprogramarCita(cita.id, en(90), DuracionCita.MIN_15)
        assertEquals(++revision, repositorio.revision.value)
        runCatching { repositorio.registrarCita(solicitud(90, "Choque")) }
        assertEquals("Un rechazo no publica revisión", revision, repositorio.revision.value)
        repositorio.cancelarCita(cita.id)
        assertEquals(++revision, repositorio.revision.value)

        assertEquals(comercial, repositorio.huella() to repositorio.catalogo().existencias)
        assertEquals(cliente, repositorio.clienteSeleccionado())
        assertEquals(pedido.importes, repositorio.pedido(pedido.idPedido)?.importes)
    }

    private fun sinSolapamientos(citas: List<Cita>) {
        val programadas = citas.filter { it.estado == EstadoCita.PROGRAMADA }
        for (a in programadas) for (b in programadas) {
            if (a.id < b.id) assertFalse("$a y $b se solapan", a.seSolapaCon(b.inicio, b.fin))
        }
    }
}

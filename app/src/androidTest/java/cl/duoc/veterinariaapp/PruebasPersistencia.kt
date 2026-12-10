package cl.duoc.veterinariaapp

import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.persistencia.BaseDatosClinica
import cl.duoc.veterinariaapp.persistencia.RepositorioClinicaPersistente
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.rules.ExternalResource
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/*
 * Infraestructura de las pruebas instrumentadas de persistencia. Cada prueba usa un archivo SQLite
 * propio en el almacenamiento privado de la aplicación y lo elimina al terminar; la base productiva
 * nunca se abre.
 */

internal val contextoAplicacion: Context
    get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext

/** Nombre único de base de datos de prueba, almacenada en disco. */
internal fun nombreBaseDePrueba(): String = "prueba-${UUID.randomUUID()}.db"

internal fun eliminarBase(nombre: String) {
    contextoAplicacion.deleteDatabase(nombre)
}

internal fun abrirRepositorio(nombre: String): Pair<BaseDatosClinica, RepositorioClinicaPersistente> {
    val baseDatos = BaseDatosClinica.crear(contextoAplicacion, nombre)
    return baseDatos to RepositorioClinicaPersistente(baseDatos)
}

/**
 * Dispatcher de E/S observado por Compose. Cuenta los bloques pendientes para que las pruebas de
 * interfaz esperen a que terminen las operaciones de almacenamiento antes de verificar la pantalla.
 */
internal class DespachadorObservado(private val base: CoroutineDispatcher = Dispatchers.IO) :
    CoroutineDispatcher(), IdlingResource {
    private val pendientes = AtomicInteger()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        pendientes.incrementAndGet()
        try {
            base.dispatch(context) {
                try {
                    block.run()
                } finally {
                    pendientes.decrementAndGet()
                }
            }
        } catch (error: Throwable) {
            pendientes.decrementAndGet()
            throw error
        }
    }

    override val isIdleNow: Boolean get() = pendientes.get() == 0
    override fun getDiagnosticMessageIfBusy(): String = "Operaciones de almacenamiento pendientes: ${pendientes.get()}"
}

/**
 * Sustituye el grafo de [VeterinariaApplication] por uno persistente sobre una base aislada y lo
 * restablece al terminar. [reiniciarGrafo] cierra el grafo vigente y crea otro sobre el mismo archivo,
 * como ocurre al iniciar un proceso nuevo.
 */
internal class GrafoPersistenteDePrueba : ExternalResource() {
    val nombre = nombreBaseDePrueba()
    val despachador = DespachadorObservado()
    lateinit var dependencias: DependenciasClinica
        private set
    private lateinit var aplicacion: VeterinariaApplication
    private lateinit var anteriores: DependenciasClinica

    override fun before() {
        eliminarBase(nombre)
        aplicacion = contextoAplicacion as VeterinariaApplication
        dependencias = DependenciasClinica.persistentes(aplicacion, nombre, despachador)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            anteriores = aplicacion.dependencias
            aplicacion.dependencias = dependencias
        }
    }

    fun reiniciarGrafo() {
        dependencias.close()
        dependencias = DependenciasClinica.persistentes(aplicacion, nombre, despachador)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { aplicacion.dependencias = dependencias }
    }

    override fun after() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { aplicacion.dependencias = anteriores }
        dependencias.close()
        eliminarBase(nombre)
    }
}

/** Representación comparable del estado observable de un repositorio de registro. */
internal data class Huella(
    val clientes: List<List<String>>,
    val carrito: List<Pair<String, Int>>,
    val importesCarrito: Any?,
    val pedidos: List<List<Any>>,
    val seleccion: String?
)

internal fun Pedido.huella(): List<Any> = listOf(
    idPedido, cliente.correo, fecha, importes,
    detalle.map { listOf(it.linea.producto.nombre, it.linea.producto.categoria, it.linea.producto.precio, it.linea.cantidad, it.importes) }
)

internal fun RepositorioRegistro.huella(): Huella {
    val datos = registro()
    return Huella(
        datos.clientes.map { listOf(it.nombre, it.telefono, it.correo, it.direccion) },
        datos.carrito.lineas.map { it.producto.nombre to it.cantidad },
        datos.carrito.importes,
        datos.pedidos.map { it.huella() },
        datos.clienteSeleccionado?.correo
    )
}

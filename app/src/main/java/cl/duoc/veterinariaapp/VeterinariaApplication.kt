package cl.duoc.veterinariaapp

import android.app.Application
import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import cl.duoc.veterinariaapp.persistencia.BaseDatosClinica
import cl.duoc.veterinariaapp.persistencia.NOMBRE_BASE_DATOS
import cl.duoc.veterinariaapp.persistencia.RepositorioClinicaPersistente
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Raíz de composición de la aplicación. Mantiene, con alcance de proceso, una única base de datos
 * y un único grafo productivo; no guarda referencias a Activities.
 */
class VeterinariaApplication : Application() {
    private val productivas: DependenciasClinica by lazy { DependenciasClinica.persistentes(this) }
    private var reemplazo: DependenciasClinica? = null

    /**
     * Grafo vigente. El reemplazo existe solo para que las pruebas instrumentadas inyecten un grafo
     * aislado; el código productivo no lo modifica (hallazgo H4).
     */
    internal var dependencias: DependenciasClinica
        get() = reemplazo ?: productivas
        @VisibleForTesting set(valor) {
            reemplazo = valor.takeUnless { it === productivas }
        }
}

/**
 * Inyección manual de dependencias. Las tres interfaces suelen estar implementadas por el mismo
 * repositorio, de modo que todos los ViewModels comparten una única fuente de verdad y una única
 * revisión. [almacenamiento] ejecuta las operaciones bloqueantes de los repositorios.
 *
 * La misma fábrica sirve a [MainActivity] y a [DetallePedidoActivity]: ambas obtienen sus ViewModels
 * del grafo de [VeterinariaApplication]. El ViewModel del detalle recibe [registro] restringido a su
 * contrato de solo consulta ([cl.duoc.veterinariaapp.datos.repositorio.RepositorioPedidos]).
 */
internal class DependenciasClinica(
    resumen: RepositorioResumen,
    registro: RepositorioRegistro,
    catalogo: RepositorioCatalogo,
    almacenamiento: CoroutineDispatcher = Dispatchers.IO,
    private val liberar: () -> Unit = {}
) : AutoCloseable {
    /** Grafo en memoria, útil para pruebas deterministas. */
    constructor(
        sesion: ClinicaVeterinaria = ClinicaVeterinaria(),
        almacenamiento: CoroutineDispatcher = Dispatchers.IO
    ) : this(sesion, sesion, sesion, almacenamiento)

    val fabrica = viewModelFactory {
        initializer { MainViewModel(resumen, dispatcher = almacenamiento, almacenamiento = almacenamiento) }
        initializer { RegistroViewModel(registro, dispatcher = almacenamiento, almacenamiento = almacenamiento) }
        initializer { ConsultaViewModel(catalogo, dispatcher = almacenamiento, almacenamiento = almacenamiento) }
        initializer { DetallePedidoViewModel(registro, createSavedStateHandle(), almacenamiento = almacenamiento) }
    }

    /** Cierra la base de datos del grafo, si la tiene. Solo lo usan las pruebas que crean grafos aislados. */
    override fun close() = liberar()

    companion object {
        /** Grafo persistente sobre Room. La base de datos no se abre hasta su primer acceso. */
        fun persistentes(
            contexto: Context,
            nombre: String = NOMBRE_BASE_DATOS,
            almacenamiento: CoroutineDispatcher = Dispatchers.IO
        ): DependenciasClinica {
            val baseDatos = BaseDatosClinica.crear(contexto, nombre)
            val repositorio = RepositorioClinicaPersistente(baseDatos)
            return DependenciasClinica(repositorio, repositorio, repositorio, almacenamiento, baseDatos::close)
        }
    }
}

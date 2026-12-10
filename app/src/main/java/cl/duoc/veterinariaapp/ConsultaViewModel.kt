package cl.duoc.veterinariaapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class EstadoConsultaCatalogo(
    val catalogo: CatalogoClinica = CatalogoClinica(emptyList(), emptyMap()),
    val fase: FaseConsulta? = null,
    val aviso: Aviso? = null,
    val errorPendiente: Aviso? = null
)

internal class ConsultaViewModel(
    private val repositorio: RepositorioCatalogo,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val almacenamiento: CoroutineDispatcher = Dispatchers.IO
) : ViewModel(scope) {
    private val mutableEstado = MutableStateFlow(EstadoConsultaCatalogo())
    val estado = mutableEstado.asStateFlow()

    private val consulta = ConsultaVisible(viewModelScope, repositorio.revision, dispatcher, {}, repositorio::catalogo) {
        fase, catalogo ->
        mutableEstado.update { it.copy(fase = fase, catalogo = catalogo ?: it.catalogo) }
    }

    init {
        viewModelScope.launch {
            repositorio.revision.collect {
                try {
                    val catalogo = withContext(almacenamiento) { repositorio.catalogo() }
                    mutableEstado.update { it.copy(catalogo = catalogo) }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    mutableEstado.update { actual ->
                        if (actual.fase == FaseConsulta.CARGANDO) actual else actual.copy(fase = FaseConsulta.ERROR)
                    }
                }
            }
        }
    }

    fun mostrarCatalogo(activo: Boolean) = consulta.mostrar(activo)
    fun actualizarCatalogo() = consulta.actualizar()

    fun registrarProducto(nombre: String, categoria: CategoriaProducto, precio: String, stock: String) {
        viewModelScope.launch {
            val neto = precio.trim().toLongOrNull()
            val existencias = stock.trim().toLongOrNull()
            val aviso = if (neto == null || existencias == null) {
                Aviso(R.string.error_numeros_producto, error = true)
            } else {
                withContext(almacenamiento) {
                    try {
                        if (repositorio.registrarProducto(Producto(nombre, neto, categoria), existencias)) {
                            Aviso(R.string.producto_registrado)
                        } else {
                            Aviso(R.string.producto_duplicado, error = true)
                        }
                    } catch (_: IllegalArgumentException) {
                        Aviso(R.string.error_producto, error = true)
                    } catch (_: ArithmeticException) {
                        Aviso(R.string.error_importes, error = true)
                    } catch (_: RuntimeException) {
                        Aviso(R.string.error_almacenamiento, error = true)
                    }
                }
            }
            mutableEstado.update {
                if (aviso.error) it.copy(aviso = null, errorPendiente = aviso) else it.copy(aviso = aviso)
            }
        }
    }

    fun limpiarAviso() = mutableEstado.update { it.copy(aviso = null) }
    fun reconocerError() = mutableEstado.update { it.copy(errorPendiente = null) }
}

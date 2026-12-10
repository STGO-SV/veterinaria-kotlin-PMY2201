package cl.duoc.veterinariaapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.ResumenClinica
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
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

internal data class EstadoInicio(
    val resumen: ResumenClinica = ResumenClinica(0, 0, null),
    val fase: FaseConsulta? = null
)

internal class MainViewModel(
    repositorio: RepositorioResumen,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    almacenamiento: CoroutineDispatcher = Dispatchers.IO,
    preparar: suspend () -> Unit = ::esperarLatenciaDeDemostracion
) : ViewModel(scope) {
    private val mutableEstado = MutableStateFlow(EstadoInicio())
    val estado = mutableEstado.asStateFlow()

    private val consulta = ConsultaVisible(viewModelScope, repositorio.revision, dispatcher, preparar, repositorio::resumen) {
        fase, resumen -> mutableEstado.update { it.copy(fase = fase, resumen = resumen ?: it.resumen) }
    }

    init {
        viewModelScope.launch {
            // Cada revisión publicada corresponde a cambios ya confirmados; la lectura ocurre fuera del hilo principal.
            repositorio.revision.collect {
                try {
                    val resumen = withContext(almacenamiento) { repositorio.resumen() }
                    mutableEstado.update { it.copy(resumen = resumen) }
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

    fun mostrarResumen(activo: Boolean) = consulta.mostrar(activo)
    fun actualizarResumen() = consulta.actualizar()
}

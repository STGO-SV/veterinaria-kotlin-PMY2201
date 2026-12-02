package cl.duoc.veterinariaapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.ResumenClinica
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class EstadoInicio(
    val resumen: ResumenClinica = ResumenClinica(0, 0, null),
    val fase: FaseConsulta? = null
)

internal class MainViewModel(
    repositorio: RepositorioResumen,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    preparar: suspend () -> Unit = ::esperarLatenciaDeDemostracion
) : ViewModel(scope) {
    private val mutableEstado = MutableStateFlow(EstadoInicio())
    val estado = mutableEstado.asStateFlow()

    private val consulta = ConsultaVisible(viewModelScope, repositorio.revision, dispatcher, preparar, repositorio::resumen) {
        fase, resumen -> mutableEstado.update { it.copy(fase = fase, resumen = resumen ?: it.resumen) }
    }

    init {
        viewModelScope.launch {
            repositorio.revision.collect {
                runCatching { repositorio.resumen() }
                    .onSuccess { resumen -> mutableEstado.update { it.copy(resumen = resumen) } }
                    .onFailure {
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

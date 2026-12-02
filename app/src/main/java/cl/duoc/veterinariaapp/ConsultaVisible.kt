package cl.duoc.veterinariaapp

import androidx.annotation.StringRes
import cl.duoc.veterinariaapp.datos.Faltante
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class FaseConsulta { CARGANDO, COMPLETADA, ERROR }

internal data class Aviso(
    @param:StringRes val recurso: Int,
    val error: Boolean = false,
    val argumento: String? = null,
    val faltantes: List<Faltante> = emptyList()
)

internal suspend fun esperarLatenciaDeDemostracion() {
    if (BuildConfig.LATENCIA_DEMO_MS > 0) delay(BuildConfig.LATENCIA_DEMO_MS)
}

/** Controla una lectura solicitada por una sección visible. El estado pertenece al ViewModel. */
internal class ConsultaVisible<T>(
    private val scope: CoroutineScope,
    private val revision: StateFlow<Long>,
    private val dispatcher: CoroutineDispatcher,
    private val preparar: suspend () -> Unit,
    private val leer: () -> T,
    private val publicar: (FaseConsulta?, T?) -> Unit
) {
    private var visible = false
    private var lectura: Job? = null

    fun mostrar(activa: Boolean) {
        if (visible == activa) return
        visible = activa
        if (activa) {
            actualizar()
        } else {
            lectura?.cancel()
            lectura = null
            publicar(null, null)
        }
    }

    fun actualizar() {
        if (!visible || lectura?.isActive == true) return
        publicar(FaseConsulta.CARGANDO, null)
        lectura = scope.launch(start = CoroutineStart.LAZY) {
            try {
                preparar()
                while (true) {
                    val anterior = revision.value
                    val resultado = withContext(dispatcher) {
                        try {
                            Result.success(leer())
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (error: Exception) {
                            Result.failure(error)
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    if (anterior == revision.value) {
                        if (resultado.isSuccess) {
                            publicar(FaseConsulta.COMPLETADA, resultado.getOrThrow())
                        } else {
                            publicar(FaseConsulta.ERROR, null)
                        }
                        break
                    }
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                publicar(FaseConsulta.ERROR, null)
            }
        }
        lectura?.start()
    }
}

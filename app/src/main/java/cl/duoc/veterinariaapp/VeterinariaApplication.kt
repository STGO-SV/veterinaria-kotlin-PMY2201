package cl.duoc.veterinariaapp

import android.app.Application
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen

class VeterinariaApplication : Application() {
    @set:VisibleForTesting
    internal var dependencias = DependenciasClinica()
}

internal class DependenciasClinica(
    resumen: RepositorioResumen,
    registro: RepositorioRegistro,
    catalogo: RepositorioCatalogo
) {
    constructor(sesion: ClinicaVeterinaria = ClinicaVeterinaria()) : this(sesion, sesion, sesion)

    val fabrica = viewModelFactory {
        initializer { MainViewModel(resumen) }
        initializer { RegistroViewModel(registro) }
        initializer { ConsultaViewModel(catalogo) }
    }
}

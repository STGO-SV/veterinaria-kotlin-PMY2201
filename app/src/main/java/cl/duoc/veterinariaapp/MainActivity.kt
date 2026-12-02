package cl.duoc.veterinariaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val fabrica = viewModelFactory { initializer { ClinicaViewModel(ClinicaVeterinaria()) } }
        val modelo = ViewModelProvider(this, fabrica)[ClinicaViewModel::class.java]
        setContent { PantallaClinica(modelo, this) }
    }
}

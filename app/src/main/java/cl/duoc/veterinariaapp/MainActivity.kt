package cl.duoc.veterinariaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val proveedor = ViewModelProvider(this, (application as VeterinariaApplication).dependencias.fabrica)
        val inicio = proveedor[MainViewModel::class.java]
        val registro = proveedor[RegistroViewModel::class.java]
        val consulta = proveedor[ConsultaViewModel::class.java]
        setContent { RutaClinica(inicio, registro, consulta) }
    }
}

package cl.duoc.veterinariaapp

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class NavegacionSemana6Test {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private enum class SeccionLeida { RESUMEN, HISTORIAL }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @After fun cerrar() { scope.cancel() }

    @Test fun muestraCincoPestanasEnElAnchoHabitualDelAvd() {
        mostrar(escala = 1f)
        compose.onNodeWithTag("pestanas_fijas").assertIsDisplayed()
        val destinos = listOf(
            "CLIENTES" to "Clientes", "PRODUCTOS" to "Productos", "CARRITO" to "Carrito",
            "PEDIDOS" to "Pedidos", "AGENDA" to "Agenda"
        )
        for ((destino, etiqueta) in destinos) {
            val celda = pestana(destino).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val texto = compose.onNodeWithText(etiqueta, useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode()
            val medir = checkNotNull(texto.config[SemanticsActions.GetTextLayoutResult].action)
            val mediciones = mutableListOf<TextLayoutResult>()
            compose.runOnIdle {
                assertTrue("La etiqueta $etiqueta devuelve un layout medido", medir(mediciones))
                val resultado = mediciones.single()
                val escala = resultado.layoutInput.density.fontScale
                val anchoUtil = resultado.layoutInput.constraints.maxWidth
                val minimoTactil = with(resultado.layoutInput.density) { 48.dp.roundToPx() }
                val detalle = "$etiqueta: celda=${celda.width}×${celda.height}px, ancho útil=${anchoUtil}px, " +
                    "texto=${resultado.size}, líneas=${resultado.lineCount}, escala=$escala"
                Log.i("PestanasClinicaTest", detalle)
                assertTrue(
                    detalle,
                    escala == 1f && celda.width >= minimoTactil && celda.height >= minimoTactil &&
                        resultado.lineCount == 1 && !resultado.hasVisualOverflow &&
                        !resultado.isLineEllipsized(0) && resultado.getLineEnd(0, visibleEnd = true) == etiqueta.length &&
                        resultado.getLineLeft(0) >= 0f && resultado.getLineRight(0) <= resultado.size.width &&
                        resultado.size.width <= anchoUtil &&
                        texto.boundsInRoot.left >= celda.left && texto.boundsInRoot.right <= celda.right
                )
            }
        }
        pestana("AGENDA").performClick().assertIsSelected()
        // Fase 4: el marcador «En desarrollo» se reemplazó por el acceso a AgendaActivity.
        compose.onNodeWithText("Abrir agenda").performScrollTo().assertIsDisplayed()
        abrirMenu()
        opcion("AGENDA").assertIsSelected()
        opcion("PEDIDOS").performClick()
        pestana("PEDIDOS").assertIsSelected()
    }

    @Test fun permiteDeslizarHastaAgendaEnVentanaEstrecha() {
        mostrar(ancho = 300.dp, escala = 1f)
        val fila = compose.onNodeWithTag("pestanas_desplazables").assertIsDisplayed()
        fila.performTouchInput { swipeLeft(startX = right * 0.9f, endX = right * 0.1f) }
        pestana("AGENDA").assertIsDisplayed().performClick().assertIsSelected()
        // Fase 4: el marcador «En desarrollo» se reemplazó por el acceso a AgendaActivity.
        compose.onNodeWithText("Abrir agenda").performScrollTo().assertIsDisplayed()
        abrirMenu()
        opcion("AGENDA").assertIsSelected()
    }

    @Test fun conservaElAccesoAAgendaConFuenteAmpliada() {
        mostrar(escala = 2f)
        compose.onNodeWithTag("pestanas_desplazables").assertIsDisplayed()
        abrirMenu()
        opcion("AGENDA").performClick()
        pestana("AGENDA").assertIsDisplayed().assertIsSelected()
        // Fase 4: el marcador «En desarrollo» se reemplazó por el acceso a AgendaActivity.
        compose.onNodeWithText("Abrir agenda").performScrollTo().assertIsDisplayed()
    }

    @SdkSuppress(minSdkVersion = 26)
    @Test fun compruebaLosFundidosEnLasImagenesRenderizadas() = comprobarFundidos(ventanaAmplia = false)

    @SdkSuppress(minSdkVersion = 26)
    @Test fun conservaLosFundidosConDosPaneles() = comprobarFundidos(ventanaAmplia = true)

    @androidx.annotation.RequiresApi(26)
    private fun comprobarFundidos(ventanaAmplia: Boolean) {
        val lectura = CompletableDeferred<Unit>()
        compose.mainClock.autoAdvance = false
        try {
            mostrar(ventanaAmplia = mutableStateOf(ventanaAmplia)) { lectura.await() }
            compose.mainClock.advanceTimeByFrame()
            val inicio = contrasteContenido()
            compose.mainClock.advanceTimeBy(112)
            val entradaClientes = contrasteContenido()
            compose.mainClock.advanceTimeBy(320)
            val clientesVisible = contrasteContenido()
            assertTrue("Fade In inicial", inicio < entradaClientes && entradaClientes < clientesVisible)

            pestana("PRODUCTOS").performClick()
            compose.mainClock.advanceTimeBy(128)
            compose.onNodeWithTag("seccion_CLIENTES").assertExists()
            compose.onNodeWithTag("seccion_PRODUCTOS").assertDoesNotExist()
            val salidaClientes = contrasteContenido()
            assertTrue("Fade Out intermedio", salidaClientes > inicio && salidaClientes < clientesVisible)

            compose.mainClock.advanceTimeBy(160)
            compose.onNodeWithTag("seccion_CLIENTES").assertDoesNotExist()
            compose.onNodeWithTag("seccion_PRODUCTOS").assertExists()
            val entradaProductos = contrasteContenido()
            compose.mainClock.advanceTimeBy(320)
            assertTrue("Fade In del destino", entradaProductos < contrasteContenido())
        } finally {
            lectura.complete(Unit)
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun elMenuNavegaSeCierraYReflejaLaPestanaVisible() {
        mostrar()
        abrirMenu()
        opcion("CLIENTES").assertIsSelected().performClick()
        opcion("CLIENTES").assertDoesNotExist()
        pestana("CLIENTES").assertIsSelected()
        abrirMenu()
        pressBack()
        opcion("CLIENTES").assertDoesNotExist()
        abrirMenu()
        opcion("PRODUCTOS").performClick()
        opcion("PRODUCTOS").assertDoesNotExist()
        pestana("PRODUCTOS").assertIsSelected()
        compose.onNodeWithTag("seccion_PRODUCTOS").assertIsDisplayed()
        abrirMenu()
        opcion("PRODUCTOS").assertIsSelected()
    }

    @Test fun duranteLaSalidaPrimaElUltimoDestinoSolicitado() {
        mostrar()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            pestana("PRODUCTOS").performClick()
            compose.mainClock.advanceTimeBy(64)
            pestana("CARRITO").performClick()
            pestana("CLIENTES").performClick()
            pestana("CARRITO").performClick()
            compose.mainClock.advanceTimeBy(700)
            pestana("CARRITO").assertIsSelected()
            compose.onNodeWithTag("seccion_CARRITO").assertIsDisplayed()
            compose.onNodeWithTag("seccion_PRODUCTOS").assertDoesNotExist()

            // Los dos eventos llegan antes de que Compose observe un destino intermedio.
            val abrirProductos = checkNotNull(pestana("PRODUCTOS").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            val volverAlCarrito = checkNotNull(pestana("CARRITO").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            compose.runOnUiThread {
                abrirProductos()
                volverAlCarrito()
            }
            compose.mainClock.advanceTimeBy(700)
            pestana("CARRITO").assertIsSelected()
            compose.onNodeWithTag("seccion_CARRITO").assertIsDisplayed()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun muestraYRetiraElProgresoDeCadaConsultaAlCompletarLaLectura() {
        val resumen = CompletableDeferred<Unit>()
        val historial = CompletableDeferred<Unit>()
        val ventanaAmplia = mutableStateOf(false)
        val consultas = mutableListOf<SeccionLeida>()
        try {
            val modelo = mostrar(ventanaAmplia = ventanaAmplia) { tipo ->
                consultas += tipo
                when (tipo) {
                    SeccionLeida.RESUMEN -> resumen.await()
                    SeccionLeida.HISTORIAL -> historial.await()
                }
            }
            compose.onNodeWithTag("progreso_RESUMEN").assertIsDisplayed()
            compose.onNodeWithText(compose.activity.getString(R.string.cargando_resumen)).assertIsDisplayed()
            compose.runOnIdle { ventanaAmplia.value = true }
            compose.onNodeWithTag("progreso_RESUMEN").assertIsDisplayed()
            comprobarPanelesLaterales()
            compose.runOnIdle { assertTrue(consultas == listOf(SeccionLeida.RESUMEN)) }
            resumen.complete(Unit)
            esperarFin { modelo.inicio.estado.value.fase }
            compose.onNodeWithTag("progreso_RESUMEN").assertDoesNotExist()
            compose.onNodeWithText("Clientes registrados: 0").assertIsDisplayed()

            abrirMenu()
            opcion("PEDIDOS").performClick()
            compose.onNodeWithTag("progreso_HISTORIAL").assertIsDisplayed()
            compose.onNodeWithText(compose.activity.getString(R.string.cargando_historial)).assertIsDisplayed()
            historial.complete(Unit)
            esperarFin { modelo.registro.estado.value.faseHistorial }
            compose.onNodeWithTag("progreso_HISTORIAL").assertDoesNotExist()
            compose.onNodeWithText("Todavía no hay pedidos confirmados.").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertTrue(consultas == listOf(SeccionLeida.RESUMEN, SeccionLeida.HISTORIAL)) }
        } finally {
            resumen.complete(Unit)
            historial.complete(Unit)
        }
    }

    @Test fun conservaElBorradorYElCarritoAlNavegarPorMenuYPestanas() {
        val ventanaAmplia = mutableStateOf(false)
        mostrar(ventanaAmplia = ventanaAmplia)
        val borrador = compose.onNode(hasSetTextAction() and hasText("Nombre"))
        borrador.performScrollTo().performTextReplacement("Borrador de prueba")
        compose.runOnIdle { ventanaAmplia.value = true }
        compose.onNode(hasSetTextAction() and hasText("Borrador de prueba")).performScrollTo().assertIsDisplayed()
        comprobarPanelesLaterales()
        closeSoftKeyboard()
        abrirMenu()
        opcion("PRODUCTOS").performClick()
        val producto = "Antiparasitario (gatos y perros)"
        compose.onNodeWithContentDescription("Agregar $producto al carrito").performScrollTo().performClick()
        pestana("CARRITO").performClick()
        compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { ventanaAmplia.value = false }
        compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
        abrirMenu()
        opcion("CLIENTES").performClick()
        compose.onNode(hasSetTextAction() and hasText("Borrador de prueba")).performScrollTo().assertIsDisplayed()
        pestana("CARRITO").performClick()
        compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
    }

    @Test fun conservaElClienteYElPedidoExpandidoAlRedimensionar() {
        val ventanaAmplia = mutableStateOf(false)
        val modelo = mostrar(ventanaAmplia = ventanaAmplia)
        compose.runOnIdle {
            val registro = modelo.registro
            registro.editarCliente { FormularioCliente("Ana de prueba", "ana@example.cl") }
            registro.registrarCliente()
            registro.aceptarRegistroCliente()
            registro.seleccionarCliente(registro.estado.value.datos.clientes.single())
            registro.agregarProducto(modelo.consulta.estado.value.catalogo.productos.first())
            registro.confirmarPedido()
        }
        abrirMenu()
        opcion("PEDIDOS").performClick()
        compose.onNodeWithText("Ver detalle de PED-001").performScrollTo().performClick()
        compose.runOnIdle { ventanaAmplia.value = true }
        pestana("PEDIDOS").assertIsSelected()
        compose.desplazarHistorialHasta(hasText("Correo: ana@example.cl"))
        compose.onNodeWithText("Correo: ana@example.cl").assertIsDisplayed()
        compose.runOnIdle { ventanaAmplia.value = false }
        compose.desplazarHistorialHasta(hasText("Correo: ana@example.cl"))
        compose.onNodeWithText("Correo: ana@example.cl").assertIsDisplayed()
        pestana("CARRITO").performClick()
        compose.onNodeWithText("Seleccionado: Ana de prueba (ana@example.cl)").performScrollTo().assertIsDisplayed()
    }

    /**
     * I06 (Fase 7): el historial en LazyColumn conserva la distribución responsiva. Con fuente al 200 % en
     * el ancho habitual (una columna), el pedido y su acceso a las acciones siguen alcanzables; con ventana amplia, el
     * resumen queda en el panel lateral junto a la lista.
     */
    @Test fun elHistorialEsResponsivoConFuenteAmpliadaYVentanaAmplia() {
        val ventanaAmplia = mutableStateOf(false)
        val modelo = mostrar(escala = 2f, ventanaAmplia = ventanaAmplia)
        compose.runOnIdle {
            val registro = modelo.registro
            registro.editarCliente { FormularioCliente("Ana de prueba", "ana@example.cl") }
            registro.registrarCliente()
            registro.aceptarRegistroCliente()
            registro.seleccionarCliente(registro.estado.value.datos.clientes.single())
            registro.agregarProducto(modelo.consulta.estado.value.catalogo.productos.first())
            registro.confirmarPedido()
        }
        abrirMenu()
        opcion("PEDIDOS").performClick()
        val lista = compose.onNodeWithTag("panel_principal")
        lista.performScrollToNode(hasTestTag("gestionar_pedido_PED-001"))
        compose.onNodeWithTag("gestionar_pedido_PED-001").assertIsDisplayed().assertHasClickAction()
        lista.performScrollToNode(hasText("PED-001"))
        compose.onNodeWithText("PED-001").assertIsDisplayed()
        compose.runOnIdle { ventanaAmplia.value = true }
        comprobarPanelesLaterales()
        compose.onNodeWithText("Cliente: Ana de prueba").assertIsDisplayed()
    }

    private fun mostrar(
        ancho: Dp? = null,
        escala: Float? = null,
        ventanaAmplia: State<Boolean>? = null,
        preparar: suspend (SeccionLeida) -> Unit = {}
    ): ModelosPrueba {
        val modelo = compose.runOnUiThread {
            val sesion = ClinicaVeterinaria()
            // Fase 2: la sesión en memoria no realiza E/S; ejecutar sus operaciones en el hilo
            // principal conserva la ejecución síncrona que estas pruebas de navegación suponen.
            val almacenamiento = Dispatchers.Main.immediate
            ModelosPrueba(
                MainViewModel(sesion, scope, almacenamiento = almacenamiento, preparar = { preparar(SeccionLeida.RESUMEN) }),
                RegistroViewModel(sesion, scope, almacenamiento = almacenamiento, preparar = { preparar(SeccionLeida.HISTORIAL) }),
                ConsultaViewModel(sesion, scope, almacenamiento = almacenamiento)
            )
        }
        compose.setContent {
            val densidad = LocalDensity.current
            // Amplía los dp disponibles sin recrear la actividad ni cambiar el ViewModel.
            val escalaDensidad = if (ventanaAmplia?.value == true) 0.44f else 1f
            CompositionLocalProvider(
                LocalDensity provides Density(densidad.density * escalaDensidad, escala ?: densidad.fontScale)
            ) {
                Box(if (ancho == null) Modifier else Modifier.widthIn(max = ancho)) {
                    RutaClinica(modelo.inicio, modelo.registro, modelo.consulta)
                }
            }
        }
        return modelo
    }

    private fun comprobarPanelesLaterales() {
        val resumen = compose.onNodeWithTag("panel_resumen").fetchSemanticsNode().boundsInRoot
        val principal = compose.onNodeWithTag("panel_principal").fetchSemanticsNode().boundsInRoot
        assertTrue("El resumen queda al lado de la sección activa", resumen.right < principal.left)
    }

    private data class ModelosPrueba(val inicio: MainViewModel, val registro: RegistroViewModel, val consulta: ConsultaViewModel)

    private fun esperarFin(fase: () -> FaseConsulta?) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.runOnUiThread { fase() == FaseConsulta.COMPLETADA }
        }
    }

    private fun abrirMenu() = compose.onNodeWithContentDescription("Abrir menú de navegación").performClick()
    private fun pestana(seccion: String) = compose.onNodeWithTag("pestana_$seccion")
    private fun opcion(seccion: String) = compose.onNodeWithTag("menu_$seccion")

    @androidx.annotation.RequiresApi(26)
    private fun contrasteContenido(): Double {
        val imagen = compose.onNodeWithTag("contenido_clinica").captureToImage().toPixelMap()
        val fondo = imagen[0, 0]
        var contraste = 0.0
        for (y in 0 until imagen.height step 8) {
            for (x in 0 until imagen.width step 8) {
                val pixel = imagen[x, y]
                contraste += abs(pixel.red - fondo.red) + abs(pixel.green - fondo.green) + abs(pixel.blue - fondo.blue)
            }
        }
        return contraste
    }
}

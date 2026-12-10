package cl.duoc.veterinariaapp

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.datos.catalogoInicial
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Integración entre interfaz, ViewModels y almacenamiento persistente. Cada caso usa una base Room
 * aislada; la reinicialización del grafo reproduce dentro del proceso de prueba el arranque de un
 * proceso nuevo. La finalización real del proceso se comprueba aparte mediante ADB.
 */
@RunWith(AndroidJUnit4::class)
class PersistenciaInterfazTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoPersistenteDePrueba()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val antiparasitario = "Antiparasitario (gatos y perros)"

    @Before fun esperarAlmacenamiento() = compose.registerIdlingResource(grafo.despachador)

    @Test fun catalogoPersistenteCompraYRecreacionSinDuplicarDatos() {
        val escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            abrirPestana("PRODUCTOS")
            for (producto in catalogoInicial().keys) {
                compose.onAllNodes(hasContentDescription("Agregar ${producto.nombre} al carrito")).assertCountEquals(1)
            }
            compose.onAllNodes(hasContentDescription("Agregar ", substring = true)).assertCountEquals(5)

            abrirPestana("CLIENTES")
            registrarCliente()
            seleccionarCliente()
            comprarAntiparasitario(cantidad = "4")
            abrirPestana("PEDIDOS")
            compose.onNodeWithText("PED-001").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Total confirmado: \$25.276 CLP").performScrollTo().assertIsDisplayed()

            repeat(2) { escenario.recreate() }
            compose.onNodeWithText("PED-001").performScrollTo().assertIsDisplayed()
            compose.onAllNodes(hasText("PED-001")).assertCountEquals(1)
            abrirPestana("CLIENTES")
            compose.onNodeWithText("Clientes registrados: 1").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Pedidos confirmados: 1").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Seleccionado: Ana de prueba (ana@example.cl)").performScrollTo().assertIsDisplayed()
            compose.onAllNodes(filaCliente()).assertCountEquals(1)
            abrirPestana("PRODUCTOS")
            compose.onAllNodes(hasContentDescription("Agregar ", substring = true)).assertCountEquals(5)
            // Antiparasitario: 10 - 4 = 6. El comedero conserva sus 6 existencias iniciales.
            compose.onAllNodes(hasText("Existencias disponibles: 6")).assertCountEquals(2)
            compose.onAllNodes(hasText("Existencias disponibles: 10")).assertCountEquals(0)
        } finally {
            escenario.close()
        }
    }

    @Test fun reinicializarElGrafoRestauraClienteSeleccionCarritoYPedido() {
        var escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            registrarCliente()
            seleccionarCliente()
            comprarAntiparasitario(cantidad = "4")
            abrirPestana("PRODUCTOS")
            compose.onNodeWithContentDescription("Agregar $antiparasitario al carrito").performScrollTo().performClick()
            abrirPestana("CARRITO")
            compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
        } finally {
            escenario.close()
        }

        grafo.reiniciarGrafo()
        escenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            compose.onNodeWithText("Clientes registrados: 1").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Pedidos confirmados: 1").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Seleccionado: Ana de prueba (ana@example.cl)").performScrollTo().assertIsDisplayed()
            abrirPestana("CARRITO")
            compose.onNodeWithText("Seleccionado: Ana de prueba (ana@example.cl)").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Unidades en el carrito: 1").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Existencias disponibles: 6").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Total: \$7.021 CLP").performScrollTo().assertIsDisplayed()
            abrirPestana("PEDIDOS")
            compose.onNodeWithText("PED-001").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Ver detalle de PED-001").performScrollTo().performClick()
            compose.onNodeWithText("Cantidad: 4").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("IVA (19%): \$4.036 CLP").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Total: \$25.276 CLP").performScrollTo().assertIsDisplayed()

            // La confirmación del carrito restaurado registra un segundo pedido sin duplicar el anterior.
            abrirPestana("CARRITO")
            compose.onNodeWithText("Confirmar pedido").performScrollTo().performClick()
            compose.onNodeWithText("Pedido PED-002 confirmado.").performScrollTo().assertIsDisplayed()
            abrirPestana("PEDIDOS")
            compose.onAllNodes(hasText("PED-001")).assertCountEquals(1)
            compose.onAllNodes(hasText("PED-002")).assertCountEquals(1)
        } finally {
            escenario.close()
        }
    }

    private fun filaCliente() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
        hasText("Ana de prueba") and hasText("ana@example.cl")

    private fun registrarCliente() {
        editar("Nombre", "Ana de prueba")
        editar("Correo electrónico", "ana@example.cl")
        closeSoftKeyboard()
        compose.onNodeWithText("Guardar cliente").performScrollTo().performClick()
        compose.onNode(hasText("Cliente registrado.") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("Aceptar") and hasAnyAncestor(isDialog())).performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    private fun seleccionarCliente() {
        compose.onNode(filaCliente()).performScrollTo().performClick()
        compose.onNodeWithText("Seleccionado: Ana de prueba (ana@example.cl)").performScrollTo().assertIsDisplayed()
    }

    private fun comprarAntiparasitario(cantidad: String) {
        abrirPestana("PRODUCTOS")
        compose.onNodeWithContentDescription("Agregar $antiparasitario al carrito").performScrollTo().performClick()
        abrirPestana("CARRITO")
        compose.onNode(hasSetTextAction() and hasText("Cantidad")).performScrollTo().performTextReplacement(cantidad)
        closeSoftKeyboard()
        compose.onNodeWithText("Aplicar cantidad").performScrollTo().performClick()
        compose.onNodeWithText("Confirmar pedido").performScrollTo().performClick()
        compose.onNodeWithText("Pedido PED-001 confirmado.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("El carrito está vacío. Agrega artículos desde Productos.").assertIsDisplayed()
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.assertIsDisplayed().performClick().assertIsSelected()
    }

    private fun editar(etiqueta: String, texto: String) {
        compose.onNode(hasSetTextAction() and hasText(etiqueta)).performScrollTo().performTextInput(texto)
    }
}

package cl.duoc.veterinariaapp

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Corrección de la limitación L8 (Fase 4B, casos A35 a A38).
 *
 * Causa: el sistema compara el Intent dirigido a la Activity raíz de una tarea existente con el Intent
 * raíz de esa tarea; si no coinciden, inicia otra instancia encima. Con la tarea creada por el enlace,
 * el Intent del ícono agregaba una segunda [MainActivity] sobre la agenda o el detalle. La causa no
 * depende de la finalización del proceso, por lo que estas pruebas la reproducen con el proceso vivo;
 * la recuperación tras finalizar el proceso se comprueba con el procedimiento externo de Fase 4B, ya
 * que la instrumentación se ejecuta en el mismo proceso que la aplicación.
 *
 * Cada prueba parte sin tareas de la aplicación, como un inicio en frío desde el enlace.
 */
@RunWith(AndroidJUnit4::class)
class RaizDeTareaTest {
    private val compose = createEmptyComposeRule()
    private val grafo = GrafoConRepositorio()
    @get:Rule val reglas: RuleChain = RuleChain.outerRule(grafo).around(compose)
    private val paquete = contextoAplicacion.packageName
    private val principal = ComponentName(contextoAplicacion, MainActivity::class.java)

    @Before fun preparar() {
        compose.registerIdlingResource(grafo.despachador)
        grafo.sembrarPedidos()
        cerrarTareas()
    }

    @After fun cerrar() = cerrarTareas()

    /** A35: el enlace con la aplicación cerrada crea una sola tarea cuya raíz es el Intent del ícono. */
    @Test fun elEnlaceConLaAplicacionCerradaCreaLaTareaConLaRaizDelLanzador() {
        enviarEnlace()
        val instancia = esperarHistorial()
        val raices = tareas().filter { it.baseIntent.component == principal }
        assertEquals("Una sola tarea de la aplicación", 1, raices.size)
        val raiz = raices.single().baseIntent
        assertEquals(Intent.ACTION_MAIN, raiz.action)
        assertEquals(setOf(Intent.CATEGORY_LAUNCHER), raiz.categories)
        assertNull("La raíz no contiene la URI del enlace", raiz.data)
        assertTrue("La raíz equivale al Intent del ícono", raiz.filterEquals(Intent.makeMainActivity(principal)))
        assertSame(instancia, actividadReanudada())
        assertEquals(1, vivas().count { it is MainActivity })
    }

    /** A36: tarea creada por el enlace, agenda abierta; el ícono la recupera sin otra MainActivity. */
    @Test fun elIconoConLaAgendaAbiertaRecuperaLaTareaSinDuplicarMainActivity() {
        enviarEnlace()
        val instancia = esperarHistorial()
        abrirPestana("AGENDA")
        compose.onNodeWithTag("abrir_agenda").performScrollTo().performClick()
        val agenda = esperarReanudada<AgendaActivity>()

        pulsarIcono()
        assertSame("Se recupera la misma agenda", agenda, actividadReanudada())
        assertEquals("Una sola MainActivity", 1, vivas().count { it is MainActivity })
        assertTrue("La MainActivity original sigue en la tarea", vivas().any { it === instancia })
    }

    /** A37: tarea creada por el enlace, detalle abierto; el ícono lo recupera sin otra MainActivity. */
    @Test fun elIconoConElDetalleAbiertoRecuperaLaTareaSinDuplicarMainActivity() {
        enviarEnlace()
        val instancia = esperarHistorial()
        compose.desplazarHistorialHasta(hasText("Abrir pedido PED-001"))
        compose.onNodeWithText("Abrir pedido PED-001").performScrollTo().performClick()
        val detalle = esperarReanudada<DetallePedidoActivity>()

        pulsarIcono()
        assertSame("Se recupera el mismo detalle", detalle, actividadReanudada())
        assertEquals("Una sola MainActivity", 1, vivas().count { it is MainActivity })
        assertTrue("La MainActivity original sigue en la tarea", vivas().any { it === instancia })
    }

    /** A38: el Intent de inicio de tarea del receptor es el del ícono y no contiene datos del emisor. */
    @Test fun elInicioDeTareaEsElIntentDelLanzadorSinDatosDelEmisor() {
        val inicio = inicioDeTareaPrincipal(contextoAplicacion)
        assertEquals(principal, inicio.component)
        assertEquals(Intent.ACTION_MAIN, inicio.action)
        assertEquals(setOf(Intent.CATEGORY_LAUNCHER), inicio.categories)
        assertNull(inicio.data)
        assertNull(inicio.extras)
        assertNull(inicio.clipData)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, inicio.flags)
        assertTrue(inicio.filterEquals(Intent.makeMainActivity(principal)))
    }

    /** Intent implícito como el de otra aplicación; se limita al paquete para no abrir el selector. */
    private fun enviarEnlace() {
        contextoAplicacion.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(ENLACE_HISTORIAL))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(paquete)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /**
     * Pasa a la pantalla de inicio y envía el Intent que emite el ícono del lanzador
     * (`MAIN`/`LAUNCHER`, `NEW_TASK` | `RESET_TASK_IF_NEEDED`). Espera hasta que una Activity propia
     * vuelva a estar reanudada.
     */
    private fun pulsarIcono() {
        contextoAplicacion.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() == null }
        contextoAplicacion.startActivity(
            Intent.makeMainActivity(principal)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        )
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() != null }
        // Margen para que una eventual segunda MainActivity complete su creación.
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(1_000)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun esperarHistorial(): MainActivity {
        val instancia = esperarReanudada<MainActivity>()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Historial de pedidos")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("pestana_PEDIDOS").assertIsSelected()
        return instancia
    }

    private inline fun <reified T : Activity> esperarReanudada(): T {
        compose.waitUntil(timeoutMillis = 10_000) { actividadReanudada() is T }
        return actividadReanudada() as T
    }

    private fun abrirPestana(destino: String) {
        val pestana = compose.onNodeWithTag("pestana_$destino")
        if (!pestana.isDisplayed()) pestana.performScrollTo()
        pestana.performClick().assertIsSelected()
    }

    private fun vivas(): List<Activity> {
        val lista = mutableListOf<Activity>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val registro = ActivityLifecycleMonitorRegistry.getInstance()
            for (etapa in listOf(Stage.PRE_ON_CREATE, Stage.CREATED, Stage.STARTED, Stage.RESUMED, Stage.PAUSED, Stage.STOPPED, Stage.RESTARTED)) {
                lista += registro.getActivitiesInStage(etapa)
            }
        }
        return lista
    }

    private fun tareas(): List<ActivityManager.RecentTaskInfo> =
        contextoAplicacion.getSystemService(ActivityManager::class.java).appTasks.mapNotNull { it.taskInfo }

    /** Finaliza y retira las tareas de la aplicación para que cada caso parta de un inicio en frío. */
    private fun cerrarTareas() {
        contextoAplicacion.getSystemService(ActivityManager::class.java).appTasks.forEach { it.finishAndRemoveTask() }
        compose.waitUntil(timeoutMillis = 10_000) { vivas().isEmpty() }
    }
}

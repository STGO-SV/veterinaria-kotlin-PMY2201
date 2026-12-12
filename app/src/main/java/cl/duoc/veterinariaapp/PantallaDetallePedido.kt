package cl.duoc.veterinariaapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.duoc.veterinariaapp.datos.DetalleLineaPedido
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.utilidades.pesos
import java.time.format.DateTimeFormatter

private val formatoFechaDetalle = DateTimeFormatter.ofPattern("dd/MM/uuuu")

/** Ancho máximo del contenido; en pantallas amplias el detalle se centra en lugar de estirarse. */
private val anchoMaximoDetalle = 640.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PantallaDetallePedido(
    estado: EstadoDetallePedido,
    mensajes: SnackbarHostState,
    volver: () -> Unit,
    reintentar: () -> Unit,
    compartir: (Pedido) -> Unit,
    cambiarEstado: (EstadoPedido) -> Unit = {}
) {
    Scaffold(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.titulo_detalle_pedido), Modifier.semantics { heading() })
                },
                navigationIcon = {
                    IconButton(onClick = volver, modifier = Modifier.testTag("detalle_volver")) {
                        Icon(painterResource(R.drawable.ic_volver), stringResource(R.string.volver))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(mensajes) }
    ) { espacio ->
        when (estado) {
            EstadoDetallePedido.Cargando -> Cargando(Modifier.padding(espacio))
            is EstadoDetallePedido.Cargado -> DetalleCargado(estado.pedido, espacio, compartir, cambiarEstado)
            EstadoDetallePedido.IdentificadorAusente ->
                Problema(stringResource(R.string.detalle_sin_identificador), espacio, volver)
            EstadoDetallePedido.IdentificadorInvalido ->
                Problema(stringResource(R.string.detalle_identificador_invalido), espacio, volver)
            is EstadoDetallePedido.Inexistente ->
                Problema(stringResource(R.string.detalle_inexistente, estado.idPedido), espacio, volver)
            is EstadoDetallePedido.Error ->
                Problema(stringResource(R.string.detalle_error, estado.idPedido), espacio, volver, reintentar)
        }
    }
}

@Composable
private fun Cargando(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp).testTag("detalle_cargando"),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.cargando_pedido), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun Problema(mensaje: String, espacio: PaddingValues, volver: () -> Unit, reintentar: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize().padding(espacio).padding(16.dp), contentAlignment = Alignment.TopCenter) {
        Card(Modifier.widthIn(max = anchoMaximoDetalle).fillMaxWidth().testTag("detalle_problema")) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    mensaje,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error
                )
                if (reintentar != null) {
                    Button(onClick = reintentar, Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.reintentar_consulta))
                    }
                }
                OutlinedButton(onClick = volver, Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.volver_historial))
                }
            }
        }
    }
}

@Composable
private fun DetalleCargado(pedido: Pedido, espacio: PaddingValues, compartir: (Pedido) -> Unit, cambiarEstado: (EstadoPedido) -> Unit) {
    val promocional = pedido.importes.descuentoPromocional > 0
    val anchoContenido = Modifier.widthIn(max = anchoMaximoDetalle).fillMaxWidth()
    // Una sola lista diferida desplazable: encabezado, líneas e importes son elementos de la misma lista.
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("detalle_pedido"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = espacio.calculateTopPadding() + 8.dp,
            bottom = espacio.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "encabezado") { Encabezado(pedido, anchoContenido, compartir) }
        item(key = "estado") { EstadoDelPedido(pedido.estado, anchoContenido, cambiarEstado) }
        item(key = "titulo_lineas") {
            Box(anchoContenido) { Titulo(R.string.lineas_pedido) }
        }
        itemsIndexed(pedido.detalle, key = { posicion, _ -> "linea_$posicion" }) { posicion, detalle ->
            Linea(posicion, detalle, mostrarDescuento = !promocional, modifier = anchoContenido)
        }
        item(key = "importes") { Importes(pedido, anchoContenido) }
    }
}

@Composable
private fun Encabezado(pedido: Pedido, modifier: Modifier, compartir: (Pedido) -> Unit) {
    Card(
        modifier.testTag("detalle_encabezado"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.pedido_titulo, pedido.idPedido),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge
            )
            Text(stringResource(R.string.fecha_confirmacion, pedido.fecha.format(formatoFechaDetalle)))
            Text(stringResource(R.string.cliente_pedido, pedido.cliente.nombre))
            Text(stringResource(R.string.importes_historicos), style = MaterialTheme.typography.bodySmall)
            val descripcion = stringResource(R.string.compartir_pedido_descripcion, pedido.idPedido)
            Button(
                onClick = { compartir(pedido) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("detalle_compartir")
                    .semantics { contentDescription = descripcion },
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding
            ) {
                Icon(painterResource(R.drawable.ic_compartir), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.compartir_pedido))
            }
            Text(stringResource(R.string.compartir_aviso_privacidad), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Estado del pedido y controles de transición (Fase 5). Solo se ofrecen las transiciones permitidas:
 * avanzar al estado siguiente y cancelar mientras el pedido no sea terminal. El repositorio vuelve a
 * validar la transición al aplicarla.
 */
@Composable
private fun EstadoDelPedido(estado: EstadoPedido, modifier: Modifier, cambiarEstado: (EstadoPedido) -> Unit) {
    Card(modifier.testTag("detalle_estado")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.estado_pedido, stringResource(estado.etiqueta())),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium
            )
            val siguiente = estado.siguiente
            if (siguiente != null) {
                Button(onClick = { cambiarEstado(siguiente) }, Modifier.heightIn(min = 48.dp).testTag("detalle_avanzar")) {
                    Text(stringResource(R.string.avanzar_estado, stringResource(siguiente.etiqueta())))
                }
            }
            if (!estado.terminal) {
                OutlinedButton(
                    onClick = { cambiarEstado(EstadoPedido.CANCELADO) },
                    Modifier.heightIn(min = 48.dp).testTag("detalle_cancelar")
                ) {
                    Text(stringResource(R.string.cancelar_pedido))
                }
            } else {
                Text(stringResource(R.string.estado_terminal), style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(R.string.aviso_estado_local), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Linea(posicion: Int, detalle: DetalleLineaPedido, mostrarDescuento: Boolean, modifier: Modifier) {
    val (linea, importes) = detalle
    Card(modifier.testTag("detalle_linea_$posicion")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(linea.producto.nombre, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.categoria_linea, linea.producto.categoria.etiqueta))
            Text(stringResource(R.string.cantidad_precio_linea, linea.cantidad, pesos(linea.producto.precio)))
            Text(stringResource(R.string.subtotal_linea, pesos(importes.subtotal)))
            if (mostrarDescuento && importes.descuento > 0) {
                Text(stringResource(R.string.descuento_cantidad_pedido, pesos(importes.descuento)))
            }
        }
    }
}

@Composable
private fun Importes(pedido: Pedido, modifier: Modifier) {
    val importes = pedido.importes
    Card(modifier.testTag("detalle_importes")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Titulo(R.string.importes_pedido)
            Text(stringResource(R.string.subtotal, pesos(importes.subtotal)))
            val descuento = if (importes.descuentoPromocional > 0) {
                R.string.descuento_promocional_pedido
            } else {
                R.string.descuento_aplicado_pedido
            }
            Text(stringResource(descuento, pesos(importes.descuento)))
            Text(stringResource(R.string.iva_tasa, porcentaje(pedido.tasaImpuesto), pesos(importes.impuesto)))
            HorizontalDivider()
            Text(stringResource(R.string.total, pesos(importes.total)), style = MaterialTheme.typography.titleMedium)
        }
    }
}

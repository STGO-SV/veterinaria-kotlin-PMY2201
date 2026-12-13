package cl.duoc.veterinariaapp

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.utilidades.pesos
import cl.duoc.veterinariaapp.utilidades.rangoCantidadArticulos

@Composable
internal fun SeccionClientes(
    estado: EstadoRegistro,
    aviso: Aviso?,
    editar: ((FormularioCliente) -> FormularioCliente) -> Unit,
    editarTelefono: (String) -> Unit,
    guardar: () -> Unit,
    seleccionar: (Cliente) -> Unit
) {
    Titulo(R.string.registrar_cliente)
    val formulario = estado.formulario
    Campo(R.string.nombre_cliente, formulario.nombre, { nombre -> editar { it.copy(nombre = nombre) } })
    Campo(R.string.correo_cliente, formulario.correo, { correo -> editar { it.copy(correo = correo) } }, teclado = KeyboardType.Email)
    OutlinedTextField(
        value = formulario.telefono,
        onValueChange = editarTelefono,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.telefono_cliente)) },
        leadingIcon = { Text(stringResource(R.string.prefijo_telefono_cliente)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
    Campo(R.string.direccion_cliente, formulario.direccion, { direccion -> editar { it.copy(direccion = direccion) } })
    val foco = LocalFocusManager.current
    Button(onClick = {
        foco.clearFocus()
        guardar()
    }) {
        Text(stringResource(R.string.guardar_cliente))
    }
    aviso?.takeUnless { it.recurso == R.string.cliente_registrado }?.let { Mensaje(it) }

    Titulo(R.string.elegir_cliente)
    val seleccionado = estado.clienteSeleccionado
    if (seleccionado != null) {
        Text(stringResource(R.string.cliente_seleccionado, seleccionado.nombre, seleccionado.correo))
    } else {
        Text(stringResource(if (estado.datos.clientes.isEmpty()) R.string.sin_clientes else R.string.sin_seleccion))
    }
    Column(Modifier.selectableGroup()) {
        for (cliente in estado.datos.clientes) {
            val activo = cliente == seleccionado
            Row(
                Modifier.fillMaxWidth().selectable(activo, role = Role.RadioButton) { seleccionar(cliente) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RadioButton(selected = activo, onClick = null)
                Column {
                    Text(cliente.nombre, style = MaterialTheme.typography.titleSmall)
                    Text(cliente.correo, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
internal fun SeccionProductos(
    catalogo: CatalogoClinica,
    aviso: Aviso?,
    confirmando: Boolean,
    agregar: (Producto) -> Unit,
    guardar: (String, CategoriaProducto, String, String) -> Unit
) {
    var mostrarFormulario by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { mostrarFormulario = !mostrarFormulario }) {
        Text(stringResource(if (mostrarFormulario) R.string.ocultar_formulario else R.string.registrar_producto))
    }
    val formulario = rememberSaveableStateHolder()
    if (mostrarFormulario) {
        formulario.SaveableStateProvider("producto") { FormularioProducto(guardar) }
    }
    aviso?.let { Mensaje(it) }
    Titulo(R.string.catalogo)
    for (producto in catalogo.productos) {
        val disponibles = catalogo.existencias[producto] ?: 0L
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(producto.nombre, style = MaterialTheme.typography.titleMedium)
                Text(producto.categoria.etiqueta)
                Text(stringResource(R.string.precio_neto, pesos(producto.precio)))
                Text(stringResource(R.string.existencias, disponibles))
                val etiqueta = stringResource(R.string.agregar_articulo, producto.nombre)
                TextButton(
                    onClick = { agregar(producto) },
                    enabled = !confirmando && disponibles > 0L,
                    modifier = Modifier.semantics { contentDescription = etiqueta }
                ) {
                    Text(stringResource(R.string.agregar))
                }
            }
        }
    }

}

@Composable
private fun FormularioProducto(guardar: (String, CategoriaProducto, String, String) -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var categoria by rememberSaveable { mutableStateOf(CategoriaProducto.entries.first()) }
    var precio by rememberSaveable { mutableStateOf("") }
    var stock by rememberSaveable { mutableStateOf("") }
    var categoriasAbiertas by remember { mutableStateOf(false) }
    Campo(R.string.nombre_producto, nombre, { nombre = it })
    Column {
        OutlinedButton(onClick = { categoriasAbiertas = true }) {
            Text(stringResource(R.string.categoria_actual, categoria.etiqueta))
        }
        DropdownMenu(expanded = categoriasAbiertas, onDismissRequest = { categoriasAbiertas = false }) {
            for (opcion in CategoriaProducto.entries) {
                DropdownMenuItem(text = { Text(opcion.etiqueta) }, onClick = {
                    categoria = opcion
                    categoriasAbiertas = false
                })
            }
        }
    }
    Campo(R.string.precio_producto, precio, { precio = it }, teclado = KeyboardType.Number)
    Campo(R.string.stock_producto, stock, { stock = it }, teclado = KeyboardType.Number)
    val foco = LocalFocusManager.current
    Button(onClick = {
        foco.clearFocus()
        guardar(nombre, categoria, precio, stock)
    }) {
        Text(stringResource(R.string.guardar_producto))
    }
}

@Composable
internal fun SeccionCarrito(
    estado: EstadoRegistro,
    existencias: Map<Producto, Long>,
    aviso: Aviso?,
    modificar: (Producto, String) -> Unit,
    quitar: (Producto) -> Unit,
    vaciar: () -> Unit,
    confirmar: () -> Unit
) {
    Titulo(R.string.revisar_pedido)
    Text(stringResource(R.string.compra_simulada))
    val cliente = estado.clienteSeleccionado
    Text(
        if (cliente == null) stringResource(R.string.elegir_cliente_en_clientes)
        else stringResource(R.string.cliente_seleccionado, cliente.nombre, cliente.correo)
    )
    val carrito = estado.datos.carrito
    if (carrito.lineas.isEmpty()) {
        Text(stringResource(R.string.carrito_vacio))
        aviso?.let { Mensaje(it) }
        return
    }

    for (linea in carrito.lineas) {
        key(linea.producto.nombre, linea.producto.categoria) {
            val disponibles = existencias[linea.producto] ?: 0L
            LineaCarrito(
                linea, disponibles, carrito.importesPorProducto[linea.producto], estado.confirmando,
                modificar = { modificar(linea.producto, it) }, quitar = { quitar(linea.producto) }
            )
        }
    }
    val importes = carrito.importes
    if (importes != null) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.subtotal, pesos(importes.subtotal)))
                Text(stringResource(R.string.descuento, pesos(importes.descuento)))
                Text(stringResource(R.string.iva, pesos(importes.impuesto)))
                Text(stringResource(R.string.total, pesos(importes.total)), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    aviso?.let { Mensaje(it) }
    Button(onClick = confirmar, enabled = !estado.confirmando && cliente != null && importes != null) {
        Text(stringResource(if (estado.confirmando) R.string.confirmando else R.string.confirmar))
    }
    OutlinedButton(onClick = vaciar, enabled = !estado.confirmando) {
        Text(stringResource(R.string.vaciar_carrito))
    }
}

@Composable
private fun LineaCarrito(
    linea: LineaPedido,
    disponibles: Long,
    importes: ImportesLinea?,
    confirmando: Boolean,
    modificar: (String) -> Unit,
    quitar: () -> Unit
) {
    val producto = linea.producto
    val cantidadAplicada = linea.cantidad.toString()
    var cantidad by rememberSaveable(linea.cantidad) { mutableStateOf(cantidadAplicada) }
    val foco = LocalFocusManager.current
    fun aplicarCantidad(solicitada: String) {
        cantidad = cantidadAplicada
        foco.clearFocus()
        modificar(solicitada)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(producto.nombre, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.precio_neto, pesos(producto.precio)))
            Text(stringResource(R.string.cantidad_en_carrito, linea.cantidad))
            Text(stringResource(R.string.existencias, disponibles))
            DesgloseLinea(importes)
            // Validación en tiempo real (Fase 7) con las mismas reglas que el carrito: de 1 a 100 unidades
            // por artículo y sin superar las existencias. «Aplicar» sigue disponible: el repositorio valida
            // de nuevo y, si rechaza, el diálogo existente explica el motivo y el carrito no cambia.
            val solicitada = cantidad.trim().toIntOrNull()
            val errorCantidad = when {
                cantidad == cantidadAplicada -> null
                solicitada == null || solicitada !in rangoCantidadArticulos -> stringResource(R.string.error_cantidad)
                solicitada > disponibles -> stringResource(R.string.cantidad_supera_existencias, disponibles)
                else -> null
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val disminuir = stringResource(R.string.disminuir, producto.nombre)
                OutlinedButton(
                    onClick = { aplicarCantidad((linea.cantidad - 1).toString()) },
                    enabled = !confirmando && linea.cantidad > rangoCantidadArticulos.first,
                    modifier = Modifier.semantics { contentDescription = disminuir }
                ) { Text(stringResource(R.string.menos)) }
                Campo(
                    R.string.cantidad, cantidad, { cantidad = it },
                    modifier = Modifier.weight(1f).testTag("cantidad_${producto.nombre}"),
                    teclado = KeyboardType.Number, enabled = !confirmando, error = errorCantidad
                )
                val aumentar = stringResource(R.string.aumentar, producto.nombre)
                OutlinedButton(
                    onClick = { aplicarCantidad((linea.cantidad + 1).toString()) },
                    enabled = !confirmando && linea.cantidad < rangoCantidadArticulos.last &&
                        linea.cantidad.toLong() < disponibles,
                    modifier = Modifier.semantics { contentDescription = aumentar }
                ) { Text(stringResource(R.string.mas)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { aplicarCantidad(cantidad) },
                    enabled = !confirmando && cantidad != cantidadAplicada
                ) { Text(stringResource(R.string.aplicar_cantidad)) }
                val etiquetaQuitar = stringResource(R.string.quitar_articulo, producto.nombre)
                TextButton(
                    onClick = quitar, enabled = !confirmando,
                    modifier = Modifier.semantics { contentDescription = etiquetaQuitar }
                ) { Text(stringResource(R.string.quitar)) }
            }
        }
    }
}

@Composable
private fun DesgloseLinea(importes: ImportesLinea?) {
    if (importes == null) {
        Text(stringResource(R.string.desglose_no_disponible))
        return
    }
    val estadoDescuento = if (importes.aplicaDescuento) R.string.descuento_aplicado else R.string.descuento_no_aplica
    Text(stringResource(R.string.subtotal_linea, pesos(importes.subtotal)))
    Text(stringResource(R.string.descuento_por_mayor, stringResource(estadoDescuento)))
    Text(stringResource(R.string.importe_descuento_linea, pesos(importes.descuento)))
    Text(stringResource(R.string.neto_linea, pesos(importes.neto)))
}

@Composable
private fun Campo(
    @StringRes etiqueta: Int,
    valor: String,
    editar: (String) -> Unit,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    error: String? = null
) {
    OutlinedTextField(
        value = valor, onValueChange = editar, modifier = modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(stringResource(etiqueta)) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = teclado)
    )
}

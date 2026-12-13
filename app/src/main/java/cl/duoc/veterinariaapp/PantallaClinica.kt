package cl.duoc.veterinariaapp

import androidx.annotation.StringRes
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.veterinariaapp.datos.ResumenClinica

private enum class Seccion(
    @param:StringRes val titulo: Int,
    @param:DrawableRes val icono: Int
) {
    CLIENTES(R.string.clientes, R.drawable.ic_clientes),
    PRODUCTOS(R.string.productos, R.drawable.ic_productos),
    CARRITO(R.string.carrito, R.drawable.ic_carrito),
    PEDIDOS(R.string.pedidos, R.drawable.ic_pedidos),
    AGENDA(R.string.agenda_titulo, R.drawable.ic_agenda)
}

private enum class ConsultaSeccion(
    @param:StringRes val carga: Int,
    @param:StringRes val error: Int
) {
    RESUMEN(R.string.cargando_resumen, R.string.error_carga_resumen),
    HISTORIAL(R.string.cargando_historial, R.string.error_carga_historial),
    CATALOGO(R.string.cargando_catalogo, R.string.error_carga_catalogo)
}

private val coloresClaros = lightColorScheme(
    primary = Color(0xFF1B614D), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5ECE2), onPrimaryContainer = Color(0xFF123F32),
    background = Color(0xFFF7FAF8), surface = Color(0xFFF7FAF8), onSurface = Color(0xFF172C25)
)

private val coloresOscuros = darkColorScheme(
    primary = Color(0xFFA3D8C3), onPrimary = Color(0xFF00392B),
    primaryContainer = Color(0xFF245143), onPrimaryContainer = Color(0xFFE0F3EA),
    background = Color(0xFF101C17), surface = Color(0xFF101C17), onSurface = Color(0xFFE4EFE9)
)

/** Tema compartido por las Activities de la aplicación: esquema claro u oscuro según el sistema. */
@Composable
internal fun TemaClinica(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) coloresOscuros else coloresClaros, content = contenido)
}

/**
 * Pantalla principal. [solicitudExterna] es la solicitud recibida por [MainActivity] que todavía no
 * se ha aplicado; se aplica una sola vez y se notifica con [solicitudAtendida]. Una solicitud solo
 * cambia la sección visible: no invoca operaciones de los ViewModels.
 */
@Composable
internal fun RutaClinica(
    inicio: MainViewModel,
    registro: RegistroViewModel,
    consulta: ConsultaViewModel,
    solicitudExterna: SolicitudExterna = SolicitudExterna.Ninguna,
    solicitudAtendida: () -> Unit = {},
    abrirDetalle: (String) -> Unit = {},
    abrirAgenda: () -> Unit = {},
    solicitudClientes: Boolean = false,
    clientesAtendida: () -> Unit = {}
) {
    val estadoInicio by inicio.estado.collectAsStateWithLifecycle()
    val estadoRegistro by registro.estado.collectAsStateWithLifecycle()
    val estadoConsulta by consulta.estado.collectAsStateWithLifecycle()
    val aviso = estadoConsulta.aviso ?: estadoRegistro.aviso
    PantallaClinica(
        solicitudExterna = solicitudExterna,
        solicitudAtendida = solicitudAtendida,
        solicitudClientes = solicitudClientes,
        clientesAtendida = clientesAtendida,
        resumen = estadoInicio.resumen,
        error = estadoRegistro.errorPendiente ?: estadoConsulta.errorPendiente,
        reconocerError = {
            if (estadoRegistro.errorPendiente != null) registro.reconocerError() else consulta.reconocerError()
        },
        mostrarRegistroExitoso = aviso?.recurso == R.string.cliente_registrado,
        aceptarRegistro = registro::aceptarRegistroCliente,
        activarConsultas = { seccion ->
            inicio.mostrarResumen(seccion == Seccion.CLIENTES)
            registro.mostrarHistorial(seccion == Seccion.PEDIDOS)
            consulta.mostrarCatalogo(seccion == Seccion.PRODUCTOS)
        },
        historial = { seccionPedidos(estadoRegistro.datos.pedidos, abrirDetalle) },
        progreso = { seccion ->
            when (seccion) {
                Seccion.CLIENTES -> ProgresoConsulta(ConsultaSeccion.RESUMEN, estadoInicio.fase, inicio::actualizarResumen)
                Seccion.PEDIDOS -> ProgresoConsulta(ConsultaSeccion.HISTORIAL, estadoRegistro.faseHistorial, registro::actualizarHistorial)
                Seccion.PRODUCTOS -> if (estadoConsulta.fase == FaseConsulta.CARGANDO || estadoConsulta.fase == FaseConsulta.ERROR) {
                    ProgresoConsulta(ConsultaSeccion.CATALOGO, estadoConsulta.fase, consulta::actualizarCatalogo)
                }
                else -> Unit
            }
        }
    ) { seccion ->
        when (seccion) {
            Seccion.CLIENTES -> SeccionClientes(
                estadoRegistro, aviso, registro::editarCliente, registro::editarTelefono,
                guardar = {
                    consulta.limpiarAviso()
                    registro.registrarCliente()
                },
                seleccionar = { cliente ->
                    consulta.limpiarAviso()
                    registro.seleccionarCliente(cliente)
                }
            )
            Seccion.PRODUCTOS -> SeccionProductos(
                estadoConsulta.catalogo, aviso, estadoRegistro.confirmando,
                agregar = { producto ->
                    consulta.limpiarAviso()
                    registro.agregarProducto(producto)
                },
                guardar = { nombre, categoria, precio, stock ->
                    if (!estadoRegistro.confirmando) {
                        registro.limpiarAviso()
                        consulta.registrarProducto(nombre, categoria, precio, stock)
                    }
                }
            )
            Seccion.CARRITO -> SeccionCarrito(
                estadoRegistro, estadoConsulta.catalogo.existencias, aviso,
                modificar = { producto, cantidad ->
                    consulta.limpiarAviso()
                    registro.modificarCantidad(producto, cantidad)
                },
                quitar = { producto ->
                    consulta.limpiarAviso()
                    registro.quitarProducto(producto)
                },
                vaciar = {
                    consulta.limpiarAviso()
                    registro.vaciarCarrito()
                },
                confirmar = {
                    consulta.limpiarAviso()
                    registro.confirmarPedido()
                }
            )
            // Fase 7: el historial se compone como LazyColumn en DistribucionHistorial (parámetro historial).
            Seccion.PEDIDOS -> Unit
            Seccion.AGENDA -> {
                Titulo(R.string.agenda_titulo)
                Text(stringResource(R.string.agenda_resumen_seccion))
                Button(
                    onClick = abrirAgenda,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("abrir_agenda")
                ) { Text(stringResource(R.string.agenda_abrir)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PantallaClinica(
    solicitudExterna: SolicitudExterna,
    solicitudAtendida: () -> Unit,
    solicitudClientes: Boolean,
    clientesAtendida: () -> Unit,
    resumen: ResumenClinica,
    error: Aviso?,
    reconocerError: () -> Unit,
    mostrarRegistroExitoso: Boolean,
    aceptarRegistro: () -> Unit,
    activarConsultas: (Seccion) -> Unit,
    progreso: @Composable (Seccion) -> Unit,
    historial: LazyListScope.() -> Unit = {},
    contenido: @Composable (Seccion) -> Unit
) {
    var destino by rememberSaveable { mutableStateOf(Seccion.CLIENTES) }
    var seccion by remember { mutableStateOf(destino) }
    val visibilidad = remember { MutableTransitionState(false).apply { targetState = true } }
    val formularios = rememberSaveableStateHolder()
    val foco = LocalFocusManager.current
    val navegar: (Seccion) -> Unit = { siguiente ->
        if (siguiente != destino) {
            foco.clearFocus(force = true)
            destino = siguiente
            if (siguiente != seccion) visibilidad.targetState = false
        }
    }
    LaunchedEffect(visibilidad) {
        snapshotFlow { visibilidad.isIdle && !visibilidad.currentState && !visibilidad.targetState }
            .collect { oculta ->
                if (oculta) {
                    seccion = destino
                    visibilidad.targetState = true
                }
            }
    }
    val activarConsultasActual by rememberUpdatedState(activarConsultas)
    LaunchedEffect(seccion) { activarConsultasActual(seccion) }
    // El aviso de enlace rechazado se conserva ante recreaciones; la solicitud ya atendida no se repite.
    var enlaceRechazado by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(solicitudExterna) {
        when (solicitudExterna) {
            SolicitudExterna.Ninguna -> return@LaunchedEffect
            is SolicitudExterna.Aceptada -> when (solicitudExterna.destino) {
                DestinoExterno.HISTORIAL_PEDIDOS -> navegar(Seccion.PEDIDOS)
            }
            SolicitudExterna.Rechazada -> enlaceRechazado = true
        }
        solicitudAtendida()
    }
    // Solicitud interna de la agenda (sin clientes registrados): muestra la sección Clientes una vez.
    LaunchedEffect(solicitudClientes) {
        if (solicitudClientes) {
            navegar(Seccion.CLIENTES)
            clientesAtendida()
        }
    }
    TemaClinica {
        if (enlaceRechazado) {
            AlertDialog(
                onDismissRequest = { enlaceRechazado = false },
                title = { Titulo(R.string.enlace_rechazado_titulo) },
                text = { Text(stringResource(R.string.enlace_rechazado)) },
                confirmButton = {
                    TextButton(onClick = { enlaceRechazado = false }) { Text(stringResource(R.string.entendido)) }
                },
                modifier = Modifier.testTag("dialogo_enlace_rechazado")
            )
        }
        if (error != null) {
            DialogoError(error, reconocerError)
        } else if (mostrarRegistroExitoso) {
            AlertDialog(
                onDismissRequest = aceptarRegistro,
                title = { Titulo(R.string.cliente_registrado) },
                confirmButton = {
                    TextButton(onClick = aceptarRegistro) {
                        Text(stringResource(R.string.aceptar_registro_cliente))
                    }
                }
            )
        }
        Scaffold(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding(),
            topBar = {
                Surface(tonalElevation = 2.dp) {
                    Column(Modifier.statusBarsPadding()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Logotipo(Modifier.padding(start = 16.dp))
                            Text(
                                stringResource(R.string.app_name),
                                modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge
                            )
                            MenuSecciones(seccion, navegar)
                        }
                        PestanasClinica(seccion, navegar)
                    }
                }
            }
        ) { espacio ->
            Box(
                modifier = Modifier.fillMaxSize().padding(espacio).testTag("contenido_clinica"),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedVisibility(
                    visibleState = visibilidad,
                    enter = fadeIn(tween(250)),
                    exit = fadeOut(tween(220))
                ) {
                    formularios.SaveableStateProvider(seccion.name) {
                        val interaccion = if (visibilidad.targetState) Modifier else Modifier
                            .semantics { hideFromAccessibility() }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                    }
                                }
                            }
                        val panelResumen: @Composable () -> Unit = {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(stringResource(R.string.descripcion_aplicacion), modifier = Modifier.testTag("descripcion_aplicacion"))
                                Resumen(resumen)
                            }
                        }
                        if (seccion == Seccion.PEDIDOS) {
                            DistribucionHistorial(
                                modifier = interaccion.testTag("seccion_${seccion.name}"),
                                progreso = { progreso(seccion) },
                                resumen = panelResumen,
                                historial = historial
                            )
                        } else {
                            DistribucionClinica(
                                modifier = interaccion.verticalScroll(rememberScrollState())
                                    .testTag("seccion_${seccion.name}").padding(16.dp),
                                progreso = { progreso(seccion) },
                                resumen = panelResumen
                            ) { contenido(seccion) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DistribucionClinica(
    modifier: Modifier,
    progreso: @Composable () -> Unit,
    resumen: @Composable () -> Unit,
    contenido: @Composable () -> Unit
) {
    // Se miden y colocan los mismos nodos al redimensionar, incluidos los campos enfocados.
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.testTag("panel_progreso"), content = { progreso() })
            Box(Modifier.testTag("panel_resumen"), content = { resumen() })
            Column(Modifier.testTag("panel_principal"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                contenido()
            }
        }
    ) { elementos, restricciones ->
        val separacion = 14.dp.roundToPx()
        val separacionPaneles = 24.dp.roundToPx()
        val anchoResumen = 240.dp.roundToPx()
        val dosPaneles = restricciones.maxWidth >= anchoResumen + separacionPaneles + 520.dp.roundToPx()
        val ancho = minOf(
            restricciones.maxWidth,
            if (dosPaneles) anchoResumen + separacionPaneles + 640.dp.roundToPx() else 608.dp.roundToPx()
        )
        val anchoPrincipal = if (dosPaneles) ancho - anchoResumen - separacionPaneles else ancho
        val restriccionesPrincipal = restricciones.copy(minWidth = anchoPrincipal, maxWidth = anchoPrincipal)
        val barra = elementos[0].measure(restriccionesPrincipal)
        val lateral = elementos[1].measure(
            if (dosPaneles) restricciones.copy(minWidth = anchoResumen, maxWidth = anchoResumen)
            else restriccionesPrincipal
        )
        val principal = elementos[2].measure(restriccionesPrincipal)
        val debajoDelProgreso = if (barra.height > 0) barra.height + separacion else 0
        val arribaPrincipal = if (dosPaneles) debajoDelProgreso else debajoDelProgreso + lateral.height + separacion
        val alto = maxOf(arribaPrincipal + principal.height, lateral.height)
        layout(ancho, alto) {
            val inicioPrincipal = if (dosPaneles) anchoResumen + separacionPaneles else 0
            barra.placeRelative(inicioPrincipal, 0)
            lateral.placeRelative(0, if (dosPaneles) 0 else debajoDelProgreso)
            principal.placeRelative(inicioPrincipal, arribaPrincipal)
        }
    }
}

/**
 * Distribución del historial (Fase 7). La lista de pedidos es una LazyColumn con claves estables, por lo
 * que la sección no usa el desplazamiento vertical de [DistribucionClinica] (no se anidan desplazamientos
 * en el mismo eje). Conserva los mismos umbrales: con ancho suficiente, el resumen queda en un panel
 * lateral con desplazamiento propio; en pantallas estrechas, el progreso y el resumen son los primeros
 * elementos de la lista.
 */
@Composable
private fun DistribucionHistorial(
    modifier: Modifier,
    progreso: @Composable () -> Unit,
    resumen: @Composable () -> Unit,
    historial: LazyListScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val dosPaneles = maxWidth - 32.dp >= 240.dp + 24.dp + 520.dp
        val anchoMaximo = if (dosPaneles) 240.dp + 24.dp + 640.dp + 32.dp else 608.dp + 32.dp
        // Una sola LazyColumn en la misma posición para ambas distribuciones: al redimensionar no se
        // recrea la lista y los elementos conservan su estado (por ejemplo, la tarjeta expandida).
        Row(Modifier.widthIn(max = anchoMaximo).fillMaxHeight()) {
            if (dosPaneles) {
                Box(
                    Modifier.width(240.dp + 16.dp).fillMaxHeight().verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, top = 16.dp, bottom = 16.dp).testTag("panel_resumen")
                ) { resumen() }
                Spacer(Modifier.width(24.dp))
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight().testTag("panel_principal"),
                contentPadding = PaddingValues(start = if (dosPaneles) 0.dp else 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "progreso") { Box(Modifier.testTag("panel_progreso")) { progreso() } }
                if (!dosPaneles) {
                    item(key = "resumen") { Box(Modifier.testTag("panel_resumen")) { resumen() } }
                }
                historial()
            }
        }
    }
}

/** Logotipo de la aplicación: el primer plano del ícono adaptativo sobre su color de fondo. */
@Composable
private fun Logotipo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_veterinaria_foreground),
        contentDescription = stringResource(R.string.logotipo),
        modifier = modifier.size(40.dp).clip(CircleShape)
            .background(colorResource(R.color.veterinaria_launcher_background)).testTag("logotipo")
    )
}

@Composable
private fun PestanasClinica(seccion: Seccion, navegar: (Seccion) -> Unit) {
    val etiquetas = Seccion.entries.map { AnnotatedString(stringResource(it.titulo)) }
    val estilo = MaterialTheme.typography.labelLarge
    val medidor = rememberTextMeasurer()
    val relleno = 8.dp
    val densidad = LocalDensity.current
    val anchoMinimo = with(densidad) {
        val anchoTexto = etiquetas.maxOf { medidor.measure(it, style = estilo, softWrap = false, maxLines = 1).size.width }
        maxOf(48.dp.roundToPx(), anchoTexto + relleno.roundToPx() * 2)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pestanas: @Composable () -> Unit = {
            Seccion.entries.forEach { opcion ->
                Tab(
                    selected = seccion == opcion,
                    onClick = { navegar(opcion) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("pestana_${opcion.name}")
                ) {
                    Text(
                        etiquetas[opcion.ordinal],
                        modifier = Modifier.padding(horizontal = relleno, vertical = 4.dp),
                        style = estilo,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }
        }
        if (constraints.maxWidth / Seccion.entries.size >= anchoMinimo) {
            PrimaryTabRow(selectedTabIndex = seccion.ordinal, modifier = Modifier.testTag("pestanas_fijas"), tabs = pestanas)
        } else {
            PrimaryScrollableTabRow(
                selectedTabIndex = seccion.ordinal,
                modifier = Modifier.testTag("pestanas_desplazables"),
                edgePadding = 0.dp,
                tabs = pestanas
            )
        }
    }
}

@Composable
private fun ProgresoConsulta(tipo: ConsultaSeccion, fase: FaseConsulta?, actualizar: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (fase) {
            FaseConsulta.CARGANDO -> {
                Text(
                    stringResource(tipo.carga),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                LinearProgressIndicator(Modifier.fillMaxWidth().testTag("progreso_${tipo.name}"))
            }
            FaseConsulta.ERROR -> {
                Text(
                    stringResource(tipo.error),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = actualizar) { Text(stringResource(R.string.reintentar_consulta)) }
            }
            else -> TextButton(onClick = actualizar) {
                Text(stringResource(R.string.actualizar_consulta))
            }
        }
    }
}

@Composable
private fun MenuSecciones(seccion: Seccion, navegar: (Seccion) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { abierto = true }) {
            Icon(painterResource(R.drawable.ic_menu), stringResource(R.string.abrir_menu))
        }
        DropdownMenu(
            expanded = abierto,
            onDismissRequest = { abierto = false },
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            for (opcion in Seccion.entries) {
                val activa = opcion == seccion
                DropdownMenuItem(
                    text = { Text(stringResource(opcion.titulo)) },
                    leadingIcon = { Icon(painterResource(opcion.icono), contentDescription = null) },
                    trailingIcon = if (activa) {
                        { Icon(painterResource(R.drawable.ic_seleccion), contentDescription = null) }
                    } else null,
                    onClick = {
                        abierto = false
                        navegar(opcion)
                    },
                    modifier = Modifier.testTag("menu_${opcion.name}").semantics { selected = activa }
                )
            }
        }
    }
}

@Composable
private fun DialogoError(aviso: Aviso, reconocer: () -> Unit) {
    AlertDialog(
        onDismissRequest = reconocer,
        title = { Titulo(R.string.titulo_error) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(aviso.recurso))
                for (faltante in aviso.faltantes) {
                    Text(stringResource(R.string.detalle_faltante, faltante.producto.nombre, faltante.disponible, faltante.requerido))
                }
                if (aviso.faltantes.isNotEmpty()) {
                    Text(stringResource(R.string.corregir_stock))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = reconocer) { Text(stringResource(R.string.entendido)) }
        }
    )
}

@Composable
private fun Resumen(resumen: ResumenClinica) {
    Card(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Titulo(R.string.resumen)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.resumen_clientes, resumen.totalClientes),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall
                )
                Text(
                    stringResource(R.string.resumen_pedidos, resumen.totalPedidos),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                resumen.ultimoCliente?.let { stringResource(R.string.resumen_ultimo, it.nombre) }
                    ?: stringResource(R.string.resumen_sin_cliente)
            )
        }
    }
}

@Composable
internal fun Titulo(@StringRes titulo: Int) {
    Text(
        stringResource(titulo),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
internal fun Mensaje(aviso: Aviso) {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val argumento = aviso.argumento
            Text(if (argumento == null) stringResource(aviso.recurso) else stringResource(aviso.recurso, argumento))

        }
    }
}

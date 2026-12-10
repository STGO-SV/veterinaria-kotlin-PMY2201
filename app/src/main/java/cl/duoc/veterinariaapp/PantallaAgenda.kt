package cl.duoc.veterinariaapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.FiltroCitas
import cl.duoc.veterinariaapp.datos.GrupoCitas
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val localeClinica: Locale = Locale.forLanguageTag("es-CL")
internal val formatoFechaCita: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' uuuu", localeClinica)
internal val formatoHoraCita: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", localeClinica)

/** Ancho máximo del contenido; en pantallas amplias la agenda se centra en lugar de estirarse. */
private val anchoMaximoAgenda = 680.dp

/** Acciones de la pantalla; cada una delega en [AgendaViewModel] o en la Activity. */
internal class AccionesAgenda(
    val volver: () -> Unit = {},
    val irAClientes: () -> Unit = {},
    val reintentar: () -> Unit = {},
    val filtrar: (FiltroCitas) -> Unit = {},
    val nuevaCita: () -> Unit = {},
    val reprogramar: (Cita) -> Unit = {},
    val solicitarAtencion: (Cita) -> Unit = {},
    val solicitarCancelacion: (Cita) -> Unit = {},
    val confirmar: () -> Unit = {},
    val descartarConfirmacion: () -> Unit = {},
    val cerrarFormulario: () -> Unit = {},
    val guardar: () -> Unit = {},
    val elegirCliente: (Cliente) -> Unit = {},
    val editarMascota: (String) -> Unit = {},
    val editarMotivo: (String) -> Unit = {},
    val editarObservaciones: (String) -> Unit = {},
    val elegirFecha: (LocalDate) -> Unit = {},
    val elegirHora: (LocalTime) -> Unit = {},
    val elegirDuracion: (DuracionCita) -> Unit = {},
    val limpiarAviso: () -> Unit = {}
)

internal fun AgendaViewModel.acciones(volver: () -> Unit, irAClientes: () -> Unit) = AccionesAgenda(
    volver, irAClientes, ::reintentar, ::filtrar, ::nuevaCita, ::reprogramar, ::solicitarAtencion,
    ::solicitarCancelacion, ::confirmar, ::descartarConfirmacion, ::cerrarFormulario, ::guardar, ::elegirCliente,
    ::editarMascota, ::editarMotivo, ::editarObservaciones, ::elegirFecha, ::elegirHora, ::elegirDuracion, ::limpiarAviso
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PantallaAgenda(estado: EstadoAgenda, acciones: AccionesAgenda) {
    val formulario = estado.formulario
    // Con el formulario abierto, el retroceso lo cierra (conservando el listado) en lugar de salir.
    BackHandler(enabled = formulario != null, onBack = acciones.cerrarFormulario)
    estado.confirmacion?.let { DialogoConfirmacion(it, acciones) }
    Scaffold(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (formulario == null) R.string.agenda_titulo_actividad else tituloFormulario(formulario)),
                        Modifier.semantics { heading() }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = if (formulario == null) acciones.volver else acciones.cerrarFormulario,
                        modifier = Modifier.testTag("agenda_volver")
                    ) {
                        Icon(painterResource(R.drawable.ic_volver), stringResource(R.string.volver))
                    }
                }
            )
        }
    ) { espacio ->
        Box(Modifier.fillMaxSize().padding(espacio).imePadding(), contentAlignment = Alignment.TopCenter) {
            if (formulario != null) {
                FormularioAgenda(estado, formulario, acciones)
            } else {
                ListadoAgenda(estado, acciones)
            }
        }
    }
}

private fun tituloFormulario(formulario: FormularioCita): Int =
    if (formulario.modo is ModoFormulario.Reprogramar) R.string.agenda_reprogramar_titulo else R.string.agenda_nueva_titulo

@Composable
private fun ListadoAgenda(estado: EstadoAgenda, acciones: AccionesAgenda) {
    // El aviso de resultado se fija sobre el listado para que sea visible aunque la acción se haya
    // realizado sobre una cita alejada del inicio.
    Column(Modifier.widthIn(max = anchoMaximoAgenda).fillMaxSize()) {
        estado.aviso?.let { aviso ->
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) { MensajeAgenda(aviso, acciones.limpiarAviso) }
        }
        ContenidoListado(estado, acciones, Modifier.weight(1f))
    }
}

@Composable
private fun ContenidoListado(estado: EstadoAgenda, acciones: AccionesAgenda, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("agenda_listado"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "encabezado") { Encabezado(estado, acciones) }
        item(key = "filtros") { Filtros(estado.filtro, acciones.filtrar) }
        when (estado.fase) {
            FaseAgenda.CARGANDO -> item(key = "cargando") { CargandoAgenda() }
            FaseAgenda.ERROR -> item(key = "error") { ErrorAgenda(acciones.reintentar) }
            FaseAgenda.LISTA -> {
                val grupos = estado.grupos
                if (grupos.isEmpty()) {
                    item(key = "vacio") {
                        Text(
                            stringResource(if (estado.citas.isEmpty()) R.string.agenda_vacia else R.string.agenda_filtro_vacio),
                            Modifier.fillMaxWidth().testTag("agenda_vacia").semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
                for ((grupo, citas) in grupos) {
                    item(key = "grupo_${grupo.name}") {
                        Text(
                            stringResource(tituloGrupo(grupo), citas.size),
                            Modifier.padding(top = 8.dp).semantics { heading() }.testTag("grupo_${grupo.name}"),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(citas, key = { it.id }) { cita -> TarjetaCita(cita, estado.ahora, estado.operando, acciones) }
                }
            }
        }
    }
}

private fun tituloGrupo(grupo: GrupoCitas): Int = when (grupo) {
    GrupoCitas.PROXIMAS -> R.string.agenda_grupo_proximas
    GrupoCitas.PENDIENTES -> R.string.agenda_grupo_pendientes
    GrupoCitas.HISTORIAL -> R.string.agenda_grupo_historial
}

@Composable
private fun Encabezado(estado: EstadoAgenda, acciones: AccionesAgenda) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.agenda_descripcion))
        if (estado.fase == FaseAgenda.LISTA && estado.clientes.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.agenda_sin_clientes), Modifier.testTag("agenda_sin_clientes"))
                    OutlinedButton(onClick = acciones.irAClientes, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.agenda_ir_a_clientes))
                    }
                }
            }
        } else {
            Button(
                onClick = acciones.nuevaCita,
                enabled = estado.fase == FaseAgenda.LISTA && !estado.operando,
                modifier = Modifier.heightIn(min = 48.dp).testTag("agenda_nueva")
            ) { Text(stringResource(R.string.agenda_nueva)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filtros(filtro: FiltroCitas, filtrar: (FiltroCitas) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.agenda_filtro_titulo), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (opcion in FiltroCitas.entries) {
                FilterChip(
                    selected = opcion == filtro,
                    onClick = { filtrar(opcion) },
                    label = { Text(stringResource(etiquetaFiltro(opcion))) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("agenda_filtro_${opcion.name}")
                )
            }
        }
    }
}

private fun etiquetaFiltro(filtro: FiltroCitas): Int = when (filtro) {
    FiltroCitas.TODAS -> R.string.agenda_filtro_todas
    FiltroCitas.PROGRAMADAS -> R.string.agenda_filtro_programadas
    FiltroCitas.ATENDIDAS -> R.string.agenda_filtro_atendidas
    FiltroCitas.CANCELADAS -> R.string.agenda_filtro_canceladas
}

internal fun etiquetaEstado(estado: EstadoCita): Int = when (estado) {
    EstadoCita.PROGRAMADA -> R.string.agenda_estado_programada
    EstadoCita.ATENDIDA -> R.string.agenda_estado_atendida
    EstadoCita.CANCELADA -> R.string.agenda_estado_cancelada
}

@Composable
private fun TarjetaCita(cita: Cita, ahora: Instant, operando: Boolean, acciones: AccionesAgenda) {
    val inicio = cita.inicio.atZone(ZONA_CLINICA)
    val fin = cita.fin.atZone(ZONA_CLINICA)
    val terminal = cita.estado != EstadoCita.PROGRAMADA
    Card(
        modifier = Modifier.fillMaxWidth().testTag("cita_${cita.id}"),
        colors = if (terminal) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(cita.mascota, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            // El estado se comunica con texto, no solo con el color de la tarjeta.
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (terminal) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    stringResource(R.string.agenda_estado, stringResource(etiquetaEstado(cita.estado))),
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Text(stringResource(R.string.agenda_motivo, cita.motivo))
            Text(stringResource(R.string.agenda_cliente, cita.cliente.nombre))
            Text(stringResource(R.string.agenda_fecha, inicio.format(formatoFechaCita)))
            Text(
                stringResource(
                    R.string.agenda_horario, inicio.format(formatoHoraCita), fin.format(formatoHoraCita), cita.duracion.minutos
                )
            )
            cita.observaciones?.let { Text(stringResource(R.string.agenda_observaciones_valor, it)) }
            if (cita.estado == EstadoCita.PROGRAMADA) {
                val iniciada = !ahora.isBefore(cita.inicio)
                if (!iniciada) {
                    Text(stringResource(R.string.agenda_atencion_futura), style = MaterialTheme.typography.bodySmall)
                }
                AccionesCita(cita, iniciada, operando, acciones)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccionesCita(cita: Cita, iniciada: Boolean, operando: Boolean, acciones: AccionesAgenda) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (iniciada) {
            Button(
                onClick = { acciones.solicitarAtencion(cita) },
                enabled = !operando,
                modifier = Modifier.heightIn(min = 48.dp).testTag("atender_${cita.id}")
            ) { Text(stringResource(R.string.agenda_atender)) }
        }
        OutlinedButton(
            onClick = { acciones.reprogramar(cita) },
            enabled = !operando,
            modifier = Modifier.heightIn(min = 48.dp).testTag("reprogramar_${cita.id}")
        ) { Text(stringResource(R.string.agenda_reprogramar)) }
        TextButton(
            onClick = { acciones.solicitarCancelacion(cita) },
            enabled = !operando,
            modifier = Modifier.heightIn(min = 48.dp).testTag("cancelar_${cita.id}")
        ) { Text(stringResource(R.string.agenda_cancelar)) }
    }
}

@Composable
private fun MensajeAgenda(aviso: AvisoAgenda, cerrar: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("agenda_aviso").semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (aviso.error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val texto = if (aviso.argumento == null) stringResource(aviso.recurso) else stringResource(aviso.recurso, aviso.argumento)
            Text(texto, Modifier.weight(1f).padding(vertical = 12.dp))
            TextButton(onClick = cerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.entendido)) }
        }
    }
}

@Composable
private fun CargandoAgenda() {
    Column(
        Modifier.fillMaxWidth().padding(24.dp).testTag("agenda_cargando"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.agenda_cargando), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun ErrorAgenda(reintentar: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("agenda_error"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.agenda_error_carga),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error
        )
        OutlinedButton(onClick = reintentar, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.reintentar_consulta))
        }
    }
}

@Composable
private fun DialogoConfirmacion(confirmacion: ConfirmacionCita, acciones: AccionesAgenda) {
    val cita = confirmacion.cita
    val hora = cita.inicio.atZone(ZONA_CLINICA)
    val (titulo, texto, boton) = when (confirmacion) {
        is ConfirmacionCita.Atender -> Triple(R.string.agenda_confirmar_atencion_titulo, R.string.agenda_confirmar_atencion, R.string.agenda_atender)
        is ConfirmacionCita.Cancelar -> Triple(R.string.agenda_confirmar_cancelacion_titulo, R.string.agenda_confirmar_cancelacion, R.string.agenda_cancelar)
    }
    AlertDialog(
        onDismissRequest = acciones.descartarConfirmacion,
        title = { Text(stringResource(titulo), Modifier.semantics { heading() }) },
        text = {
            Text(stringResource(texto, cita.mascota, hora.format(formatoFechaCita), hora.format(formatoHoraCita)))
        },
        confirmButton = {
            TextButton(onClick = acciones.confirmar, modifier = Modifier.testTag("confirmar_accion")) { Text(stringResource(boton)) }
        },
        dismissButton = {
            TextButton(onClick = acciones.descartarConfirmacion) { Text(stringResource(R.string.agenda_volver_sin_cambios)) }
        },
        modifier = Modifier.testTag("dialogo_confirmacion")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioAgenda(estado: EstadoAgenda, formulario: FormularioCita, acciones: AccionesAgenda) {
    val errores = estado.erroresVisibles
    val nueva = formulario.modo == ModoFormulario.Nueva
    var eligiendoFecha by rememberSaveable { mutableStateOf(false) }
    var eligiendoHora by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.widthIn(max = anchoMaximoAgenda).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(16.dp).navigationBarsPadding().testTag("agenda_formulario"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (nueva) {
            SelectorCliente(estado.clientes, estado.clienteFormulario, errores[CampoCita.CLIENTE], acciones.elegirCliente)
            Campo(formulario.mascota, acciones.editarMascota, R.string.agenda_campo_mascota, errores[CampoCita.MASCOTA], "campo_mascota")
            Campo(formulario.motivo, acciones.editarMotivo, R.string.agenda_campo_motivo, errores[CampoCita.MOTIVO], "campo_motivo")
        } else {
            Text(formulario.mascota, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.agenda_motivo, formulario.motivo))
            estado.clienteFormulario?.let { Text(stringResource(R.string.agenda_cliente, it.nombre)) }
            Text(stringResource(R.string.agenda_reprogramar_ayuda))
        }
        SelectorFechaHora(
            etiqueta = stringResource(R.string.agenda_campo_fecha),
            valor = formulario.fecha?.format(formatoFechaCita) ?: stringResource(R.string.agenda_sin_elegir),
            error = errores[CampoCita.FECHA],
            boton = stringResource(R.string.agenda_elegir_fecha),
            etiquetaPrueba = "elegir_fecha"
        ) { eligiendoFecha = true }
        SelectorFechaHora(
            etiqueta = stringResource(R.string.agenda_campo_hora),
            valor = formulario.hora?.format(formatoHoraCita) ?: stringResource(R.string.agenda_sin_elegir),
            error = errores[CampoCita.HORA],
            boton = stringResource(R.string.agenda_elegir_hora),
            etiquetaPrueba = "elegir_hora"
        ) { eligiendoHora = true }
        Text(stringResource(R.string.agenda_campo_duracion), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (duracion in DuracionCita.entries) {
                FilterChip(
                    selected = formulario.duracion == duracion,
                    onClick = { acciones.elegirDuracion(duracion) },
                    label = { Text(stringResource(R.string.agenda_minutos, duracion.minutos)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("duracion_${duracion.minutos}")
                        .semantics { role = Role.RadioButton }
                )
            }
        }
        if (nueva) {
            Campo(
                formulario.observaciones, acciones.editarObservaciones, R.string.agenda_campo_observaciones,
                errores[CampoCita.OBSERVACIONES], "campo_observaciones", unaLinea = false
            )
        }
        estado.disponibilidad?.let { disponibilidad ->
            Text(
                stringResource(
                    when (disponibilidad) {
                        Disponibilidad.VERIFICANDO -> R.string.agenda_verificando
                        Disponibilidad.DISPONIBLE -> R.string.agenda_disponible
                        Disponibilidad.OCUPADO -> R.string.agenda_ocupado
                    }
                ),
                Modifier.testTag("agenda_disponibilidad").semantics { liveRegion = LiveRegionMode.Polite },
                color = if (disponibilidad == Disponibilidad.OCUPADO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        // El rechazo de una operación se muestra junto a los botones que la originaron, para que sea
        // visible sin desplazarse al comienzo del formulario.
        estado.aviso?.takeIf { it.error }?.let { MensajeAgenda(it, acciones.limpiarAviso) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = acciones.guardar,
                enabled = !estado.operando,
                modifier = Modifier.heightIn(min = 48.dp).testTag("agenda_guardar")
            ) {
                Text(stringResource(if (nueva) R.string.agenda_registrar else R.string.agenda_confirmar_reprogramacion))
            }
            OutlinedButton(onClick = acciones.cerrarFormulario, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.agenda_descartar))
            }
        }
    }
    if (eligiendoFecha) {
        DialogoFecha(formulario.fecha, estado.ahora.atZone(ZONA_CLINICA).toLocalDate(), { eligiendoFecha = false }) {
            eligiendoFecha = false
            acciones.elegirFecha(it)
        }
    }
    if (eligiendoHora) {
        DialogoHora(formulario.hora, { eligiendoHora = false }) {
            eligiendoHora = false
            acciones.elegirHora(it)
        }
    }
}

@Composable
private fun Campo(
    valor: String,
    editar: (String) -> Unit,
    etiqueta: Int,
    error: Int?,
    etiquetaPrueba: String,
    unaLinea: Boolean = true
) {
    val mensaje = error?.let { stringResource(it) }
    OutlinedTextField(
        value = valor,
        onValueChange = editar,
        label = { Text(stringResource(etiqueta)) },
        isError = error != null,
        supportingText = mensaje?.let { { Text(it) } },
        singleLine = unaLinea,
        minLines = if (unaLinea) 1 else 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag(etiquetaPrueba).semantics { if (mensaje != null) error(mensaje) }
    )
}

@Composable
private fun SelectorFechaHora(
    etiqueta: String,
    valor: String,
    error: Int?,
    boton: String,
    etiquetaPrueba: String,
    abrir: () -> Unit
) {
    val mensaje = error?.let { stringResource(it) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.labelLarge)
        Text(valor, Modifier.testTag("${etiquetaPrueba}_valor"))
        OutlinedButton(
            onClick = abrir,
            modifier = Modifier.heightIn(min = 48.dp).testTag(etiquetaPrueba)
                .semantics { stateDescription = valor; if (mensaje != null) error(mensaje) }
        ) { Text(boton) }
        if (mensaje != null) {
            Text(mensaje, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorCliente(clientes: List<Cliente>, elegido: Cliente?, error: Int?, elegir: (Cliente) -> Unit) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    val mensaje = error?.let { stringResource(it) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { abierto = it }) {
        OutlinedTextField(
            value = elegido?.let { stringResource(R.string.agenda_cliente_opcion, it.nombre, it.correo) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.agenda_campo_cliente)) },
            isError = error != null,
            supportingText = mensaje?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .testTag("campo_cliente").semantics { if (mensaje != null) error(mensaje) }
        )
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            for (cliente in clientes) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.agenda_cliente_opcion, cliente.nombre, cliente.correo)) },
                    onClick = {
                        abierto = false
                        elegir(cliente)
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}

/** Fecha UTC a medianoche con que el DatePicker de Material 3 representa un día. */
private fun LocalDate.milisegundosSelector(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoFecha(actual: LocalDate?, hoy: LocalDate, cerrar: () -> Unit, elegir: (LocalDate) -> Unit) {
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = (actual ?: hoy).milisegundosSelector(),
        selectableDates = object : SelectableDates {
            // Solo hoy y fechas posteriores; la hora pasada de hoy se valida en el formulario.
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= hoy.milisegundosSelector()
            override fun isSelectableYear(year: Int) = year >= hoy.year
        }
    )
    DatePickerDialog(
        onDismissRequest = cerrar,
        confirmButton = {
            TextButton(
                onClick = {
                    estado.selectedDateMillis?.let { elegir(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: cerrar()
                },
                modifier = Modifier.testTag("fecha_aceptar")
            ) { Text(stringResource(R.string.agenda_aceptar)) }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text(stringResource(R.string.agenda_volver_sin_cambios)) } }
    ) {
        DatePicker(state = estado)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoHora(actual: LocalTime?, cerrar: () -> Unit, elegir: (LocalTime) -> Unit) {
    val inicial = actual ?: LocalTime.of(10, 0)
    val estado = rememberTimePickerState(initialHour = inicial.hour, initialMinute = inicial.minute, is24Hour = true)
    var teclado by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(R.string.agenda_elegir_hora), Modifier.semantics { heading() }) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (teclado) TimeInput(state = estado) else TimePicker(state = estado)
                TextButton(onClick = { teclado = !teclado }, modifier = Modifier.heightIn(min = 48.dp).testTag("hora_modo")) {
                    Text(stringResource(if (teclado) R.string.agenda_hora_reloj else R.string.agenda_hora_teclado))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { elegir(LocalTime.of(estado.hour, estado.minute)) }, modifier = Modifier.testTag("hora_aceptar")) {
                Text(stringResource(R.string.agenda_aceptar))
            }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text(stringResource(R.string.agenda_volver_sin_cambios)) } }
    )
}

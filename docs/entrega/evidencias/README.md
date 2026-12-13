# Evidencias seleccionadas

Esta carpeta reúne copias exactas de evidencias generadas y revisadas en las fases de validación. Cada archivo conserva el contenido de su original y lleva un nombre que indica el orden de presentación. Los originales siguen en `docs/semana-8/` (archivo de auditoría del repositorio Git), con sus propios manifiestos.

Las capturas usan datos ficticios. Los resultados de Fase 8 corresponden a la versión validada `c5dbcbf`. En las capturas de fases anteriores, la funcionalidad que acreditan no cambió después; donde la versión final muestra elementos adicionales, se indica.

## Capturas

| Archivo | Acredita | Procedencia |
|---|---|---|
| [01](capturas/01-principal-api35.png) | Pantalla principal: logotipo (`Image`), descripción, resumen y navegación por pestañas y menú | Fase 7, API 35 |
| [02](capturas/02-carrito-cantidad-no-valida-api35.png) | Validación en tiempo real de un formulario (`OutlinedTextField` de cantidad) y desglose del carrito | Fase 7, API 35 |
| [03](capturas/03-historial-api35.png) | Historial dinámico en `LazyColumn`, con estado y acceso a «Actualizar o cancelar» | Fase 7, API 35 |
| [04](capturas/04-historial-pedido-cancelado-api35.png) | Cancelación desde el historial: estado final y sin acciones | Fase 8, API 35 |
| [05](capturas/05-detalle-fuente-200-oscuro-api35.png) | Detalle del pedido (Activity abierta con un Intent explícito) con los controles de estado; fuente al 200 % y tema oscuro | Fase 8, API 35 |
| [06](capturas/06-compartir-pedido-api35.png) | Compartir: Intent implícito `ACTION_SEND` con el selector del sistema y un resumen sin datos de contacto. La versión final agrega los controles de estado sobre este botón | Fase 3, API 35 |
| [07](capturas/07-agenda-formulario-validaciones-api35.png) | Agenda: formulario de cita con validaciones | Fase 4, API 35 |
| [08](capturas/08-agenda-listado-citas-api35.png) | Agenda: citas registradas, filtros, reprogramación y cancelación | Fase 4, API 35 |
| [09](capturas/09-aviso-servicio-segundo-plano-api37.png) | Aviso automático del cambio de estado, publicado por el Service con la aplicación en segundo plano | Fase 5, API 37 |
| [10](capturas/10-historial-desde-la-notificacion-api35.png) | La notificación abre el historial con el estado actualizado (pila con una sola `MainActivity`) | Fase 8, API 35 |
| [11](capturas/11-receptor-alimentacion-conectada-api37.png) | Broadcast Receiver: aviso «Alimentación conectada» ante un evento real del emulador | Fase 5, API 37 |
| [12](capturas/12-historial-horizontal-api35.png) | Responsividad: orientación horizontal con el resumen junto a la lista | Fase 7, API 35 |
| [13](capturas/13-principal-oscuro-api35.png) | Responsividad: tema oscuro de Material 3 | Fase 7, API 35 |

## Resultados

| Archivo | Acredita | Procedencia |
|---|---|---|
| [Instrumentadas API 35](resultados/instrumentadas-pixel-6-api-35.xml) | 102 de 102 pruebas instrumentadas | Fase 8 |
| [Instrumentadas API 37](resultados/instrumentadas-medium-phone-api-37.xml) | 102 de 102 pruebas instrumentadas | Fase 8 |
| [Integración](resultados/integracion-api35.json) | 38 de 38 comprobaciones externas: Service, avisos, receptor, Provider, Intents, enlace externo y persistencia | Fase 8, API 35 |
| [Provider autorizado](resultados/provider-autorizado-api35.txt) | La aplicación consumidora con el permiso de firma lee PED-001 con su estado vigente | Fase 8, API 35 |
| [Provider sin permiso](resultados/provider-sin-permiso-api35.txt) | La aplicación consumidora sin permiso recibe `SecurityException` | Fase 8, API 35 |
| [Denegación al shell](resultados/provider-denegacion-shell-api35.txt) | `adb shell content query` es rechazado (Permission Denial) | Fase 6, API 35 |

## Dispositivo físico

Son capturas de la validación manual del 13 de diciembre de 2026 en un teléfono Xiaomi, con datos ficticios («Test1», «Perrotest»). F1, F2, F4 y F5 son copias sin modificar de las capturas del teléfono.

F3 y F6 son **copias derivadas**: recortes en PNG del panel de notificaciones, limitados a las notificaciones de VeterinariaApp. Las capturas completas mostraban notificaciones de otras aplicaciones y el nombre del equipo de desarrollo, por lo que no se versionan. Se descartó además una captura del panel redundante con F3.

| Id | Archivo | Acredita |
|---|---|---|
| F1 | [Principal](telefono-android/01-principal-registro-cliente-xiaomi.jpg) | Ejecución tras instalación limpia, logotipo, pestañas, tema oscuro y cliente registrado |
| F2 | [Historial](telefono-android/02-historial-pedido-cancelado-xiaomi.jpg) | Pedido cancelado con estado final y sin acciones |
| F3 | [Aviso, recorte](telefono-android/03-aviso-en-preparacion-recorte-xiaomi.png) | Aviso automático del Service: «PED-002: En preparación» |
| F4 | [Detalle](telefono-android/04-detalle-en-preparacion-cargando-xiaomi.jpg) | Detalle de PED-002 en preparación, con avance, cancelación y compartir; descuento por cantidad; indicador de carga del cargador físico |
| F5 | [Agenda](telefono-android/05-agenda-cita-programada-xiaomi.jpg) | Cita programada con reprogramación y cancelación, y filtros |
| F6 | [Avisos, recorte](telefono-android/06-avisos-estado-y-alimentacion-recorte-xiaomi.png) | Aviso del Service y aviso «Alimentación conectada» del Broadcast Receiver |

## Integridad

El [manifiesto SHA-256](manifiesto-sha256.txt) usa rutas relativas a esta carpeta y cubre las capturas (incluidas las del dispositivo físico) y los resultados; no incluye este índice ni a sí mismo. Para verificarlo en PowerShell:

```powershell
Get-Content manifiesto-sha256.txt | ForEach-Object { $h, $r = $_ -split ' \*', 2; if ((Get-FileHash $r -Algorithm SHA256).Hash -ne $h.ToUpper()) { "FALLA $r" } }
```

Si el comando no muestra ninguna línea, todos los archivos coinciden con el manifiesto.

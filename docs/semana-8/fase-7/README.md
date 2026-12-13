# Semana 8, Fase 7: Interfaz de usuario y responsividad

Esta fase contrasta la interfaz Compose con los requisitos de la Semana 8 y resuelve tres brechas concretas: faltaban el logotipo y la descripción en la pantalla principal, la cantidad del carrito solo se validaba al aplicarla y el historial no usaba `LazyColumn`. No se rediseñó la aplicación ni se modificaron la arquitectura, los repositorios, el esquema Room, las reglas comerciales, las Activities, el Service, el receptor ni el Content Provider.

## Referencias Git

| Commit | Contenido |
|---|---|
| `5fcde4f` | Punto de partida (cierre de Fase 6) |
| `a3a78bb` | Código productivo de interfaz |
| `7e464af` | Pruebas nuevas y adaptación de las pruebas del historial |
| `ac83f1b` | Script de capturas [`capturas_fase7.py`](../herramientas/capturas_fase7.py) |
| Commit posterior | Esta documentación y sus evidencias |

## Requisitos revisados

| Requisito | Estado previo | Cambio |
|---|---|---|
| Navegación con controles Material 3 | Satisfecho: `PrimaryTabRow` o `PrimaryScrollableTabRow`, según el ancho, y menú desplegable de secciones | Ninguno |
| Logotipo visible con `Image` | No satisfecho | `Logotipo` en la barra superior: `Image` con el primer plano del ícono adaptativo (`ic_veterinaria_foreground`) sobre su color de fondo. No se crearon recursos gráficos. |
| Texto breve que describe la aplicación | No satisfecho | Descripción sobre el resumen de la clínica, en el panel lateral o al inicio de la columna |
| Distribución limpia con Compose | Satisfecho: distribución de una o dos columnas según el ancho (Semana 6) | Ninguno |
| Formulario de pedido con `OutlinedTextField` y botón de confirmación | Satisfecho: el carrito es el formulario funcional (cantidad por artículo y «Confirmar pedido»); el registro de clientes usa `OutlinedTextField` | Ninguno; no se agregaron campos artificiales |
| Validación en tiempo real con mensajes claros | Parcial: la cantidad se validaba al pulsar «Aplicar cantidad» | El campo de cantidad muestra el error mientras se escribe (`isError` y `supportingText`): fuera de 1 a 100 o por encima de las existencias. «Aplicar» sigue disponible y el repositorio vuelve a validar, con el diálogo de rechazo existente. |
| Historial con `LazyColumn` | No satisfecho: tarjetas en una `Column` con desplazamiento | `LazyColumn` con el identificador del pedido como clave (`DistribucionHistorial`). La sección no anida desplazamientos verticales y conserva los mismos umbrales de una o dos columnas. |
| Identificador, cliente y estado vigente | Satisfecho (estado agregado en Fase 5) | Ninguno |
| Controles para actualizar o cancelar pedidos no terminales | Parcial: «Abrir pedido» conducía al detalle, pero sin indicar las acciones | Botón «Actualizar o cancelar PED-NNN», solo en pedidos no terminales, que abre el detalle de Fase 5; los terminales muestran «Estado final: el pedido no admite más cambios.». La lógica de transición no se duplica. |

## Responsividad

Revisión en el AVD principal mediante capturas, una por condición, sin matriz combinatoria:

| Condición | Resultado |
|---|---|
| Vertical, ancho habitual | Una columna; logotipo, descripción y acciones del pedido visibles |
| Horizontal | Dos paneles: resumen lateral e historial |
| Fuente al 200 % | Pestañas desplazables; tarjetas legibles sin recortes |
| Tema oscuro | Esquema oscuro existente; el logotipo conserva su contraste |

Las pruebas automatizadas cubren además una ventana estrecha (300 dp, prueba existente de Semana 6) y el cambio entre una y dos columnas sin perder el estado de las tarjetas.

Durante la validación se detectó y corrigió una regresión introducida por el primer diseño de `DistribucionHistorial`: dos `LazyColumn` distintas, una por distribución, hacían que la tarjeta expandida se contrajera al redimensionar. La versión final usa una sola lista.

## Resultados de validación

| Comprobación | Resultado |
|---|---|
| Compilación debug y Kotlin de release | Correcta |
| Android Lint | 0 errores y 8 advertencias, las mismas categorías que la línea base |
| Pruebas unitarias de `:app` | 53 de 53; `:datos` y `:utilidades` no cambian (136 en total) |
| Instrumentadas, Pixel 6 API 35 (suite completa) | 102 de 102 (97 previas y 5 nuevas) |
| Capturas en API 35 ([`capturas_fase7.py`](../herramientas/capturas_fase7.py)) | 10 de 10 comprobaciones; capturas revisadas visualmente |

Pruebas nuevas:

| Id | Prueba | Comportamiento |
|---|---|---|
| I01 y I02 | `InterfazFase7Test.muestraLaIdentidadYNavega...` | Logotipo con descripción accesible, texto descriptivo y navegación por pestañas |
| I03 | `InterfazFase7Test.validaLaCantidadEnTiempoReal...` | Mensajes para `0`, `abc`, `101` y existencias superadas mientras se escribe; cantidad válida aplicada y pedido PED-003 confirmado con 2 unidades |
| I04 | `InterfazFase7Test.elHistorialSeActualiza...` | Un cambio de estado persistido actualiza la tarjeta; el pedido cancelado muestra el estado final y pierde el acceso a las acciones |
| I05 | `InterfazFase7Test.elAccesoAActualizarOCancelar...` | El acceso abre el detalle de PED-001 con los controles de avance y cancelación |
| I06 | `NavegacionSemana6Test.elHistorialEsResponsivo...` | Con fuente al 200 %, el acceso a las acciones sigue alcanzable; con ventana amplia, el resumen queda junto a la lista |

Siete pruebas existentes que abren un pedido del historial (`DetallePedidoActivityTest`, `EnlaceAgendaTest`, `EnlaceExternoTest`, `RaizDeTareaTest` y `NavegacionSemana6Test`) ahora desplazan primero la lista con `desplazarHistorialHasta`: `LazyColumn` solo compone los elementos visibles. Sus aserciones no cambiaron.

No se usó API 37: los cambios son de composición y no dependen de la versión de Android.

## Limitaciones

- En pantallas estrechas, la descripción y el resumen preceden al historial, por lo que la primera tarjeta puede quedar bajo el borde inferior. Basta con desplazar la lista.
- Los procedimientos ADB de fases anteriores que tocan «Abrir pedido PED-001» suponen que la tarjeta es visible. `Dispositivo.buscar` desplaza la pantalla hasta encontrarla, pero esos procedimientos no se repitieron en esta fase; su regresión queda para Fase 8.
- La pantalla de detalle no se capturó con fuente ampliada ni en tema oscuro; sus pruebas de rotación y recreación siguen aprobadas.

## Reproducción

Requisitos generales: los de la [reproducción de Fase 4](../fase-4/README.md#reproducción).

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:compileReleaseKotlin
```

```powershell
$env:ANDROID_SERIAL = "emulator-5554"; .\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
python docs/semana-8/herramientas/capturas_fase7.py --adb <adb> --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --salida <directorio>
```

El script borra los datos de la aplicación, registra datos ficticios y cambia temporalmente la orientación, la escala de fuente y el tema del emulador. Al terminar, los restablece.

## Evidencias

[`evidencias/`](evidencias/) contiene las capturas de API 35, el informe XML de la suite instrumentada y un [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) que se excluye a sí mismo. Las capturas del detalle y de los avisos de [Fase 5](../fase-5/README.md#evidencias) siguen vigentes, porque esta fase no modificó el detalle.

| Captura | Acredita |
|---|---|
| [01](evidencias/capturas/01-principal-api35.png) | Logotipo, descripción y navegación por pestañas |
| [02](evidencias/capturas/02-historial-api35.png) | Historial con identificador, cliente, estado y acceso a actualizar o cancelar |
| [03](evidencias/capturas/03-carrito-cantidad-no-valida-api35.png) | Validación en tiempo real de la cantidad, con mensaje |
| [04](evidencias/capturas/04-historial-horizontal-api35.png) | Historial en horizontal con dos paneles |
| [05](evidencias/capturas/05-historial-fuente-200-api35.png) | Historial con fuente al 200 % |
| [06](evidencias/capturas/06-principal-oscuro-api35.png) | Pantalla principal en tema oscuro |

# Inventario de pruebas de Fase 4B

Este documento enumera las pruebas automatizadas y los procedimientos externos que acreditan la corrección de L8 y la regresión de la navegación. Los resultados se encuentran en [Validación de Fase 4B](validacion-fase-4b.md).

## Pruebas heredadas

Se conservan sin modificaciones las 130 pruebas unitarias y las 79 pruebas instrumentadas de Fase 4 (`git diff --stat 82fbe81 HEAD` no incluye ningún archivo de `src/test` ni de `src/androidTest` existente). Ninguna requirió adaptación.

La prueba A34 (`EnlaceAgendaTest.elReenvioNoPropagaExtrasNiFlagsDelEmisor`) sigue vigente sin cambios: el segundo Intent del receptor, `reenvioAMainActivity`, conserva exactamente su contrato de Fase 4. Las pruebas A31 a A33 ejercitan el receptor completo, incluido el nuevo primer Intent, con `AgendaActivity` o `DetallePedidoActivity` visibles.

## Pruebas instrumentadas nuevas

Clase [`RaizDeTareaTest`](../../../app/src/androidTest/java/cl/duoc/veterinariaapp/RaizDeTareaTest.kt). Cada caso finaliza y retira las tareas de la aplicación antes de empezar (`ActivityManager.AppTask.finishAndRemoveTask`), de modo que el enlace inicia en frío la tarea. El enlace se envía como Intent implícito `VIEW` limitado al paquete, como lo haría otra aplicación.

| Id | Método | Comportamiento comprobado |
|---|---|---|
| A35 | `elEnlaceConLaAplicacionCerradaCreaLaTareaConLaRaizDelLanzador` | El enlace con la aplicación cerrada crea una sola tarea. Su Intent raíz (`RecentTaskInfo.baseIntent`) tiene acción `MAIN`, solo la categoría `LAUNCHER`, ninguna URI y equivale, según `filterEquals`, a `Intent.makeMainActivity`. El historial se muestra con una sola `MainActivity`. |
| A36 | `elIconoConLaAgendaAbiertaRecuperaLaTareaSinDuplicarMainActivity` | Tarea creada por el enlace, agenda abierta, paso a la pantalla de inicio y Intent del ícono (`MAIN`/`LAUNCHER`, `NEW_TASK` y `RESET_TASK_IF_NEEDED`). Se reanuda la misma instancia de `AgendaActivity`, hay una sola `MainActivity` y es la original. |
| A37 | `elIconoConElDetalleAbiertoRecuperaLaTareaSinDuplicarMainActivity` | Igual que A36, con `DetallePedidoActivity`. |
| A38 | `elInicioDeTareaEsElIntentDelLanzadorSinDatosDelEmisor` | `inicioDeTareaPrincipal` produce un Intent hacia `MainActivity` con `MAIN`/`LAUNCHER`, sin URI, extras ni `ClipData`, y solo con el flag `NEW_TASK`. |

A35 a A37 reproducen la causa de L8 con el proceso vivo. La instrumentación se ejecuta en el mismo proceso que la aplicación, por lo que no puede comprobar la recuperación tras finalizar el proceso; esa comprobación corresponde al procedimiento externo (N09 a N14).

Para comprobar que las pruebas detectan el defecto, se ejecutaron en API 35 con el primer envío del receptor desactivado temporalmente, es decir, con el comportamiento de Fase 4. Fallaron A35 (raíz `VIEW`), A36 y A37 (aparece una `MainActivity` encima); A38 se aprobó, porque solo examina la función auxiliar. El cambio se revirtió inmediatamente, y el resultado se conserva como evidencia de la reproducción (ver [Diagnóstico de L8](diagnostico-l8.md#pruebas-instrumentadas-sin-la-corrección)).

## Procedimiento externo de navegación (N01 a N20)

[`navegacion_fase4b.py`](../herramientas/navegacion_fase4b.py) se ejecuta con ADB sobre el APK debug. Reutiliza las clases y la preparación de datos de [`validacion_fase3.py`](../herramientas/validacion_fase3.py) y [`validacion_fase4.py`](../herramientas/validacion_fase4.py), sin modificarlas.

### Preparación de los datos

Borra los datos de la aplicación (`pm clear`) y registra datos ficticios:

- el cliente `Cliente Ficticio Fase3`;
- el pedido PED-001 y un carrito pendiente;
- una cita de la mascota `Rex` para el día siguiente.

Lee después la base completa (tablas comerciales y `citas`) como referencia para las comprobaciones N17.

### Fuentes de los Intents

- **Ícono:** se pulsa el ícono real en la pantalla de inicio del lanzador del sistema (`uiautomator` + `input tap`). El Intent queda registrado en la tarea (`flg=0x10200000`).
- **Ícono emitido por ADB:** solo en N13-ADB, que compara ambas fuentes. Se usa la variante `am start -f 0x10200000 -a MAIN -c LAUNCHER -n …/.MainActivity`.
- **URI:** `am start -a android.intent.action.VIEW -d veterinariaapp://pedidos`, sin componente, de modo que el sistema la resuelve con el Intent Filter.

### Lectura de la pila y de las tareas

Cada instantánea registra:

- las Activities del paquete con su identificador de `ActivityRecord` y de tarea (`dumpsys activity activities`);
- el identificador y el Intent raíz de cada tarea del paquete (`dumpsys activity recents`);
- el PID y la Activity reanudada.

Los bloques de `dumpsys` de la tarea de la aplicación se guardan en `dumpsys/<escenario>-<momento>.txt`.

### Escenarios

| Id | Escenario | Comprobaciones |
|---|---|---|
| N01 | Inicio ordinario desde el ícono | Sin Activities ni proceso previos. El ícono crea una tarea nueva con raíz `MAIN`/`LAUNCHER`. Pila `[MainActivity]`. |
| N02 | Inicio en frío desde la URI | Tarea nueva. Historial visible. Una sola tarea. Raíz equivalente al Intent del ícono. Pila `[MainActivity]` sin el receptor. |
| N03 | URI con `MainActivity` visible (sección Clientes) | Historial visible con la misma instancia de `MainActivity`, la misma tarea y el mismo PID. |
| N04 | URI con `AgendaActivity` visible y un formulario no confirmado | Historial visible. La agenda se cierra. Misma `MainActivity` y misma tarea. |
| N05 | URI con `DetallePedidoActivity` visible | Antes del enlace se abre el selector del sistema con «Compartir pedido» y se cancela (regresión de Fase 3). Historial visible. El detalle se cierra. Misma `MainActivity` y misma tarea. |
| N06 | URI con la aplicación en segundo plano | Historial al frente. Misma `MainActivity`, misma tarea y mismo PID. |
| N07 | Tres URI consecutivas | Una sola `MainActivity`, sin el receptor y una sola tarea. |
| N08 | Recreación después de recibir la URI | Tras el enlace, el usuario elige Clientes. Al girar a horizontal y volver a vertical, la sección Clientes se conserva (el enlace no se vuelve a aplicar) con la misma `MainActivity`. |
| N09 | Finalización del proceso con `AgendaActivity` visible; tarea creada desde el ícono | Ver comprobaciones comunes de N09 a N12. |
| N10 | Igual que N09 con `DetallePedidoActivity` visible | |
| N11 | Finalización del proceso con `AgendaActivity` visible; tarea creada mediante la URI | Escenario crítico de L8. Incluye una recreación por rotación con el borrador abierto. |
| N12 | Igual que N11 con `DetallePedidoActivity` visible | Escenario crítico de L8. |
| N13 | Recuperación desde el ícono en N09 a N12 | Ícono pulsado. Nuevo proceso. Misma tarea. Destino restaurado: en la agenda, el formulario con el borrador y, al cerrarlo, el listado con la cita; en el detalle, PED-001. N13-ADB repite N11 recuperando con el Intent emitido por ADB. |
| N14 | Atrás después de la recuperación | Atrás llega a la única `MainActivity`, que muestra contenido. Un segundo Atrás sale de la aplicación. |
| N15 | URI no autorizadas | `veterinariaapp://pedidos/PED-001` y `veterinariaapp://pedidos?accion=cancelar&cita=1`: aviso «Enlace no admitido». `veterinariaapp://agenda`: el sistema no la resuelve hacia la aplicación. Intent explícito a `MainActivity` con `VIEW` y `veterinariaapp://agenda`: aviso. Una sola `MainActivity` al terminar. |
| N16 | Apertura externa de Activities internas | `am start -n` de `AgendaActivity` y de `DetallePedidoActivity` (con el extra del pedido): rechazo de seguridad; ninguna de ellas queda visible. |
| N17 | Ausencia de mutaciones | La base completa coincide con la de referencia tras N04, N05, N15, N20 y cada escenario de N09 a N12 y sus repeticiones. |
| N18 | Ausencia de `MainActivity` duplicada | En cada recuperación, la pila es exactamente `[Agenda o Detalle, MainActivity]`. Además, ninguna instantánea del procedimiento contiene dos `MainActivity`. |
| N19 | Borrador ante recreaciones y restauraciones | El borrador del formulario se conserva tras la rotación (N11) y tras finalizar el proceso (N09, N11, sus repeticiones y N13-ADB). En N04, el enlace descarta el formulario no confirmado sin registrar ninguna cita. |
| N20 | Extras, flags y permisos del emisor | URI con el extra del pedido, un extra arbitrario, `--grant-read-uri-permission`, `--activity-clear-task` y `--activity-multiple-task`: se muestra el historial y no el detalle; misma `MainActivity`; una sola tarea; sin mutaciones. El descarte de `ClipData`, que `am start` no puede emitir, se comprueba en A34. |

Comprobaciones comunes de N09 a N12:

- La pila previa es `[Agenda o Detalle, MainActivity]`.
- `am kill` deja sin procesos al paquete, según el PID y `ps -A`.
- La tarea se conserva con su identificador.
- Después se aplican las comprobaciones de N13, N14, N17, N18 y N19.

**Repeticiones:** N11 y N12, los escenarios críticos de L8, se repiten tres veces más (`N11-R1` a `N12-R3`). Cada repetición es independiente, parte de `force-stop` y se ejecuta sin reiniciar el emulador.

**Privacidad:** al terminar, se revisa el Logcat del UID de la aplicación con el mismo criterio de atribución que en Fase 4.

## Regresión del procedimiento externo de Fase 4

[`validacion_fase4.py`](../herramientas/validacion_fase4.py) (F01 a F15, 71 comprobaciones) se ejecuta sin cambios con el APK corregido en ambos dispositivos. Cubre el flujo completo de la agenda, los enlaces con la agenda y el detalle visibles, la aplicación detenida, la finalización del proceso, la seguridad de los componentes y Logcat.

## Actualización desde Fase 3

No se repite. Ver [Validación de Fase 4B](validacion-fase-4b.md#comprobaciones-preservadas).

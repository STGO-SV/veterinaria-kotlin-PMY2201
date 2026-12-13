# Pruebas y validación

Este documento presenta los resultados definitivos de la versión funcional validada (`c5dbcbf`), obtenidos en la validación integral de Fase 8. Después de esa versión solo se agregaron documentación y procedimientos de validación; no hubo cambios en el código productivo ni en las pruebas.

## Entorno

| Componente | Valor |
|---|---|
| Sistema | Windows 11, Gradle Wrapper 9.6.0, JDK 25 |
| AVD principal | Pixel 6, API 35 (Android 15) |
| AVD de compatibilidad | Medium Phone, API 37.0 (Android 17) |
| Arranque de los emuladores | `-no-snapshot -read-only` |

## Resultados definitivos

| Comprobación | Resultado | Origen |
|---|---|---|
| Compilación debug (`:app:assembleDebug` y consumidores) | Correcta | Ejecutada en Fase 8 |
| Compilación release (`:app:compileReleaseKotlin :app:processReleaseMainManifest`) | Correcta | Ejecutada en Fase 8 |
| Pruebas unitarias | 136 de 136 aprobadas y vigentes | Ver el desglose |
| Instrumentadas, Pixel 6 API 35 | 102 de 102, sin omisiones | Ejecutada en Fase 8 ([XML](evidencias/resultados/instrumentadas-pixel-6-api-35.xml)) |
| Instrumentadas, Medium Phone API 37 | 102 de 102, sin omisiones | Ejecutada en Fase 8 ([XML](evidencias/resultados/instrumentadas-medium-phone-api-37.xml)) |
| Integración externa (ADB), API 35 | 38 de 38 comprobaciones aprobadas | Ejecutada en Fase 8 ([resultado](evidencias/resultados/integracion-api35.json)) |
| Android Lint, `:app` | 0 errores; 8 advertencias heredadas (`GradleDependency`, `NewerVersionAvailable`) | Ejecutado en Fase 8 |
| Android Lint, `:consumidor-pedidos` | 0 errores; 1 advertencia (`MissingApplicationIcon`, módulo auxiliar sin interfaz) | Ejecutado en Fase 8 |

Las suites instrumentadas contienen 102 casos distintos: son dos ejecuciones de la misma suite, una por dispositivo, y no 204 casos.

### Pruebas unitarias

| Módulo | Pruebas | Estado en Fase 8 |
|---|---|---|
| `:app` | 53 | Ejecutadas en Fase 8 |
| `:datos` | 76 | `UP-TO-DATE`: Gradle no las repitió porque las fuentes y dependencias del módulo no cambiaron desde la ejecución anterior aprobada |
| `:utilidades` | 7 | `UP-TO-DATE`, por la misma razón |

Las 83 pruebas de los módulos JVM son vigentes para el código validado, pero no se volvieron a ejecutar en Fase 8. Para repetirlas, agrega `--rerun-tasks` o `--rerun` al comando de pruebas unitarias.

## Cobertura funcional

| Área | Pruebas principales |
|---|---|
| Modelo comercial, importes, inventario, estados y agenda | `:datos`: `CompraVeterinariaTest`, `CalculosHistoricosTest`, `EstadoPedidoTest`, `AgendaVeterinariaTest`, entre otras |
| Validación y formato | `:utilidades`: `ValidacionSemana3Test`, `TelefonosHistoricosTest` |
| ViewModels y presentación | `:app` (JVM): `PresentacionClinicaTest`, `DetallePedidoViewModelTest`, `AgendaViewModelTest`, `ResumenCompartidoTest`, `SolicitudExternaTest` |
| Persistencia y migraciones Room | `PersistenciaRoomTest`, `EstadoPedidoRoomTest`, `AgendaRoomTest`, `MigracionRoomTest` (G25 y G26) |
| Interfaz Compose | `ClinicaComposeTest`, `NavegacionSemana6Test`, `InterfazFase7Test`, `AgendaInterfazTest`, `DetallePedidoInterfazTest` |
| Activities e Intents | `DetallePedidoActivityTest`, `AgendaActivityTest`, `EnlaceExternoTest`, `EnlaceAgendaTest`, `RaizDeTareaTest` |
| Service y notificaciones | `AvisosFase5Test` |
| Content Provider | `ProveedorPedidosTest`; consumidores externos `ConsultaExternaTest` (variantes `autorizado` y `sinPermiso`) |

### Identificadores de las pruebas de interfaz de Fase 7

El informe de Fase 7 menciona «5 pruebas nuevas» y los identificadores I01 a I06. Ambas cifras son correctas, porque no cuentan lo mismo:

- **Identificadores:** son 6 requisitos verificados, de I01 a I06.
- **Métodos de prueba:** son 5. `InterfazFase7Test` tiene 4; el primero, `muestraLaIdentidadYNavegaDesdeLaPantallaPrincipal`, cubre a la vez I01 (logotipo) e I02 (navegación). I06 se agregó como un método de `NavegacionSemana6Test`.

## Integración externa

El procedimiento [`integracion_fase8.py`](../semana-8/herramientas/integracion_fase8.py) recorre los componentes juntos, con datos ficticios, en API 35:

- registro del cliente y confirmación de un pedido;
- avance de estado desde el historial, con el Service activo en segundo plano;
- aviso automático, y la notificación que abre el historial con una sola `MainActivity`;
- cancelación desde el historial, con reposición de las existencias;
- Broadcast Receiver ante `adb emu power ac off/on`;
- consulta autorizada y denegación del Content Provider ([autorizada](evidencias/resultados/provider-autorizado-api35.txt), [sin permiso](evidencias/resultados/provider-sin-permiso-api35.txt));
- enlace externo e Intents explícitos (detalle y agenda);
- persistencia tras `am kill`.

En API 37, estos componentes están acreditados por la suite instrumentada completa de Fase 8 y por los procedimientos externos de Fase 5 (Service, avisos y receptor; 28 de 28) y Fase 6 (Content Provider; 13 de 13).

## Validación complementaria en dispositivo físico

El 13 de diciembre de 2026, el operador validó manualmente la aplicación en un teléfono Xiaomi, con una instalación limpia del APK de depuración. No se registran el modelo ni la versión de Android, porque no están confirmados. Fue una comprobación manual: no se ejecutaron pruebas automatizadas en el teléfono, y el Content Provider no se probó en él (su acreditación proviene de los emuladores).

El operador confirmó como aprobadas todas las comprobaciones previstas. La tabla distingue las que además quedan acreditadas por una captura del [índice de evidencias](evidencias/README.md#dispositivo-físico).

| Comprobación | Confirmada por el operador | Captura |
|---|---|---|
| Instalación limpia y ejecución | Sí | F1 |
| Navegación e interfaz | Sí | F1, F2 |
| Registro de clientes | Sí | F1 (cliente registrado en el resumen) |
| Confirmación, actualización y cancelación de pedidos | Sí | F2 (cancelado), F4 (en preparación) |
| Descuento y reposición de existencias | Sí | — |
| Notificaciones automáticas del Service | Sí | F3, F6 |
| Apertura del historial desde una notificación | Sí | — |
| Registro, validación, reprogramación y cancelación de citas | Sí | F5 (cita registrada, con acciones de reprogramación y cancelación) |
| Compartición mediante Intent implícito | Sí | — |
| Broadcast Receiver ante la conexión física del cargador | Sí | F4 (carga en curso) y F6 (aviso «Alimentación conectada») |
| Persistencia de datos | Sí | — |
| Responsividad | Sí | F1 a F5 (tema oscuro del sistema, pantalla 1080 × 2400) |

## Reutilización de evidencias anteriores

Las fases 2 a 7 se validaron sobre el código de su momento. Las capturas de esas fases se reutilizan porque las pantallas que muestran no cambiaron después en lo que acreditan; cada captura indica su procedencia en el [índice de evidencias](evidencias/README.md). Las suites instrumentadas de Fase 8 vuelven a cubrir esos mismos comportamientos sobre la versión final, en ambos dispositivos. Los registros completos de cada fase (`docs/semana-8/`) se conservan en el repositorio Git como archivo de auditoría y no forman parte del entregable reducido.

## Limitaciones de la validación

- La secuencia de integración externa se ejecutó solo en API 35. La validación en el teléfono físico fue manual y no incluye el Content Provider.
- El acceso del usuario `shell` al Content Provider se comprobó en API 35 ([denegación](evidencias/resultados/provider-denegacion-shell-api35.txt)).
- La compilación release verifica el código Kotlin y el manifiesto con el procedimiento habitual del proyecto; no se generó ni firmó un APK release.
- No se publican los XML unitarios ni el informe de Lint, porque contienen el nombre del equipo o rutas absolutas; sus resultados se resumen arriba.

## Reproducción

Desde la raíz del proyecto, en PowerShell, con un emulador en `emulator-5554`:

```powershell
.\gradlew.bat :app:assembleDebug :app:compileReleaseKotlin :app:processReleaseMainManifest
```

```powershell
.\gradlew.bat :utilidades:test :datos:test :app:testDebugUnitTest --rerun-tasks
```

```powershell
.\gradlew.bat :app:lintDebug :consumidor-pedidos:lintAutorizadoDebug
```

```powershell
$env:ANDROID_SERIAL = "emulator-5554"; .\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

Para la secuencia de integración, requiere Python 3 y borra los datos de la aplicación en el emulador:

```powershell
.\gradlew.bat :app:assembleDebug -PdemostrarProgreso=true :consumidor-pedidos:assembleDebug :consumidor-pedidos:assembleAutorizadoDebugAndroidTest :consumidor-pedidos:assembleSinPermisoDebugAndroidTest
```

```powershell
python docs/semana-8/herramientas/integracion_fase8.py --adb "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --consumidor consumidor-pedidos/build/outputs/apk --salida integracion-salida
```

Los resultados quedan en `app/build/outputs/androidTest-results/connected/` y en `*/build/test-results/`. El [índice de herramientas](../semana-8/herramientas/README.md) describe los procedimientos ADB disponibles.

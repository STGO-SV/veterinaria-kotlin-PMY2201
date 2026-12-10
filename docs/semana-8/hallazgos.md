# Hallazgos de la auditoría de Fase 1

Hallazgos sobre el commit `bf11d5a85525f62c056277754859d5153990d675`. Las recomendaciones no constituyen decisiones autorizadas ni se implementaron durante la fase.

Escala de severidad: crítica, alta, media, baja e informativa.

## Resumen

| ID | Hallazgo | Severidad |
|---|---|---|
| [H1](#h1) | Ausencia de persistencia | Media |
| [H2](#h2) | Selección de cliente y formularios limitados al alcance de la Activity | Media |
| [H3](#h3) | Escrituras en el hilo principal bajo monitor sincronizado | Baja |
| [H4](#h4) | Grafo de dependencias reemplazable en producción | Baja |
| [H5](#h5) | Configuración de copias de seguridad no declarada | Baja |
| [H6](#h6) | Listas sin composición diferida | Baja |
| [H7](#h7) | API de pruebas deprecada | Baja |
| [H8](#h8) | Dependencias con versiones más recientes disponibles | Baja |
| [H9](#h9) | Agenda y consultas veterinarias no implementadas | Informativa |
| [H10](#h10) | Ausencia de integración continua | Baja |
| [H11](#h11) | Directorios vacíos no rastreados en la raíz | Informativa |
| [H12](#h12) | Componentes exportados en el manifiesto combinado | Informativa |

## Detalle

### H1

**Ausencia de persistencia.** Severidad media.

- Evidencia: `ClinicaVeterinaria` almacena clientes, productos, inventario, carrito y pedidos en colecciones en memoria. No se declaran dependencias de Room, DataStore ni `SharedPreferences`.
- Impacto: toda la información se pierde al finalizar el proceso. Un Content Provider o un Service con utilidad real necesitarían una fuente de datos que sobreviva al proceso.
- Recomendación: definir, cuando se autorice, una capa de persistencia detrás de los contratos de repositorio existentes.

### H2

**Selección de cliente y formularios limitados al alcance de la Activity.** Severidad media.

- Evidencia: `RegistroViewModel` mantiene `clienteSeleccionado` y `FormularioCliente` en su `MutableStateFlow`; los ViewModels se obtienen con `ViewModelProvider(this, ...)` en `MainActivity` y no usan `SavedStateHandle`.
- Impacto: con varias Activities cada una tendría su propia instancia, con riesgo de estado duplicado o inconsistente. El estado no sobrevive a la muerte del proceso.
- Recomendación: trasladar la selección a la sesión compartida o persistirla antes de introducir nuevas Activities.

### H3

**Escrituras en el hilo principal bajo monitor sincronizado.** Severidad baja.

- Evidencia: `RegistroViewModel.operar()` y `ConsultaViewModel.registrarProducto()` lanzan las escrituras en `viewModelScope` con `Dispatchers.Main.immediate`; los métodos de `ClinicaVeterinaria` son `@Synchronized`.
- Impacto: si un Service o un Content Provider mantienen el monitor durante operaciones lentas, la interfaz podría bloquearse.
- Recomendación: ejecutar las escrituras en un dispatcher de entrada y salida cuando exista persistencia.

### H4

**Grafo de dependencias reemplazable en producción.** Severidad baja.

- Evidencia: `VeterinariaApplication.dependencias` es una propiedad `var` con `@set:VisibleForTesting`.
- Impacto: posibilidad de reemplazo accidental del grafo en código productivo.
- Recomendación: documentar el uso exclusivo para pruebas o restringirlo cuando se modifique la composición de dependencias.

### H5

**Configuración de copias de seguridad no declarada.** Severidad baja en el estado actual.

- Evidencia: `app/src/main/AndroidManifest.xml` no declara `android:allowBackup`, `fullBackupContent` ni `dataExtractionRules`; el valor por defecto de `allowBackup` es verdadero.
- Impacto: actualmente no hay datos persistidos. La severidad aumentaría al persistir datos personales de clientes.
- Recomendación: definir la política de copias de seguridad junto con la persistencia.

### H6

**Listas sin composición diferida.** Severidad baja.

- Evidencia: el catálogo, el carrito, la lista de clientes y el historial se componen dentro de un `Column` con `verticalScroll`; no se usa `LazyColumn`.
- Impacto: costo de composición proporcional al número total de elementos.
- Recomendación: evaluar `LazyColumn` si el volumen de datos aumenta.

### H7

**API de pruebas deprecada.** Severidad baja.

- Evidencia: advertencia `w:` en la compilación de `ClinicaComposeTest.kt` (línea 42) y `NavegacionSemana6Test.kt` (línea 51) por `createAndroidComposeRule`; registrada en [`10-fullRebuild.txt`](evidencias/registros/gradle/10-fullRebuild.txt).
- Impacto: la API podría retirarse en versiones futuras del Compose BOM.
- Recomendación: migrar a `androidx.compose.ui.test.junit4.v2` cuando se autorice una modificación de pruebas.

### H8

**Dependencias con versiones más recientes disponibles.** Severidad baja.

- Evidencia: Android Lint informa 8 advertencias (5 `GradleDependency`, 3 `NewerVersionAvailable`) en `gradle/libs.versions.toml`; ver [informe de Lint](evidencias/lint/lint-results-debug.xml).
- Impacto: mantenimiento. No se detectaron incompatibilidades en la compilación ni en las pruebas.
- Recomendación: no actualizar sin autorización expresa.

### H9

**Agenda y consultas veterinarias no implementadas.** Severidad informativa.

- Evidencia: la sección `AGENDA` de `PantallaClinica.kt` muestra únicamente los textos `agenda_estado` («En desarrollo») y `agenda_futura`.
- Impacto: funcionalidad pendiente; no afecta a la línea base.
- Recomendación: considerar esta sección al definir los requerimientos de las ampliaciones.

### H10

**Ausencia de integración continua.** Severidad baja.

- Evidencia: el repositorio no contiene `.github/workflows/` ni otra configuración de CI/CD.
- Impacto: la validación depende de ejecuciones manuales.
- Recomendación: opcional, fuera del alcance actual.

### H11

**Directorios vacíos no rastreados en la raíz.** Severidad informativa.

- Evidencia: existen `plugins.gradle.org/` y `repo1.maven.org/` vacíos en la raíz de la copia de trabajo, con fecha 02/12/2026. Git no los registra por estar vacíos.
- Impacto: ninguno sobre el repositorio.
- Recomendación: revisión manual por el operador. No se modificaron.

### H12

**Componentes exportados en el manifiesto combinado.** Severidad informativa.

- Evidencia: el manifiesto combinado de la variante debug exporta `MainActivity` (requerido por el filtro `MAIN`/`LAUNCHER`) y, por dependencias de depuración y pruebas, `androidx.compose.ui.tooling.PreviewActivity` y `androidx.activity.ComponentActivity`. `ProfileInstallReceiver` está exportado pero protegido por `android.permission.DUMP`; `InitializationProvider` no está exportado.
- Impacto: las actividades de herramientas solo se incorporan en debug.
- Recomendación: verificar el manifiesto combinado de release cuando se genere esa variante.

## Seguridad

No se detectaron credenciales, tokens ni claves en los archivos versionados. `local.properties`, `.idea/`, `.gradle/` y `build/` están excluidos por `.gitignore`. El código productivo no declara el permiso `INTERNET`, no usa `android.util.Log` ni URLs `http://`, y no recibe datos de fuentes externas.

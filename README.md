# VeterinariaApp

| | |
|---|---|
| Institución | Duoc UC |
| Asignatura | Desarrollo de Aplicaciones Móviles I (PMY2201) |
| Entrega | Experiencia 3, Semana 8, Forma B |
| Autor | Santiago Andrés Sáez Villarroel |
| Versión funcional validada | `c5dbcbf` (rama `semana-8`) |

Este proyecto constituye un ejercicio académico y no tiene por objetivo el desarrollo de un producto comercial viable. Por consiguiente, su alcance se limita estrictamente a las especificaciones, funcionalidades y criterios de aceptación señalados en las instrucciones.

## Descripción

VeterinariaApp es una aplicación Android (`cl.duoc.veterinariaapp`) para una clínica veterinaria ficticia. Permite:

- registrar clientes y productos;
- preparar y confirmar pedidos simulados, sin cobro real;
- seguir el estado de cada pedido;
- gestionar una agenda de citas.

Los datos se guardan en una base Room local del dispositivo. La aplicación integra Activities, Intents explícitos e implícitos, un Service, un Broadcast Receiver y un Content Provider protegido por permisos.

## Funcionalidades principales

- **Clientes y catálogo.** Registro validado de clientes y productos, selección del cliente del pedido y consulta de existencias.
- **Carrito y pedidos.** Validación de cantidades en tiempo real, descuento por cantidad, IVA y confirmación transaccional con descuento de existencias.
- **Historial y detalle.** Historial en `LazyColumn`, con el estado de cada pedido. El detalle se abre en una Activity propia, que permite avanzar el estado, cancelar el pedido (con reposición de existencias) y compartirlo.
- **Avisos locales.** Un Started Service aplica cada cambio de estado y publica una notificación, también con la aplicación en segundo plano. La notificación abre el historial.
- **Broadcast Receiver.** Responde a la conexión de la alimentación (`ACTION_POWER_CONNECTED`).
- **Content Provider.** Lectura de pedidos solo para aplicaciones con un permiso de firma (`signature`).
- **Agenda veterinaria.** Registro, reprogramación, atención y cancelación de citas, sin superposiciones.
- **Enlace externo.** `veterinariaapp://pedidos` abre el historial desde otras aplicaciones.

## Tecnologías

| Componente | Versión |
|---|---|
| Compilación | Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, JDK 25 para Gradle, bytecode JVM 11 |
| Android | `compileSdk` y `targetSdk` 37, `minSdk` 23 |
| Lenguaje e interfaz | Kotlin 2.2.10, Jetpack Compose (BOM 2026.09.00), Material 3, Activity Compose 1.13.0 |
| Estado y concurrencia | Lifecycle y ViewModel 2.10.0, Coroutines 1.10.2 |
| Persistencia | Room 2.8.5 (esquema versión 3) |
| Pruebas | JUnit 4.13.2, AndroidX Test JUnit 1.3.0, Espresso 3.7.0, Compose UI Test |

Las versiones exactas están en el [catálogo de versiones](gradle/libs.versions.toml).

## Módulos

| Módulo | Responsabilidad |
|---|---|
| [`app`](app/) | Aplicación Android: Activities, Compose, ViewModels, Room, Service, Receiver y Provider |
| [`datos`](datos/) | Modelo comercial y contratos de repositorio, en Kotlin JVM sin dependencias de Android |
| [`utilidades`](utilidades/) | Validación, normalización y formato CLP |
| [`consumidor-pedidos`](consumidor-pedidos/) | Aplicación auxiliar de prueba que consulta el Content Provider con y sin permiso |

## Requisitos del entorno

- Android Studio reciente, con Android SDK Platform 37 y Platform-Tools.
- JDK 25 para ejecutar Gradle. El wrapper descarga Gradle 9.6.0.
- Un emulador o dispositivo con Android 6.0 o superior. Las validaciones se hicieron en Pixel 6 API 35 y Medium Phone API 37.0.
- Python 3, solo para los procedimientos ADB opcionales.

## Compilación y ejecución

1. Se abre la carpeta raíz en Android Studio y se sincroniza Gradle. Android Studio crea `local.properties` con la ruta del SDK.
2. Se inicia un emulador y se ejecuta la configuración `app` con **Run**.

Desde PowerShell, en la raíz:

```powershell
.\gradlew.bat :app:assembleDebug
```

```powershell
.\gradlew.bat :app:installDebug
```

## Pruebas

```powershell
.\gradlew.bat :utilidades:test :datos:test :app:testDebugUnitTest
```

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
.\gradlew.bat :app:lintDebug
```

[Pruebas y validación](docs/entrega/pruebas-validacion.md) describe la compilación release, el Content Provider y la secuencia de integración externa.

## Resultados definitivos

| Comprobación | Resultado |
|---|---|
| Compilación debug y release | Correctas |
| Pruebas unitarias | 136 de 136 aprobadas y vigentes: 53 ejecutadas en la validación final y 83 de los módulos JVM vigentes sin cambios (`UP-TO-DATE`) |
| Pruebas instrumentadas, Pixel 6 API 35 | 102 de 102 |
| Pruebas instrumentadas, Medium Phone API 37 | 102 de 102 |
| Integración externa entre componentes, API 35 | 38 de 38 comprobaciones |
| Validación manual en un teléfono Xiaomi (instalación limpia) | Comprobaciones manuales aprobadas, acreditadas parcialmente con 6 capturas; sin Content Provider |
| Android Lint | 0 errores; 8 advertencias heredadas de versiones de dependencias y 1 del consumidor auxiliar |

## Documentación y evidencias

| Documento | Contenido |
|---|---|
| [Arquitectura y componentes](docs/entrega/arquitectura.md) | Módulos, MVVM, Room y migraciones, componentes Android, integración y seguridad |
| [Manual de usuario](docs/entrega/manual-usuario.md) | Uso de la aplicación y demostración del Broadcast Receiver y del Content Provider |
| [Pruebas y validación](docs/entrega/pruebas-validacion.md) | Resultados, cobertura, reutilización de evidencias y reproducción |
| [Trazabilidad académica](docs/entrega/trazabilidad.md) | Matriz de los cinco criterios de la rúbrica |
| [Evidencias seleccionadas](docs/entrega/evidencias/README.md) | Capturas y resultados, con su procedencia y manifiesto SHA-256 |
| [Contenido del entregable](docs/entrega/contenido-zip.md) | Archivos incluidos y excluidos del ZIP académico |

El repositorio Git conserva además el archivo de auditoría del desarrollo, que no forma parte del ZIP académico:

- `docs/semana-8/`: informes por fase, registros completos y evidencias originales.
- `docs/evidencias/` y los documentos de Semanas 5 a 7.

## Limitaciones relevantes

- **Avisos.** Son notificaciones locales del dispositivo; no se envían a clientes ni a servidores. Si se deniega el permiso de notificaciones, el cambio de estado se guarda igual, sin aviso.
- **Service.** Usa `START_NOT_STICKY`: si el sistema finaliza el proceso durante un cambio, el cambio no se reintenta, aunque la transacción impide estados parciales.
- **Broadcast Receiver.** Solo actúa mientras existe el proceso de la aplicación, porque está registrado dinámicamente.
- **Content Provider:**
  - Es de solo lectura y no notifica cambios a los consumidores.
  - Su permiso de firma exige compilar el consumidor con la misma clave de depuración.
- **Interfaz.** En pantallas estrechas con fuente ampliada, la primera tarjeta del historial puede quedar parcialmente bajo el borde, aunque es accesible desplazando la lista.
- **Lint.** Las advertencias de Lint corresponden a versiones más recientes de dependencias y no se actualizaron, para conservar la configuración validada.

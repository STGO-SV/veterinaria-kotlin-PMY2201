# Inventario de pruebas

Inventario del commit `bf11d5a85525f62c056277754859d5153990d675`. Las cantidades se obtuvieron contando las anotaciones `@Test` en el código y se contrastaron con los informes XML de la ejecución del 10/12/2026. No existen pruebas anotadas con `@Ignore`.

## Resumen

| Tipo | Suites | Casos distintos | Ejecuciones en Fase 1 |
|---|---:|---:|---:|
| Unitarias JVM | 9 | 69 | 69 |
| Instrumentadas (Compose y AndroidX Test) | 2 | 19 | 38 (19 por dispositivo) |
| **Total** | **11** | **88** | **107** |

## Pruebas unitarias

| ID | Módulo | Suite | Casos | Categorías |
|---|---|---|---:|---|
| U1 | `:app` | `PresentacionClinicaTest` | 19 | ViewModels, validación, gestión de estado, concurrencia de confirmación, carga y reintento |
| U2 | `:datos` | `CalculosHistoricosTest` | 12 | Cálculo de descuentos, impuestos y redondeo |
| U2 | `:datos` | `CompraVeterinariaTest` | 13 | Carrito, inventario, confirmación transaccional, concurrencia y desbordamientos |
| U2 | `:datos` | `IdentidadClienteHistoricaTest` | 1 | Contrato de igualdad de `Cliente` |
| U2 | `:datos` | `PromocionTest` | 7 | Promoción por fecha y anotación `@Promocionable` |
| U2 | `:datos` | `RegistroVeterinarioTest` | 6 | Registro de clientes y productos, identidad y catálogo inicial |
| U2 | `:datos` | `RepositoriosClinicaTest` | 4 | Contratos de repositorio, revisión compartida e instantáneas |
| U3 | `:utilidades` | `TelefonosHistoricosTest` | 3 | Normalización de teléfonos |
| U3 | `:utilidades` | `ValidacionSemana3Test` | 4 | Validación de correo, teléfono y cantidades |

Ubicación: `app/src/test/`, `datos/src/test/` y `utilidades/src/test/`. `PresentacionClinicaTest` usa dobles de los contratos de repositorio y dispatchers controlados.

## Pruebas instrumentadas

| ID | Suite | Casos | Categorías |
|---|---|---:|---|
| I | `ClinicaComposeTest` | 9 | Interfaz Compose de extremo a extremo: compra completa, recreación de la Activity, rotación, existencias, desglose, errores de formulario e historial |
| I | `NavegacionSemana6Test` | 10 | Navegación por pestañas y menú, ventana estrecha, fuente ampliada, dos paneles, fundidos, indicadores de progreso, conservación de borradores y redimensionamiento |

Ubicación: `app/src/androidTest/java/cl/duoc/veterinariaapp/`. `ClinicaComposeTest` reemplaza las dependencias de `VeterinariaApplication` por una sesión nueva en cada caso y restaura las anteriores al terminar. La prueba de rotación restablece la rotación automática en un bloque `finally`.

## Cobertura por categoría

| Categoría | Cobertura existente |
|---|---|
| Repositorios | `RepositoriosClinicaTest`, `CompraVeterinariaTest` |
| ViewModels | `PresentacionClinicaTest` |
| Validación | `ValidacionSemana3Test`, `TelefonosHistoricosTest`, casos de `PresentacionClinicaTest` y `ClinicaComposeTest` |
| Navegación | `NavegacionSemana6Test` |
| Responsividad y accesibilidad | `NavegacionSemana6Test` (ventana estrecha, fuente ampliada, dos paneles) |
| Cambios de configuración | `ClinicaComposeTest` (recreación y rotación), `NavegacionSemana6Test` (redimensionamiento) |
| Concurrencia | `CompraVeterinariaTest.confirmarDesdeDosHilosRegistraYConsumeUnaSolaVez`, `PresentacionClinicaTest` |
| Persistencia | Sin pruebas: no existe persistencia |
| Componentes Android (Services, Providers, Receivers, Intents) | Sin pruebas: no existen componentes propios de esos tipos |

## Observación de compilación

La compilación del código de pruebas instrumentadas emite una advertencia de API deprecada por el uso de `createAndroidComposeRule` en ambas suites ([H7](hallazgos.md#h7)).

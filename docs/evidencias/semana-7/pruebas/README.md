# Informes de pruebas de Semana 7

## Pruebas unitarias con Gradle

| Módulo | Aprobadas | XML incluidos |
|---|---:|---|
| app | 19 | [PresentacionClinicaTest](unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml) |
| datos | 43 | [CalculosHistoricosTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml) · [CompraVeterinariaTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml) · [IdentidadClienteHistoricaTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml) · [PromocionTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml) · [RegistroVeterinarioTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml) · [RepositoriosClinicaTest](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml) |
| utilidades | 7 | [TelefonosHistoricosTest](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml) · [ValidacionSemana3Test](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml) |

## Pruebas instrumentadas

| AVD | Android | Ejecución | Aprobadas | Informe XML |
|---|---|---|---:|---|
| Pixel 6 API 35 | 15 | 03/12/2026 | 19 | [XML de Pixel 6 API 35](instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml) |
| Medium Phone API 37.0 | 17 | 02/12/2026 | 19 | [XML de Medium Phone API 37.0](instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml) |

Las corridas cubren 69 casos unitarios distintos y 19 casos instrumentados distintos, para un total de **88 casos**. Se aprobaron **107 ejecuciones** al sumar las 69 unitarias y las 38 instrumentadas de ambos AVD. Todas registran cero fallos, errores y omisiones.

## Android Lint

[Informe XML de lintDebug](lint/lint-results-debug.xml) con 0 errores y 8 advertencias de versiones.

El [manifiesto de trazabilidad](manifiesto-evidencias.md) consigna tareas, procedencia, fechas, resultados, sumas SHA-256 y los metadatos de entorno normalizados.

[Índice visual](../README.md) · [Informe de validación](../../../validacion-semana-7.md)

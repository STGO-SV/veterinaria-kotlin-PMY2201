# Manifiesto de evidencias técnicas

Las corridas corresponden a la revisión productiva **e706d2c30e2f36ad6d860fbb4a63ce4ca5eca66e** de la rama semana-7. La asociación se establece por las fechas de ejecución, la conservación de los archivos y el cotejo con las suites de esa revisión. Los XML de Gradle carecen de un campo de commit.

## Procedencia

| ID | Tipo y entorno | Tarea Gradle | Origen del XML |
|---|---|---|---|
| U1 | Unidad JVM, aplicación | :app:testDebugUnitTest | Salida XML de Gradle del módulo app, variante debug. |
| U2 | Unidad JVM, modelo | :datos:test | Salida XML de Gradle del módulo datos. |
| U3 | Unidad JVM, utilidades | :utilidades:test | Salida XML de Gradle del módulo utilidades. |
| I1 | Pixel 6 API 35, Android 15 | :app:connectedDebugAndroidTest | Informe conectado de la variante debug preservado por AVD. Coincide por SHA-256 con la salida de Gradle de la última corrida. |
| I2 | Medium Phone API 37.0, Android 17 | :app:connectedDebugAndroidTest | Informe conectado de la variante debug preservado por AVD. |
| A1 | Android Lint, variante debug | :app:lintDebug | Salida XML de Android Lint convencional, variante debug. |

## Resultados por archivo

Las horas se expresan en horario de Chile continental (UTC−03:00). Para las pruebas se usa la marca del XML. Para Lint se usa la fecha de escritura del archivo, porque su XML carece de marca de ejecución. La notación 0/0/0 indica cero fallos, errores y omisiones.

| Archivo incorporado | Origen | Fecha y hora | Casos | Resultado |
|---|---|---|---:|---|
| [TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml](unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml) | U1 | 02/12/2026 13:18:42 | 19 | 19 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml) | U2 | 02/12/2026 13:18:29 | 12 | 12 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml) | U2 | 02/12/2026 13:18:29 | 13 | 13 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml) | U2 | 02/12/2026 13:18:29 | 1 | 1 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml) | U2 | 02/12/2026 13:18:29 | 7 | 7 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml) | U2 | 02/12/2026 13:18:29 | 6 | 6 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml) | U2 | 02/12/2026 13:18:29 | 4 | 4 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml) | U3 | 02/12/2026 13:18:18 | 3 | 3 aprobados, 0/0/0 |
| [TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml) | U3 | 02/12/2026 13:18:18 | 4 | 4 aprobados, 0/0/0 |
| [TEST-Pixel_6_API_35(AVD) - 15.xml](instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml) | I1 | 03/12/2026 11:09:45 | 19 | 19 aprobados, 0/0/0 |
| [TEST-Medium_Phone_API_37.0(AVD) - 17.xml](instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml) | I2 | 02/12/2026 13:45:52 | 19 | 19 aprobados, 0/0/0 |
| [lint-results-debug.xml](lint/lint-results-debug.xml) | A1 | 02/12/2026 13:19:05 | — | 0 errores, 8 advertencias |

## Integridad y datos de entorno

Los dos informes instrumentados son copias byte por byte. En los nueve XML unitarios se sustituyó solamente el valor de hostname por host-local. En Lint se sustituyeron las ocho apariciones de la ruta absoluta a gradle/libs.versions.toml por esa ruta relativa. Se comprobó que el resto de cada XML coincide con el original, incluidos los casos, los resultados y las fechas. Los originales se conservan fuera del repositorio.

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| [TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml](unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml) | Nombre de host anonimizado | aa1dec6e661c4c16a1e6dff5f098a006c62b46a94ebf1662cf62292ffc6302be | 7ceeb99442bd7d03fd0887944cc57c81d858122057b1cf0fc127ad2b33960a8a |
| [TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml) | Nombre de host anonimizado | 6d629227151350cd766f91516cd680caf6d210eaf71965418aa1cc78802158a2 | 3bef0268dfa7e9d7a39a0c0eb2f2efde3e287b2eae9ad083b42c7ff5991c14d1 |
| [TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml) | Nombre de host anonimizado | 3ffed9f04b4cf82892ee5214bcabcbe9caa6b749ea8fc086f3245ab7a4daae30 | 71016ab6fa40d8083f66addf801e8e9d4d1c1ea109787b92223ec0c94ed3ed44 |
| [TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml) | Nombre de host anonimizado | 570b5d9a7b89f78e1002eb022ee2935662afe731ce381827749f01f5c1ce8a3d | a2ffc9d0ed60c8a40e18e36ad072f1c1612d461b69edd8f5c397a1c378e0c6d6 |
| [TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml) | Nombre de host anonimizado | b7283f05fcb99406cf16e54a24bbd41ec1e7d82fb2225c3b7feb7a5f2bad7d5e | e45cc2a1e9e4fea6844379dbaded051d8ca47362dc4db04f777d7de82a105e2c |
| [TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml) | Nombre de host anonimizado | e2b6d3cd7e6001fc73cd3ef0d4a12aeab8a80589a09d6c4b48cf90afefc8b366 | 6c1cde6a160fe23e321267afd3caa68c22d45779ee89e2871a022d22298d78e7 |
| [TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml](unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml) | Nombre de host anonimizado | b54fdbcab7074e0b4f4fe3a4bdc269506c01dece11ff978143a14ffe1b580475 | 807e17fd7d84d568bdcdfddc3b974093a0867fbf74332e1c9c978fb75443d6a8 |
| [TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml) | Nombre de host anonimizado | d2b1c9189afa1d8f74db669f9578499df16eea74447fc90b53a3d13ae99e0daa | 8a327ccb843f5334944688a8a8c86240dc449bc9d8489dabf34758398aa62a9f |
| [TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml](unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml) | Nombre de host anonimizado | 6dbde0c608e7630b05358d92c2b0f1f0a4aa054a3c5599a05fa5f999aefe43cf | 7bfb51a52e7ced270c3493de8acb91501aa8d7cced50fc3f2c771536e93291fe |
| [TEST-Pixel_6_API_35(AVD) - 15.xml](instrumentadas/pixel-6-api-35/TEST-Pixel_6_API_35%28AVD%29%20-%2015.xml) | Original íntegro | 2d8ccfc4d841a3fccf0b65ecfde245e64c28788bf55b6a4a1216559a6c9447a9 | 2d8ccfc4d841a3fccf0b65ecfde245e64c28788bf55b6a4a1216559a6c9447a9 |
| [TEST-Medium_Phone_API_37.0(AVD) - 17.xml](instrumentadas/medium-phone-api-37/TEST-Medium_Phone_API_37.0%28AVD%29%20-%2017.xml) | Original íntegro | 55b95ee831e81b634b26511d2509176c160d10d39f6cf82294c6afd95e516576 | 55b95ee831e81b634b26511d2509176c160d10d39f6cf82294c6afd95e516576 |
| [lint-results-debug.xml](lint/lint-results-debug.xml) | Ruta local convertida a relativa | 3fe5e217540e4f7405e37ee5d380206a49a752547b631d8560069c78da02b38e | e0886a645be84b501dffca78dc5e908b225728c69256fffa703fcf739da5f301 |

[Índice de informes](README.md) · [Manifiesto visual](../manifiesto-evidencias.md)

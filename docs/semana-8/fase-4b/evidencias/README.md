# Evidencias de Fase 4B

Artefactos de la secuencia formal del 11/12/2026, rama `semana-8`, organizados por tipo de comprobación y por dispositivo.

Commits y APK de origen:

- El código productivo corresponde al commit `4d8b6dad8520e8b41c945645bf7fc8df4fc340e4`.
- Las pruebas instrumentadas nuevas corresponden a `40f2efa31557a291c69ee2903e30a4ceb91fd508`.
- El procedimiento de navegación corresponde a `5a5766c0b061d2f39aa42ade6e1eac657b25fd9a`.
- Los pasos con el APK de partida usan el APK compilado desde el código de Fase 4.

El HEAD de cada paso figura en la primera línea de su registro de Gradle y en [Validación de Fase 4B](../validacion-fase-4b.md#commits-validados). Los informes XML de Gradle no contienen un campo de commit; la asociación se establece por ese HEAD. Las horas corresponden a Chile continental (UTC−03:00); las marcas de los XML están en UTC.

Los resultados y su interpretación se encuentran en [Validación de Fase 4B](../validacion-fase-4b.md) y en [Diagnóstico de L8](../diagnostico-l8.md). Las evidencias de Fases 1 a 4 no se modificaron.

## Estructura

| Directorio | Contenido | Comprobación |
|---|---|---|
| [`unitarias/app/`](unitarias/app/), [`unitarias/datos/`](unitarias/datos/), [`unitarias/utilidades/`](unitarias/utilidades/) | XML de las 19 suites unitarias (paso 05) | V2 |
| [`lint/`](lint/) | XML de Android Lint, variante debug (paso 06) | V3 |
| [`manifiestos/`](manifiestos/) | Manifiestos combinados de debug y release (pasos 01 y 04) | V7 |
| [`instrumentadas/pixel-6-api-35/`](instrumentadas/pixel-6-api-35/) | Paso 07: XML, código de salida, `device-info.pb` y 83 registros de Logcat en `logcat/` | V4 |
| [`instrumentadas/medium-phone-api-37/`](instrumentadas/medium-phone-api-37/) | Paso 11; mismo contenido | V4 |
| [`instrumentadas-sin-correccion/pixel-6-api-35/`](instrumentadas-sin-correccion/pixel-6-api-35/) | XML y registro de Gradle de `RaizDeTareaTest` ejecutada sin el primer envío del receptor, antes de la secuencia formal | Reproducción |
| [`navegacion-antes/pixel-6-api-35/`](navegacion-antes/pixel-6-api-35/) | Paso 08, APK de partida (ver el detalle bajo la tabla) | Reproducción de L8 |
| [`navegacion-antes/medium-phone-api-37/`](navegacion-antes/medium-phone-api-37/) | Paso 12; mismo contenido | Reproducción de L8 |
| [`navegacion/pixel-6-api-35/`](navegacion/pixel-6-api-35/) | Paso 09, APK corregido; mismo contenido | V5 |
| [`navegacion/medium-phone-api-37/`](navegacion/medium-phone-api-37/) | Paso 13; mismo contenido | V5 |
| [`procedimiento-fase-4/pixel-6-api-35/`](procedimiento-fase-4/pixel-6-api-35/) | Paso 10, `validacion_fase4.py` con el APK corregido: mismo tipo de contenido que en Fase 4, con 21 capturas y sus jerarquías | V6 |
| [`procedimiento-fase-4/medium-phone-api-37/`](procedimiento-fase-4/medium-phone-api-37/) | Paso 14; mismo contenido | V6 |
| [`exploracion/l9-actualizacion-api-35/`](exploracion/l9-actualizacion-api-35/) | Comprobación exploratoria de L9: script, órdenes ADB con sus salidas y tres volcados de `dumpsys activity recents` | L9 |
| [`ejecuciones-descartadas/`](ejecuciones-descartadas/) | Artefactos que acreditan las incidencias I1 a I4 | Incidencias |
| [`registros/gradle/`](registros/gradle/) | Salida de cada paso, incluidos los intentos descartados, y resumen de comandos con códigos de retorno | V0 a V6 |
| [`registros/emulador/`](registros/emulador/) | Salida del proceso de cada sesión de emulador | Entorno |
| [`manifiesto-sha256.txt`](manifiesto-sha256.txt) | SHA-256 de todos los artefactos de este directorio, salvo este índice y el propio manifiesto | Integridad |

Cada directorio `navegacion-antes/<dispositivo>/` y `navegacion/<dispositivo>/` contiene:

- `resultado.json`, con las comprobaciones, las 54 instantáneas de pila y tareas, y los recuentos de Logcat;
- `comandos.txt`, con las órdenes ADB, sus códigos de retorno y sus salidas;
- `logcat-aplicacion.txt` y `logcat-apariciones-externas.txt`;
- 14 capturas con sus jerarquías de interfaz;
- 54 volcados de `dumpsys` en `dumpsys/`.

## Procedencia

| Artefacto | Tarea o comando de origen | Ubicación de origen |
|---|---|---|
| XML unitarios | `:datos:test --rerun :utilidades:test --rerun :app:testDebugUnitTest --rerun --continue` | `*/build/test-results/` |
| XML de Lint | `:app:lintDebug --rerun-tasks` | `app/build/reports/lint-results-debug.xml` |
| Manifiestos combinados | `:app:processDebugMainManifest` (dentro de `assembleDebug`) y `:app:processReleaseMainManifest` | `app/build/intermediates/merged_manifest/<variante>/` |
| XML instrumentados, `test-result-exit-code.txt`, `device-info.pb`, Logcat | `:app:connectedDebugAndroidTest -PdemostrarProgreso=false`, una corrida por AVD | `app/build/outputs/androidTest-results/connected/debug/`, copiado al terminar cada corrida. Se excluyeron los `test-result.pb`, que duplican en binario el contenido del XML. |
| Pruebas sin la corrección | `:app:connectedDebugAndroidTest -PdemostrarProgreso=false -Pandroid.testInstrumentationRunnerArguments.class=cl.duoc.veterinariaapp.RaizDeTareaTest` con el primer envío desactivado temporalmente, sin confirmar (código de retorno 1: 3 fallidas de 4) | Igual que el anterior |
| Navegación | [`navegacion_fase4b.py`](../../herramientas/navegacion_fase4b.py) | Directorio indicado con `--salida` |
| Procedimiento de Fase 4 | [`validacion_fase4.py`](../../herramientas/validacion_fase4.py) | Directorio indicado con `--salida` |
| Exploración de L9 | `l9.py`, incluido en el directorio | Directorio temporal de diagnóstico |
| Registros de Gradle, de los procedimientos y del emulador | Redirección de la salida estándar y de error de cada paso o del proceso `emulator` | Directorio temporal de diagnóstico |

Los registros de Logcat y `device-info.pb` de las pruebas instrumentadas se reubicaron sin modificar su contenido, como en las fases anteriores. Estaban en el subdirectorio con el nombre del dispositivo y pasaron a `logcat/` y a la raíz del directorio de cada dispositivo, para que las rutas no superen el límite de 260 caracteres de Windows.

Las sesiones de emulador se describen en [Validación de Fase 4B](../validacion-fase-4b.md#entorno). La sesión 1 de API 35 es anterior a la secuencia formal y abarca el diagnóstico, las pruebas sin la corrección y la exploración de L9. El resumen de comandos conserva también las líneas de los intentos descartados.

Las copias de la base de datos consultadas por los procedimientos se eliminaron al terminar y no forman parte de las evidencias. No se incorporaron APK, bases de datos ni credenciales. Los datos son ficticios: `Cliente Ficticio Fase3`, `cliente.fase3@example.cl`, las mascotas Rex y Bobi, y en el procedimiento de Fase 4 las mascotas Toby, Luna, Kira y Milo.

## Ejecuciones descartadas

| Archivo | Incidencia | Contenido |
|---|---|---|
| `09-navegacion-api-35-intento-1-resultado.json` | I1 | Resultado de 213 de 229 con el panel de notificaciones desplegado |
| `i1-panel-desplegado-tras-paso-10-intento-1.png` | I1 | Panel de notificaciones desplegado sobre la aplicación al terminar el intento 1 |
| `i2-08-navegacion-antes-api-35-intento-2-diagnostico.png` | I2 | Captura tomada por el procedimiento al fallar la preparación: panel desplegado |
| `i2-08-navegacion-antes-api-35-intento-2-comandos.txt` | I2 | Órdenes ADB de la preparación fallida |
| `08-navegacion-antes-api-35-intento-3-resultado.json` | I3 | 201 de 229 con L8 reproducida (sustituido por el intento 4) |
| `09-navegacion-api-35-intento-3-resultado.json` | I3 | 228 de 229 con el falso fallo de N14 en N12-R3 |
| `i3-09-navegacion-api-35-intento-3-N12-R3-tras-atras.txt` | I3 | Volcado con `DetallePedidoActivity` marcada `finishing=true` en estado `STOPPING` |
| `i4-09-navegacion-api-35-intento-4-diagnostico.png` | I4 | Diálogo «Process system isn't responding» del emulador |
| `i4-anr-sistema-api-35-sesion-3.txt` | I4 | Extracto de Logcat con «ANR in system» y la carga de `system_server` |

Estos artefactos documentan fallos y no se usan como evidencia de aceptación.

## Tratamiento de los artefactos

- **Original íntegro:** copia byte a byte del archivo producido por la herramienta.
- **Copia derivada:** copia en la que solo se sustituyeron datos del equipo.
  - Los XML unitarios cambian el atributo `hostname` por `host-local`.
  - Los registros, los `comandos.txt`, `l9.py` y el XML de Lint sustituyen la ruta del repositorio por `<repositorio>`, la del directorio temporal de diagnóstico por `<temporal>`, la carpeta del usuario por `%USERPROFILE%` y el nombre del equipo por `host-local`.
  - Los registros del emulador cambian además la extensión `.log` a `.txt`, porque `.gitignore` excluye `*.log`.
  - Se conservan la codificación y los finales de línea.
- **Renombrado:** original íntegro guardado con un nombre que indica el paso, el intento o la incidencia a que corresponde.

Los originales de las copias derivadas se conservan fuera del repositorio. Sus SHA-256 permiten contrastarlos:

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AgendaViewModelTest.xml` | Host anonimizado | `7285a28c3f474a5a208a693908f157970a0e1800bc2c63f5973495f3c42576cf` | `3d198970cc3c66bc2471ac9c150eea82a2c82aaab8d9bbb200a0707073d44785` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AlmacenamientoViewModelTest.xml` | Host anonimizado | `28e1689477781423635a8b782e5a5b5efc6f466681769c573f4e0c366461dad7` | `611ef3954c4c4f84d7fcd4a547941c086b29b5a45389d2f28ebf00d7940c4c40` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.DetallePedidoViewModelTest.xml` | Host anonimizado | `43b17766d078a0f9f04425f48cf950d0f19f65b78b2e42662e7f263573d2a618` | `4856d8e0fd9710de0243fbf2071e430f2cad32ff24761dbc2373ef6c407e030c` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml` | Host anonimizado | `32199e97e67563c62f40f25cfeb54c3e2a090e9865f8b10ae613c6dbd436d306` | `c49668874149712e02910263078692e2e7df9a25889c79d9b3cbbf5e250123fa` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.ResumenCompartidoTest.xml` | Host anonimizado | `de6a19b5c66458b8bdf6752dcff2860bbb706e21f0e17f93b091f937b44ad26a` | `c3604a5bbc1a2053d200e4a49ded2738f2b12ce2fe6900a72d7273715f9c6782` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.SolicitudExternaTest.xml` | Host anonimizado | `58f06831afaefc377376b89018a74f59b623cae53916e0d5bce21c2e23558008` | `c99ad3b577561b0c5949529135f24ac9bdda5d511e4724baf37f3db71623ec6f` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.persistencia.MapeoPersistenciaTest.xml` | Host anonimizado | `c1d3f83038a77acdb9861174d812ec0d1dcc2db1e74a84c1b0fd8879a97d3048` | `fa2b6d4961712f24daed276df6f5da96c42a40e17ceb104031cf30ba51e79e53` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.AgendaVeterinariaTest.xml` | Host anonimizado | `1400a4139a16d8b85e5b1df5477b9605b312de2060e8bd4117aa7dbd2054393f` | `8535297cd04986a143db45721a9d9fc182f76257043ade8a1779bf28c9d36bbb` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml` | Host anonimizado | `6515681912b3057dd7eae108c2d694bfe173c320e38a29f03c3408464bcdcc4e` | `b45c04a049c888536a0712d087accdae03da4bd61aace77aefe8883175d5ba10` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml` | Host anonimizado | `b1c12b59a863d61b48a66995121c497b81b699874021d1c441fd68a340188c9a` | `d4a4adc2c493feeb2782f4cdec630a664437956fecf10c24a6c8e27171c02fc2` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ConsultaPedidoTest.xml` | Host anonimizado | `472a40ee0a6e0e4bfec7dd44761f3e1408d46ca64c8acb6747318dc2172accdc` | `02bfc56e74fa1628ac47390a9ddee09b0f484a669edd503e3f5e9ed7024bf58a` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml` | Host anonimizado | `518d43f74eb5e095e4244149d1e4ba3e84c6d61c81a8d92717238d6694eaab84` | `fbeabd0d574cb93e264e60760ce1cba45e15be073fc9da61fe13257eb76f4f8c` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml` | Host anonimizado | `e3d8afd31b7031ef0d14abf4149fd977dae69bea9c744302a3b9679dd713ac39` | `f6bcff30267053b946bbca985d6613354133f32a014d0e98283a8c4994542876` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml` | Host anonimizado | `3d65bf596f897b30f44e04911c6f360208cf969287824f96ba0d15ca2dca8d93` | `0afe8a4497b6dd7e0ef790093fe9a98cdbd73d177ff3d3e589ba19ab01e6207b` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ReglasCompartidasTest.xml` | Host anonimizado | `e65bd6c3d2f8437c5fb3102c4a462ed68304adb6ccd8157fbbede3d33b8bf848` | `592bd80df4ef556a707507a4a5a2853ebf121393df8f6e4d76a5c8ed287266bc` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml` | Host anonimizado | `acd80022d10601cd80ba8c22f750e78131839809321d3c4d0532a54e83d18744` | `85fa1ba6fd31c0a405539ff93d174dbdd0afdab0dc397c2cb5c575c82af83ec6` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.SeleccionClienteTest.xml` | Host anonimizado | `17857ae931d84e0d7d62fdc2de63b1d0ed3944352cd07c3d9af8cd5e74894a2b` | `c679853827301ea31b00f35431666cc4f158ee04a71d324a1fe6f47367c83f42` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml` | Host anonimizado | `8381a7698f776bf32c4b4ddd2d37b098e10f880295b2c6d35cfe4b93609db1f3` | `ee1569e5f6d037a869b31f58e1ea0e1e07443fc5284b4036b0b61bbe4c277e87` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml` | Host anonimizado | `b3e281c85e19b13ab4558697e4e2e29ab35663e96bf33487a7465dadc9c181c4` | `5c9f66a24342415d8119f94e512c8f256de9fea99d776bd4b07bcfd031dcfa57` |
| `lint/lint-results-debug.xml` | Rutas sustituidas | `b0fbed2c97d561f0ff70cb679d713525e5ea90f1b5d77ccaee4efd004b0763d8` | `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c` |
| `navegacion-antes/pixel-6-api-35/comandos.txt` | Rutas sustituidas | `4fa8bcc26e3e593bc51744aaf8c96683812baea44c0b67a47cf31da988490d9d` | `bc1f73f94529f2e2707218b5ca6179875a4ae26f0ca961440e3b577643d2f838` |
| `navegacion/pixel-6-api-35/comandos.txt` | Rutas sustituidas | `1257d93b40aa7bd13919f9cce3ad7c2171419637ad219fe7231d033d8ea25bf6` | `cf6a093e820610450a8b9b2acf3f42793a3db7991dccc38bff1c58386b672617` |
| `procedimiento-fase-4/pixel-6-api-35/comandos.txt` | Rutas sustituidas | `6933ee96765e6a0e5053e1797b187222de6624088063d987b58b02bbe5ed8fc4` | `418bce6cc1e504473db1997041f351fe5ee2a224623acf0e95c7ed8d483c1fad` |
| `navegacion-antes/medium-phone-api-37/comandos.txt` | Rutas sustituidas | `22674f3b125a92933397f35f6f51d44b455f5d7c5913004d5aa003fc43b9cea0` | `2b9bfed24aae76549f2245e604c5d51ad761c26f65ea71c7955a38a55eec6f3e` |
| `navegacion/medium-phone-api-37/comandos.txt` | Rutas sustituidas | `7dfb3555eada20fb3ce56e956e090128be79ca5c31f56d8c03b8436c25dd6a9e` | `adc158c8a7d92ab8457b1e323471f0928863023df4dea8ea01e9599a8fb7bd8f` |
| `procedimiento-fase-4/medium-phone-api-37/comandos.txt` | Rutas sustituidas | `dc88b61a354a7321ff65dab9d3325862aed50746ec139031185a20258419f1ce` | `02b4cf9d57125c963299ef66c44cd07f0179d6fbabf330c64145e0e89c4e91b2` |
| `instrumentadas-sin-correccion/pixel-6-api-35/TEST-RaizDeTareaTest-sin-correccion.xml` | Renombrado | `033a778d93e80d0374ef634427f0c68d477b394e32f6c867a81ba9aab51e2a79` | `033a778d93e80d0374ef634427f0c68d477b394e32f6c867a81ba9aab51e2a79` |
| `instrumentadas-sin-correccion/pixel-6-api-35/registro-gradle.txt` | Rutas sustituidas; renombrado | `833f03d76d66026ea1fdd470fee97c1c57054a2cb95487dcffb60b637cf7d461` | `594f54852f79bded5de11cab0a52d930e279e8dcf6211cae946ceb62a849e3ae` |
| `exploracion/l9-actualizacion-api-35/l9.py` | Rutas sustituidas | `f2a219d81d23111d54c1e24d552e63dc84b35a303107ba832c73fbf0cad4543a` | `2b28489b516ca34e53b08b5ad6f747d1c2a917bd72aefce740242afe7ffb2225` |
| `ejecuciones-descartadas/09-navegacion-api-35-intento-1-resultado.json` | Renombrado | `4f941f3bc68a8d22496b1a7749cd2f82d995430c88294ca0a3affe508427e412` | `4f941f3bc68a8d22496b1a7749cd2f82d995430c88294ca0a3affe508427e412` |
| `ejecuciones-descartadas/08-navegacion-antes-api-35-intento-3-resultado.json` | Renombrado | `24a3e66b016a37e3fd7e85dc44d854ef223828f0096c3301f79e946c32abef9e` | `24a3e66b016a37e3fd7e85dc44d854ef223828f0096c3301f79e946c32abef9e` |
| `ejecuciones-descartadas/09-navegacion-api-35-intento-3-resultado.json` | Renombrado | `28ffeaa4fea0d6735c61c95f35f3646d66f00ca50dbd89631bd5d9dff03b95f0` | `28ffeaa4fea0d6735c61c95f35f3646d66f00ca50dbd89631bd5d9dff03b95f0` |
| `ejecuciones-descartadas/i1-panel-desplegado-tras-paso-10-intento-1.png` | Renombrado | `26c7bcab5c12615ae11f8db49652ed991b504be562515fdd0c2aadc2b94ef124` | `26c7bcab5c12615ae11f8db49652ed991b504be562515fdd0c2aadc2b94ef124` |
| `ejecuciones-descartadas/i2-08-navegacion-antes-api-35-intento-2-diagnostico.png` | Renombrado | `7b48134f29685a66e50634608a5e56d938039f0de73f2d6028784a6a6ce62407` | `7b48134f29685a66e50634608a5e56d938039f0de73f2d6028784a6a6ce62407` |
| `ejecuciones-descartadas/i2-08-navegacion-antes-api-35-intento-2-comandos.txt` | Rutas sustituidas; renombrado | `98cbe6cf04f612c412989e816c8847bfaa9b2af9eeedb5807271c9ccb73dc0b6` | `bb9a2fac478f4cdb610c0e28f92ba0ef116a373ccd5e1e48d32d639506b3c847` |
| `ejecuciones-descartadas/i3-09-navegacion-api-35-intento-3-N12-R3-tras-atras.txt` | Renombrado | `c6c1a4292dbdaf8b40e7e84e2381f7fee443bd668e674088d9d1389c0dee6a29` | `c6c1a4292dbdaf8b40e7e84e2381f7fee443bd668e674088d9d1389c0dee6a29` |
| `ejecuciones-descartadas/i4-09-navegacion-api-35-intento-4-diagnostico.png` | Renombrado | `aea6d0ee89c70e4979c4ea5045f28126e34c40cae726e4350030a6feb48a201f` | `aea6d0ee89c70e4979c4ea5045f28126e34c40cae726e4350030a6feb48a201f` |
| `ejecuciones-descartadas/i4-anr-sistema-api-35-sesion-3.txt` | Renombrado | `dc17ae71bba28ca0ce0444255d6055e0e76d220e7a92f2ee01ff65a41dc49724` | `dc17ae71bba28ca0ce0444255d6055e0e76d220e7a92f2ee01ff65a41dc49724` |
| `registros/gradle/06-lint.txt` | Rutas sustituidas | `8f95957d87ea27af1b69d37636f136ae9906d6bdc04be8090b11a847fefafce2` | `67c93219a60c7d7252ca5a7033a658d118c0537e7d350dc7a72d9a54630922e4` |
| `registros/gradle/07-instrumentadas-api-35.txt` | Rutas sustituidas | `e244e46af087430f8f99eab4a72dad0182c7222a42e3d898e09d8e10c3821987` | `c549d8211e080060406f7e8b9abf20048124506f3e7614153b7e04fd7e98d979` |
| `registros/gradle/08-navegacion-antes-api-35-descartada-1.txt` | Rutas sustituidas | `770fe78b30dff2216632691dfd360e56797d0c9c45ebeb319c213c3296a87fb7` | `ca543b5e3056cc868b8517482439e08ee743843801a54e077efc80c076fe0871` |
| `registros/gradle/08-navegacion-antes-api-35-descartada-2.txt` | Rutas sustituidas | `48431f41c932b37badcd6ff94487f4e9f2eb7834acb15753c6053e6f0aa5511a` | `e405128c495a089d40690cff4e3296047ac5ce04dc39113cb0479480ed6feacb` |
| `registros/gradle/08-navegacion-antes-api-35-descartada-3.txt` | Rutas sustituidas | `d15060bc2060ffd0e17be3fdb7d647afc19655b62b7dae4196988ffb9a34291c` | `e8fb6203a96116cbea4fc18ed42b5c89ba24b662cd9f42214498845c21bacd5f` |
| `registros/gradle/08-navegacion-antes-api-35.txt` | Rutas sustituidas | `e4e9f5a1ddc6c5b8fc1c2bf442f3cc93616f9ff72345f023d2876d0ff0dea462` | `2f61ef8f27a39d42b7da59a779c00b6ed4f82f8eb1e3ff79d2876ee5024654df` |
| `registros/gradle/09-navegacion-api-35-descartada-1.txt` | Rutas sustituidas | `bddb6c0b87e4f41ff939f69c7219b6f9df19788427ab961544d1c0b76d678e47` | `22ef6ae0160ceb5712025fb3436d893895c0c71acdb0f4c5c4aba69a4f51b02e` |
| `registros/gradle/09-navegacion-api-35-descartada-2.txt` | Rutas sustituidas | `38df1fc1a57a832d96d1ecd036c6cb471a6df827953c51dec2890c2143fe1924` | `3950797e4fad0d6e4642a5905d00d1e41220067a8da46ccd2775fbb5515c361c` |
| `registros/gradle/09-navegacion-api-35-descartada-3.txt` | Rutas sustituidas | `3be2cc4e081b1847c2ec560799835889fa738c5464c42d85f0bdc854ba06c9b5` | `dbfdbcd8cac4a00d717122f72ecde860fa3d30696a20b87274d8791f6c846e47` |
| `registros/gradle/09-navegacion-api-35-descartada-4.txt` | Rutas sustituidas | `aad10c83121b39c641fdd295d17d053dce893886411ab868a67e4f93b9999994` | `4174fea9c5ca071870dfb1e5aa5cd98a2b47091a858c77f1b5e2935d8adf2d6c` |
| `registros/gradle/09-navegacion-api-35.txt` | Rutas sustituidas | `03fb17ac481dc21e49cc5586037960bdb68a7c65cb75ea210ddf8d639cb58419` | `654599a4a5062a89065e8be4f7f4679bd5bf4d424058a3130c38dbd4a6e73dfd` |
| `registros/gradle/10-validacion-adb-api-35-descartada-1.txt` | Rutas sustituidas | `fd8590153f9af93a4e88e4d5e3996b90a71b0ce8799dc1acd581ed1532133477` | `8ce227cc014dc7d0a3fd10d18fd711375e6114ad755c75f1f09b86fc6b1162de` |
| `registros/gradle/10-validacion-adb-api-35-descartada-2.txt` | Rutas sustituidas | `796e02ade27f7da0cd562af3efd70b6e17c3bd8dc9a7a32a41c7c3e136e2a2aa` | `af6235c195e0c76e73fff62ff0fc9fbb21a5ea588ab780ed3fd4202b66873a3f` |
| `registros/gradle/10-validacion-adb-api-35.txt` | Rutas sustituidas | `91aae96e545ff9818652b08aff289e86987b3e2967d5424f80fca3da57613314` | `156d0d2734c178f6e22ee8dd6531f014867843e53b4847c62bf27695986198dc` |
| `registros/gradle/11-instrumentadas-api-37.txt` | Rutas sustituidas | `d43e61edcf7b23ac52c1f8642fa022fc2268ab91d60bda2092686a6902f20227` | `9fc352d7f78c28eee1aa0c71b240551b38efab086bdbe198538b9e07552c7a51` |
| `registros/gradle/12-navegacion-antes-api-37.txt` | Rutas sustituidas | `018753c06d15fcf6c810bf6b24602e3063d4066dfe7ef0f4aa337cd80dfb18df` | `f8a306a5cb18166934d2cd5ca02ccc8af7c455451a7071d43e26548d7d0a7290` |
| `registros/gradle/13-navegacion-api-37.txt` | Rutas sustituidas | `da1d83ebf645846004e966bd6a3e3db996c90abf19d7c8003ea89cd64c1f6428` | `db0d9abcef64a5bce66a6308f03ed9bd0e4e444495bf705c5d180365072bb255` |
| `registros/gradle/14-validacion-adb-api-37.txt` | Rutas sustituidas | `5c63504020a1b869a1068d6e59e244de1001ddadb6296cd376f040af7655654b` | `b7b105121dd21eb291c578fd9c17b154e81c046884f0af55368a56c8ac3973e0` |
| `registros/gradle/resumen-comandos.txt` | Rutas sustituidas | `51078abe5f3904efff2d88a3fe12ada7ae8512a719dc63aaa44f8628bb89f287` | `e95a6fdc6cfff7e6db33f77443a4c2a55c93110b5256afc0b74207a5c9b2c6a6` |
| `registros/emulador/emulador-medium-phone-api-37-sesion-1.txt` | Rutas sustituidas; extensión `.txt` | `67504b17e12c9024c711ccc54b986be5e4986ae13d927abf9953bf271b271b85` | `50f2fe7022968049cb466ffeb0d155e12bac3dd787a7e6c8db7daf004808c7e9` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-2.txt` | Rutas sustituidas; extensión `.txt` | `4365cfdc816d21e3fdb69b67ac3c2e2c1de677055f0f8ff96d4bc29b4fda2280` | `f8659a372fe5bdec9a4151f8f6e40e7bd0ef538d5872fcd7ca2cd15c50e141c8` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-3.txt` | Rutas sustituidas; extensión `.txt` | `8df95503eb72c322000a17352a5d8b393a86af1451a0106d9133c9d7764fd9f3` | `7057ec7bfebcd1ca021337537c20dad169eca01f6f796ed7c2379f86b624da22` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-4.txt` | Rutas sustituidas; extensión `.txt` | `4ec0785ecdb0feed228d35c876d0d6ecedcb6b67df308f96cc3ced59bbb644e2` | `8baca40bcc205f0095c1fc44bb96a68e262beb993a6f6e7ae776ceeea2a32035` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-1.txt` | Rutas sustituidas; extensión `.txt` | `c75d22bf085fac187bfd1fc77d1bab496e855d7dcad01276f46c4d13c9080ed2` | `3c036542a87790c51d633763513578e53b359e4711f46f7e409c518ee608d76b` |

Los demás artefactos son originales íntegros. El SHA-256 original del XML de Lint (`1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c`) coincide con el de la línea base y Fases 2 a 4. Los manifiestos combinados y la copia derivada del XML de Lint son idénticos byte a byte a los de Fase 4.

Codificación:

- Windows-1252, la codificación de la consola utilizada: los registros de Gradle de los procedimientos (pasos 08 a 10 y 12 a 14, incluidos sus intentos descartados).
- UTF-8: los demás registros de Gradle, los `resultado.json`, los `comandos.txt` y los extractos de Logcat.

## Capturas del procedimiento de navegación

Cada captura (`.png`, 1080 × 2400 en vertical y 2400 × 1080 en horizontal) se acompaña de la jerarquía de interfaz (`.xml`) obtenida a continuación con `uiautomator dump`. Se verificó visualmente el contenido de cada captura de los cuatro directorios de navegación.

| Archivo | Estado que acredita (APK corregido) | Escenario |
|---|---|---|
| `01-n01-inicio-desde-icono.png` | `MainActivity` en la sección Clientes tras pulsar el ícono | N01 |
| `02-n02-enlace-en-frio.png` | Historial de pedidos con PED-001 tras la URI con la aplicación cerrada | N02 |
| `03-n08-recreacion-tras-enlace.png` | Sección Clientes conservada en horizontal tras recibir la URI y elegir Clientes | N08 |
| `04-n04-enlace-con-agenda.png` | Historial tras la URI con un formulario de la agenda abierto | N04 |
| `05-n05-selector-compartir.png` | Selector del sistema («Sharing text») abierto desde «Compartir pedido» | N05 |
| `06-n15-enlace-no-admitido.png` | Aviso «Enlace no admitido» ante una URI no autorizada | N15 |
| `07-n09-antes-de-finalizar.png` | Formulario con el borrador «Bobi», tarea creada desde el ícono | N09 |
| `08-n09-tras-recuperar.png` | El mismo formulario con «Bobi» tras finalizar el proceso y pulsar el ícono | N09, N13, N19 |
| `09-n10-antes-de-finalizar.png` | Detalle de PED-001, tarea creada desde el ícono | N10 |
| `10-n10-tras-recuperar.png` | Detalle de PED-001 tras la recuperación | N10, N13 |
| `11-n11-antes-de-finalizar.png` | Formulario con «Bobi», tarea creada por la URI | N11 |
| `12-n11-tras-recuperar.png` | Formulario con «Bobi» tras la recuperación, sin `MainActivity` encima | N11, N13, N18, N19 |
| `13-n12-antes-de-finalizar.png` | Detalle de PED-001, tarea creada por la URI | N12 |
| `14-n12-tras-recuperar.png` | Detalle de PED-001 tras la recuperación, sin `MainActivity` encima | N12, N13, N18 |

Con el APK de partida (`navegacion-antes/`), las capturas 01 a 11 y 13 muestran los mismos estados. En cambio, las capturas 12 y 14 muestran la sección Clientes de la `MainActivity` duplicada en lugar del formulario o del detalle, lo que acredita L8.

Observaciones:

- **Captura 01 de `navegacion/medium-phone-api-37/`:** muestra `MainActivity` con la pestaña Clientes seleccionada antes de que el contenido de la sección terminara de dibujarse. La jerarquía `01-n01-inicio-desde-icono.xml` contiene el contenido completo.
- **Captura 05 de `navegacion-antes/medium-phone-api-37/`:** muestra el detalle sin el selector, que aún se estaba abriendo. La jerarquía correspondiente contiene el selector («Sharing text»), y `resultado.json` registra `ChooserActivityLauncher` en primer plano.

En ambos casos la comprobación se basa en `dumpsys` y en la jerarquía, no en la captura. Las capturas equivalentes de los otros directorios muestran el estado esperado.

Las capturas de `procedimiento-fase-4/` corresponden a los mismos estados descritos en las [evidencias de Fase 4](../../fase-4/evidencias/README.md#capturas-del-procedimiento-externo). Se verificaron visualmente las 21 de cada dispositivo. Los horarios de las citas dependen de la hora de ejecución.

## Verificación del manifiesto

Desde este directorio:

```powershell
Get-Content manifiesto-sha256.txt | ForEach-Object { $h, $r = $_ -split ' \*', 2; if ((Get-FileHash -Algorithm SHA256 -LiteralPath $r).Hash.ToLower() -ne $h) { "DIFERENTE $r" } }
```

```bash
sha256sum -c manifiesto-sha256.txt
```

# Evidencias de Fase 3

Artefactos de las ejecuciones formales del 10/12/2026 sobre el commit `417324bd7102f195d18dca1bf1fcc7ecc51a893c`, rama `semana-8`. Durante las ejecuciones, el código productivo, las pruebas, el procedimiento externo y la configuración Gradle correspondían a ese commit; los únicos archivos no confirmados eran las evidencias generadas por la propia secuencia. Los informes XML de Gradle no contienen un campo de commit; la asociación se establece por el HEAD registrado al iniciar la secuencia. Las horas corresponden a Chile continental (UTC−03:00); las marcas de los XML están en UTC.

Los resultados y su interpretación se encuentran en [Validación de Fase 3](../validacion-fase-3.md). Las evidencias de Fase 1 y Fase 2 no se modificaron.

## Estructura

| Directorio | Contenido | Comprobación |
|---|---|---|
| [`unitarias/app/`](unitarias/app/) | XML de las seis suites de `:app` | V2 |
| [`unitarias/datos/`](unitarias/datos/) | XML de las nueve suites de `:datos` | V2 |
| [`unitarias/utilidades/`](unitarias/utilidades/) | XML de las dos suites de `:utilidades` | V2 |
| [`lint/`](lint/) | XML de Android Lint, variante debug | V3 |
| [`instrumentadas/pixel-6-api-35/`](instrumentadas/pixel-6-api-35/) | XML, código de salida, `device-info.pb` y 56 registros de Logcat en `logcat/` | V4 |
| [`instrumentadas/medium-phone-api-37/`](instrumentadas/medium-phone-api-37/) | XML, código de salida, `device-info.pb` y 56 registros de Logcat en `logcat/` | V6 |
| [`procedimiento-externo/pixel-6-api-35/`](procedimiento-externo/pixel-6-api-35/) | `resultado.json`, `comandos.txt` (comandos ADB con códigos de retorno y salidas), 13 capturas y sus jerarquías de interfaz | V5 |
| [`procedimiento-externo/medium-phone-api-37/`](procedimiento-externo/medium-phone-api-37/) | Igual que el anterior | V7 |
| [`manifiestos/`](manifiestos/) | Manifiestos combinados de debug y release | V8 |
| [`registros/gradle/`](registros/gradle/) | Salida de cada invocación y resumen de comandos con códigos de retorno | V0 a V7 |
| [`registros/emulador/`](registros/emulador/) | Salida del proceso de cada emulador | V4 a V7 |
| [`manifiesto-sha256.txt`](manifiesto-sha256.txt) | SHA-256 de todos los artefactos de este directorio, salvo este índice y el propio manifiesto | Integridad |

## Procedencia

| Artefacto | Tarea o comando de origen | Ubicación de origen |
|---|---|---|
| XML unitarios | `:datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue` | `*/build/test-results/` |
| XML de Lint | `:app:lintDebug --rerun` | `app/build/reports/lint-results-debug.xml` |
| XML instrumentados, `test-result-exit-code.txt`, `device-info.pb`, Logcat | `:app:connectedDebugAndroidTest -PdemostrarProgreso=false`, una corrida por AVD | `app/build/outputs/androidTest-results/connected/debug/`, copiado al terminar cada corrida. Se excluyó `test-result.pb`, que duplica en binario el contenido del XML. |
| Procedimiento externo | [`validacion_fase3.py`](../../herramientas/validacion_fase3.py) | Directorio indicado con `--salida` |
| Manifiestos combinados | `:app:processDebugMainManifest` (dentro de `assembleDebug`) y `:app:processReleaseMainManifest` | `app/build/intermediates/merged_manifest/<variante>/` |
| Registros de Gradle y del procedimiento | Redirección de la salida estándar y de error de cada invocación | Directorio temporal de diagnóstico |
| Registros del emulador | Salida del proceso `emulator` | Directorio temporal de diagnóstico |

Los registros de Logcat y `device-info.pb` se reubicaron sin modificar su contenido desde el subdirectorio con el nombre del dispositivo a `logcat/` y a la raíz del directorio de cada dispositivo, como en las fases anteriores, para que las rutas no superen el límite de 260 caracteres de Windows. El registro del emulador API 35 abarca toda la sesión de ese emulador, incluidas las ejecuciones exploratorias previas a la secuencia formal. La copia de la base de datos consultada por el procedimiento externo se eliminó al terminar y no forma parte de las evidencias. No se incorporaron APK, bases de datos ni credenciales; los datos de cliente son ficticios (`Cliente Ficticio Fase3`, `cliente.fase3@example.cl`).

## Tratamiento de los artefactos

- **Original íntegro:** copia byte a byte del archivo producido por la herramienta.
- **Copia derivada:** copia en la que solo se sustituyeron datos del equipo. Los XML unitarios cambian el atributo `hostname` por `host-local`. Los registros y el XML de Lint sustituyen la ruta del repositorio por `<repositorio>`, la del directorio temporal de diagnóstico por `<temporal>`, la carpeta del usuario por `%USERPROFILE%` y el nombre del equipo por `host-local`. Los registros del emulador cambian además la extensión `.log` a `.txt`, porque `.gitignore` excluye `*.log`. Se conservan la codificación y los finales de línea.

Los originales de las copias derivadas se conservan fuera del repositorio. Sus SHA-256 permiten contrastarlos:

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AlmacenamientoViewModelTest.xml` | Host anonimizado | `5ce118ea986a87c1f9b29c888b31d693f62c73eded66d498c70102aaad90956f` | `7b21001a5443f6df4f106fa89a920df01dd03120adaf59c226159eb24b66740e` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.DetallePedidoViewModelTest.xml` | Host anonimizado | `068fad2a6272b34145aa5dce850be3c7becbdc0d20aa19d0b6f88dba9044f72d` | `f69cc8cb79ae06d1a0f93c5ed3fd1dbbd94eb6b147d0cbf375c10bcd8d31f09e` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml` | Host anonimizado | `3494aaf46d5624c69435a2a0b130e04c780b3b4aee1cfde24721bb3e0c580b0e` | `4e3470a2db9e06100c49474780cd220631e7c31d6cd0c02348a1e5260bb4451e` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.ResumenCompartidoTest.xml` | Host anonimizado | `b3d26c69bc10d789c81566e8d0574b9d3788f4f491d2d975a422828ff02a1f57` | `b8edd431ccfd4be289b96d4b43c9219ed00566c9435c3db51793d0d0f17f4350` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.SolicitudExternaTest.xml` | Host anonimizado | `308926b4ec242a6bf177b4e38392dba82440bd0d4e36a90a548d3079eb3db365` | `337c0ca7556ace8ea98bf1c3e6a2f5698a0a6457f5c0574cd7d7f546d032fd55` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.persistencia.MapeoPersistenciaTest.xml` | Host anonimizado | `ac201e0c8d1dcc83e4e6fd798fd55d9fa9e5b6d4252634344452978b603c5aab` | `202fb48598ece04eecd3187cf9e87901ed96a8902327240cff56dc602af24c32` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml` | Host anonimizado | `8aa30449076acdc3cc0902651b7432071c62592ef295f08b4b0b8068ede9a324` | `9c9a8ddb2fa932c5f9e95ac067daf0927c259d890226381cf8bf557a1b32f420` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml` | Host anonimizado | `799b972d8630840fb5c2c55e1252e45bf579c6c42fb03f1e8ccb3c4ca7788458` | `12dffaaa15930673cd20237072ce11391f8a293fa3b522bb2b4debfbf47e99b8` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ConsultaPedidoTest.xml` | Host anonimizado | `2c284ea850ff659020fb627373414c30fe2b168eb17626ef1d5b12656eab69cc` | `252f95bcf2fb7b22e09388bdcd09ec8f9d5207a2c90b810d427866cd28ba49f5` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml` | Host anonimizado | `b18471d0a8b150bcd7201c1e5785aa5a3732b39ed83584b10012034c7d65f084` | `bc8034bce839621fdd616053ae1efd5ce90cfe9c8726d6fa61356a040dacb028` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml` | Host anonimizado | `2892d05040343511e2e219ebe4cdd6e84473429ffd3aeb76a8886da7d84ef370` | `076aa5953462e71ccf892be46342798ea895976361b39cd9b548071be44cd265` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml` | Host anonimizado | `55759757ca444ab92679447d4b4849a7b1c15412554d190609da56bd4f42e825` | `046c1657a104b3de290dfe745c5f1c3d850c1efab13e4ec57bcfdea960edf75c` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ReglasCompartidasTest.xml` | Host anonimizado | `8aef6c7cd0521759a0d2b2120a252b941fd9e8fd2d8827bc896903a9e2868116` | `e7bfa8e5e529265d14232d0c9d403b9cf56d576642bfb3100189a240feacba2a` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml` | Host anonimizado | `4469d534db7f0cadf573607701150718a005e1f5496a581e2613428a4d266f4b` | `93ab9eec1fed2721fe66c86b84470f17af029d91df1dba01b00c06675888f033` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.SeleccionClienteTest.xml` | Host anonimizado | `722138f51062bfccdc78c56e77e9bef7c78e9f8414e09b40dd1ca041095fe13b` | `492178351706323c5234c57c21b0689e19ba4d416cbaa94477dc2170d50d4ee5` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml` | Host anonimizado | `7b7f692567c848ff7e2fe4e773e86df7833e136754a9c6427b21a5bd6c3b54ac` | `ca59ff6873bd2b2775bad12a57eb7400cf8879ed9e4375960d8b74b2b24b5848` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml` | Host anonimizado | `53cbdf7464633584ee09a8c1f56682ae689c69cd6b8ae6a861da49e45ddf4ed3` | `5cfe0d271ee65e20d0ab786909cfd80109da4ead081397f24639fbc4ee0eac3e` |
| `lint/lint-results-debug.xml` | Rutas sustituidas | `b0fbed2c97d561f0ff70cb679d713525e5ea90f1b5d77ccaee4efd004b0763d8` | `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c` |
| `registros/emulador/emulador-medium-phone-api-37.txt` | Rutas sustituidas | `ede35ba63d14ba3ee4c8718481be9e2cbf3e2106c29a464e6cb02ddea8a0dd46` | `f9513eafefe62ffffc917da171e6c6e4a72af584d2d94706961b113fb6bb4486` |
| `registros/emulador/emulador-pixel-6-api-35.txt` | Rutas sustituidas | `1823abf261042415cd34b4136119b814f0b40a309fecc05c00cedc955acc1952` | `e6d28ffd4ef6d4cccd8cfd4de8aac5f3fde85447b99c8ff83b0d98559dfb74d6` |
| `registros/gradle/04-apk-instrumentado.txt` | Rutas sustituidas | `75aa139b5f1c43a743bc3f8fa54d7dd923089a0dcd3aa5d1b6be98a37e87cdb1` | `54adcf88b02f462e9cd4e0e01600085ef1d5db5232c0e81fdb68ed6127644e50` |
| `registros/gradle/07-lint.txt` | Rutas sustituidas | `7a4eb7a91c89193accc8adf21190c1bb4a9e64860cdec7a69a8ba46ec37d56e8` | `c1215b1e5177dd1101faceb1b521023d0eb046af337992bbff8cd1fd601834e8` |
| `registros/gradle/08-instrumentadas-api-35.txt` | Rutas sustituidas | `78cb388925dc8a24ccd45fc8adf7e13ca97b2bae8d898cc3d613e010c9286f4d` | `45ce42fe8d872346ab037c22d545eed170f9329eddf4654dc6899b683f708e2c` |
| `registros/gradle/09-procedimiento-externo-api-35.txt` | Rutas sustituidas | `78e4411bf22ea378632e3bc0d28ea88188f96ad44378ec6082d13137599fed01` | `042388cc8ebbaaa8250b7b8403890d4cac3c1a006ea24541a3923047d4589efa` |
| `registros/gradle/10-instrumentadas-api-37.txt` | Rutas sustituidas | `90acd2b9d52c189d93fa5a927f518d835470612c4cb43b7a812928a003caa9bf` | `0f51053af4033087e7e95b33e06cef4a68e731c23c1cfc3c93e2967f26d126b4` |
| `registros/gradle/11-procedimiento-externo-api-37.txt` | Rutas sustituidas | `d70388e425058b7fb365faf199d5ff01fb7bb5706e45548c44f1035c5fdaeb7b` | `feb7142135a9c48af60a1f65ffda2559dad8786a54bec3d53e1d47b1c8317af8` |
| `registros/gradle/resumen-comandos.txt` | Rutas sustituidas | `91374c7ac037a6797f3b44ed9484352cd0ecf71c1a15c077326ef3de239f3c34` | `3e9ebf0fee89e4670172da09eb774f2a03256c1b7a02beac854eddbfe68eff4a` |

Los demás artefactos son originales íntegros. El SHA-256 original del XML de Lint (`1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c`) coincide con el del original de Fase 1 y de Fase 2: el informe es idéntico byte a byte al de la línea base. Los registros `09-procedimiento-externo-api-35.txt` y `11-procedimiento-externo-api-37.txt` están codificados en Windows-1252, la codificación de la consola utilizada; los archivos `resultado.json` y `comandos.txt` están en UTF-8.

## Capturas del procedimiento externo

Cada captura (`.png`, 1080 × 2400 en vertical y 2400 × 1080 en horizontal) se acompaña de la jerarquía de interfaz (`.xml`) obtenida en el mismo instante con `uiautomator dump`. Se verificó visualmente el contenido de cada captura y, además, que la jerarquía de cada una contiene el texto que acredita su estado.

| Archivo | Estado que acredita | Caso |
|---|---|---|
| `01-enlace-aplicacion-cerrada.png` | Historial mostrado al abrir `veterinariaapp://pedidos` con la aplicación detenida | E02 |
| `02-enlace-aplicacion-abierta.png` | Historial mostrado al recibir el enlace con la aplicación abierta en Clientes | E03 |
| `03-enlace-no-admitido.png` | Aviso «Enlace no admitido» ante `veterinariaapp://pedidos/PED-001` | E04 |
| `04-historial-accion-abrir.png` | Tarjeta de PED-001 con el botón «Abrir pedido PED-001» | E07 |
| `05-detalle-encabezado.png` | Detalle: encabezado, botón «Compartir pedido», aviso de privacidad y primera línea | E07 |
| `06-detalle-desglose.png` | Detalle desplazado: líneas e importes (subtotal $34.000, descuento $3.200, IVA 19 % $5.852, total $36.652) | E07 |
| `07-selector-compartir.png` | Selector del sistema con la vista previa del resumen, sin datos personales | E08 |
| `08-detalle-horizontal.png` | Detalle en horizontal, contenido limitado y centrado | E09 |
| `09-detalle-tema-oscuro.png` | Detalle con tema oscuro | E09 |
| `10-detalle-tema-claro.png` | Detalle de nuevo con tema claro | E09 |
| `11-detalle-fuente-ampliada.png` | Detalle con escala de fuente 1,5 | E09 |
| `12-detalle-tras-reinicio.png` | El mismo pedido abierto tras finalizar y reiniciar el proceso | E11 |
| `13-enlace-con-detalle-en-la-cima.png` | Observación de la limitación L1: el detalle sigue visible tras el enlace | E12 |

## Verificación del manifiesto

Desde este directorio:

```powershell
Get-Content manifiesto-sha256.txt | ForEach-Object { $h, $r = $_ -split ' \*', 2; if ((Get-FileHash -Algorithm SHA256 -LiteralPath $r).Hash.ToLower() -ne $h) { "DIFERENTE $r" } }
```

```bash
sha256sum -c manifiesto-sha256.txt
```

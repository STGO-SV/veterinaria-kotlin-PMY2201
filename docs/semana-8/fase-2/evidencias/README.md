# Evidencias de Fase 2

Artefactos de las ejecuciones del 10/12/2026 sobre el commit `5085fe65f65a673b360943a6fcfae345952b0f3e`, rama `semana-8`. Durante las ejecuciones formales, el código productivo, las pruebas y la configuración Gradle correspondían a ese commit; los únicos archivos no confirmados eran documentos de Fase 2 y el procedimiento de supervivencia, que no intervienen en la compilación. Los informes XML de Gradle no contienen un campo de commit; la asociación se establece por el HEAD registrado al iniciar la secuencia. Las horas corresponden a Chile continental (UTC−03:00); las marcas de los XML están en UTC.

Los resultados y su interpretación se encuentran en [Validación de Fase 2](../validacion-fase-2.md). Las evidencias de Fase 1, en [`../../evidencias/`](../../evidencias/README.md), no se modificaron.

## Estructura

| Directorio | Contenido | Comprobación |
|---|---|---|
| [`unitarias/app/`](unitarias/app/) | XML de las tres suites de `:app` | V3 |
| [`unitarias/datos/`](unitarias/datos/) | XML de las ocho suites de `:datos` | V3 |
| [`unitarias/utilidades/`](unitarias/utilidades/) | XML de las dos suites de `:utilidades` | V3 |
| [`instrumentadas/pixel-6-api-35/`](instrumentadas/pixel-6-api-35/) | XML, código de salida, `device-info.pb` y 38 registros de Logcat en `logcat/` | V5 |
| [`instrumentadas/medium-phone-api-37/`](instrumentadas/medium-phone-api-37/) | XML, código de salida, `device-info.pb` y 38 registros de Logcat en `logcat/` | V6 |
| [`supervivencia/pixel-6-api-35/`](supervivencia/pixel-6-api-35/) | Resultado, comandos ADB, capturas y jerarquías de interfaz | V7 |
| [`supervivencia/medium-phone-api-37/`](supervivencia/medium-phone-api-37/) | Resultado, comandos ADB, capturas y jerarquías de interfaz | V8 |
| [`lint/`](lint/) | XML de Android Lint, variante debug | V4 |
| [`manifiestos/`](manifiestos/) | Manifiestos combinados de debug y release | V9 |
| [`registros/gradle/`](registros/gradle/) | Salida de cada invocación y resumen de comandos con códigos de retorno | V1 a V8 |
| [`registros/gradle/incidencia-ksp/`](registros/gradle/incidencia-ksp/) | Primera secuencia formal, interrumpida por la incidencia I1 | Incidencias |
| [`registros/emulador/`](registros/emulador/) | Salida del proceso de cada emulador | V5 a V8 |
| [`manifiesto-sha256.txt`](manifiesto-sha256.txt) | SHA-256 de todos los artefactos de este directorio, salvo este índice y el propio manifiesto | Integridad |

## Procedencia

| Artefacto | Tarea o comando de origen | Ubicación de origen |
|---|---|---|
| XML unitarios | `:datos:test :utilidades:test :app:testDebugUnitTest --rerun --continue` | `*/build/test-results/` |
| XML instrumentados, `test-result-exit-code.txt`, `device-info.pb`, Logcat | `:app:connectedDebugAndroidTest -PdemostrarProgreso=false`, una corrida por AVD | `app/build/outputs/androidTest-results/connected/debug/`, copiado al terminar cada corrida. Se excluyó `test-result.pb`, que duplica en binario el contenido del XML. |
| Resultados de supervivencia | [`supervivencia_proceso.py`](../../herramientas/supervivencia_proceso.py) | Directorio indicado con `--salida` |
| XML de Lint | `:app:lintDebug --rerun` | `app/build/reports/lint-results-debug.xml` |
| Manifiestos combinados | `:app:processDebugMainManifest` (dentro de `assembleDebug`) y `:app:processReleaseMainManifest` | `app/build/intermediates/merged_manifest/<variante>/` |
| Registros de Gradle y del procedimiento | Redirección de la salida estándar y de error de cada invocación | Directorio temporal de diagnóstico |
| Registros del emulador | Salida del proceso `emulator` | Directorio temporal de diagnóstico |

Los registros de Logcat conservan sus nombres originales, con el prefijo `logcat-` seguido de la suite y el caso. Gradle los genera, junto con `device-info.pb`, en un subdirectorio con el nombre del dispositivo; se reubicaron sin modificar su contenido en `logcat/` y en la raíz del directorio de cada dispositivo, como en Fase 1, para que las rutas no superen el límite de 260 caracteres de Windows. Los archivos `resultado.json` contienen el detalle de cada comprobación, los PID y el contenido de las tablas consultado antes y después del reinicio. La copia de la base de datos usada para esas consultas se eliminó al terminar y no forma parte de las evidencias.

## Tratamiento de los artefactos

- **Original íntegro:** copia byte a byte del archivo producido por la herramienta.
- **Copia derivada:** copia en la que solo se sustituyeron datos del equipo. Los XML unitarios cambian el atributo `hostname` por `host-local`. Los registros y el XML de Lint sustituyen la ruta del repositorio por `<repositorio>`, la del directorio temporal de diagnóstico por `<temporal>` y la carpeta del usuario por `%USERPROFILE%`. Los registros cambian además la extensión `.log` a `.txt`, porque `.gitignore` excluye `*.log`. Se conservan los finales de línea.

Los originales de las copias derivadas se conservan fuera del repositorio. Sus SHA-256 permiten contrastarlos:

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AlmacenamientoViewModelTest.xml` | Host anonimizado | `f627a669453495a32f316b769a3fb1c2bf8e0e8a87af83f939a7689547b4c51b` | `3438e8b3b99c6cfb1360f873d550db3cc753b9aeb7e55cfe57f7b0f35c0724a6` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml` | Host anonimizado | `0279c4cd25295265ef02e8615c473f7f8213d590794850a0ed0a957c12cff885` | `f1de545bb20884a87421870a725c42683ce9b1f3e72680589d39b8b8bcd6cbfb` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.persistencia.MapeoPersistenciaTest.xml` | Host anonimizado | `85554895625b07de956353aa01cad36b17cdc0c2dac978d6afa6f8fbb2a2758d` | `c9ef068a2bec6bfe6262fc0d2caaca34f55be42655d24aa78b2652b52c6091c8` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml` | Host anonimizado | `4ad06e04d3e221e062815f6f78b97cc356af14606d051d3230b0c8e3370f2a10` | `7269d8b84fb973d5ed898255a34f5df34b2488c7cb4a86ec7a5f7c822263061d` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml` | Host anonimizado | `a3dd78cfba303b22638efaced9e3d130495dfcdba174569dc70267d86089f281` | `6b6ae39ea2f85c7b711b2aabd5481f6af2c93bdee43e3df78e7f9927710bc83c` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml` | Host anonimizado | `58e4fb81d085cc9ad17f0e4f3f1dc0f5e4b20de0afaa0e20f5cbb296c0463b84` | `b104df21dc8b4ada9e1b92da7bcd23be58f6cd26ebea737accad6a46af1539d7` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml` | Host anonimizado | `c45da0445ca6bdb95221bee4aa8425f9c49542a56ef14702e0834872c38eb92f` | `a1d325a9d5d320ab3d36845d8a5cc5a09f3ccdb9a47aa919f8ab4a892ef6e6ef` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml` | Host anonimizado | `ef26597becbf44c05ef1822aac2a1b80c34db6353d3e980cd282029e21adc2df` | `a3c257c8c2949150d58e7d7c990ac6cbba6e60a170b5ac5db20a363158dcacb2` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ReglasCompartidasTest.xml` | Host anonimizado | `3177051fbc2f9bc2e5ae85014c34f8f63ff928fe2e3d9969303de8b25e278c30` | `aab69b7fbc1a94ccbed8ff0f60de2a6a89a5d6012d068330f9616ff0326d8a5a` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml` | Host anonimizado | `03546351dc44505b317194a22fd98ed15c1b4efc2b1ce2ba56fd097fd0dde5f2` | `4065933327c7b7d435de4d5cfa30f5a14948fa57b428860a75690f7e149c28ef` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.SeleccionClienteTest.xml` | Host anonimizado | `ac2c662a09428581b232d8ce6154689fd127e230553f1b5756d04ea01714e526` | `fa70b0ab076da2907ed78314ac5b916ee609f0015f63da55aac56f3d79e05d5e` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml` | Host anonimizado | `b1076f146488e97a6b0f9c43047e2c8731e11e64dcb258d3cce7e762b5057953` | `91d5b47a4f58ceb8fb303634f9a2fe4d70200f845e184f8699d7278588bc0976` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml` | Host anonimizado | `7e0ef925efa485e10c9678412324373ed70f6ab5dc9bd81e90dfdbca0ea169ed` | `8cfc41c65ceeb3be6bc03d835544c8b640c5b8128f2c5c80a83dedd7b1833fc0` |
| `lint/lint-results-debug.xml` | Rutas sustituidas | `b0fbed2c97d561f0ff70cb679d713525e5ea90f1b5d77ccaee4efd004b0763d8` | `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c` |
| `registros/gradle/04-apk-instrumentado.txt` | Rutas sustituidas | `2dd42fe04816b52455337117d2c4e7889ac7cf860a89eeb94b6d67b23d0008a9` | `452142a4e7767c9e60d1e7a514f1fe2c070df52523bf3afe268d7ea77be34c6c` |
| `registros/gradle/07-lint.txt` | Rutas sustituidas | `2c197713fda64470b6bf9fd13190de0c855d247c1928f5ceaa0cecedbbbd07f8` | `057b0212a4e5c923ee2802d323fe7b99b5356aa7267336778e1787b1bcc7e3fa` |
| `registros/gradle/08-instrumentadas-api-35.txt` | Rutas sustituidas | `ec50d42aec3661555cc04776e57a07bc3b2b305ff92a73089af3462b8f77c30d` | `c81d19871a9e18dcec123f11cb08b4f69a54961453e29832045e3ba323fe8a9d` |
| `registros/gradle/09-supervivencia-api-35.txt` | Rutas sustituidas | `3be69bef097846bac074c2ba46b33b4decbb38ac51364f1cb042ee228875bdff` | `08515bee552140f7e9503b85353f9043bc1c5091c6bce2343e9ca3ec5152008a` |
| `registros/gradle/10-instrumentadas-api-37.txt` | Rutas sustituidas | `664795e47a165740899418b9162e6930392ea2065cc7af7f5729d250293fbffc` | `17609ee1cdb800fdf3114c69292e2b23656772b93deeaf1c2b5d11979f38b608` |
| `registros/gradle/11-supervivencia-api-37.txt` | Rutas sustituidas | `a919c89e0d57d0ebe3ed12211d0d12871ac69346b1df994bad26260460343a34` | `33d574491f9b9560c2ec9dc9b716c28097658cdd6070f98f4c0f99fb1b3b93af` |
| `registros/gradle/resumen-comandos.txt` | Rutas sustituidas | `48e86ceeaa055625109d11c89ee15c430772726a11d3cc9dfc5a14a7e17c36c3` | `36e36ae6777a67ce18089863627102ca7cc19d07d3adfd39bd70a5381683f539` |
| `registros/gradle/incidencia-ksp/01-compilacion.txt` | Rutas sustituidas | `5df5793d8c73cab761347e4bf33b6dae5f55d31b6fb1c1799c9f39395863e24a` | `84302a0154850648e5503ff79601d777015098702400ce9a1abf9f6c7785d779` |
| `registros/gradle/incidencia-ksp/02-compilacion-pruebas-unitarias.txt` | Rutas sustituidas | `1c6cf6273ea9dc31d9a15eb5db3c9ff23fff0b58f6a31cb32d99d15bf02d4a93` | `610ab1e3dd74f027e880d57db2432f60138e3e852cb47bb81d90621039aa1c79` |
| `registros/gradle/incidencia-ksp/03-apk-instrumentado.txt` | Rutas sustituidas | `e2027b86f661494182e55f476460f8074353cf847333660141c66c467561db17` | `8950b5a8d9518a4704cef485d998eb35c429ecf5be355e24527df569aef289ed` |
| `registros/gradle/incidencia-ksp/05-pruebas-unitarias.txt` | Rutas sustituidas | `57c3ac387300f15932c9099726429635058e94092786cb43acdf7fc333955ea8` | `ed77dfe29a7e6eda5c5540345f975fe464709fda974a94e4dcc13ac89a9d877f` |
| `registros/gradle/incidencia-ksp/06-lint.txt` | Rutas sustituidas | `16c6aaf49f116cbb9a8cdead2d0184addddbe4cbca0cec7cafe846a9f272a2d6` | `a66c3fb0d9c8e430619e5bfa79e74f769e1fee3b5d15e52316b82d720af755bb` |
| `registros/emulador/emulador-medium-phone-api-37.txt` | Rutas sustituidas | `2f98635d7b7b7431f01e890d30aa64112263171be36c9d4bef3578d1c1335e72` | `e1fa44d01da6c951268563997d79afb841526721e260e87c8d4cc90a650b9170` |
| `registros/emulador/emulador-pixel-6-api-35.txt` | Rutas sustituidas | `f6d7636c072667c8a30d3dea00cda2d6f7a83657f8bf5ebdb82d33cb81403819` | `465798c6ab3f318a29587c1fa6ad67b308706091c29ee39246252020ac384077` |

Los demás artefactos son originales íntegros. El SHA-256 original del XML de Lint coincide con el del XML original de Fase 1, lo que indica que el informe es idéntico byte a byte al de la línea base. Los registros de `09-supervivencia-api-35.txt` y `11-supervivencia-api-37.txt` están codificados en Windows-1252, la codificación de la consola utilizada, por lo que los caracteres acentuados no se muestran correctamente si se abren como UTF-8; los archivos `resultado.json` están en UTF-8.

## Supervivencia a la finalización del proceso

Se verificó visualmente el contenido de cada captura.

| Archivo | Estado que acredita |
|---|---|
| `01-pedido-antes-del-reinicio.png` | Pedido PED-001 confirmado con total de $7.021 CLP, resumen con un cliente y un pedido |
| `02-carrito-antes-del-reinicio.png` | Carrito pendiente con una unidad de «Pelota con cascabel para perros» y cliente seleccionado |
| `03-clientes-tras-el-reinicio.png` | Tras el nuevo proceso: un cliente registrado, un pedido y el cliente ficticio seleccionado |
| `04-pedido-tras-el-reinicio.png` | Tras el nuevo proceso: PED-001 con el mismo total |
| `05-carrito-tras-el-reinicio.png` | Tras el nuevo proceso: el mismo carrito pendiente y existencias de 15 unidades |

Cada captura se acompaña de la jerarquía de interfaz (`.xml`) obtenida en el mismo instante con `uiautomator dump`. Los datos de cliente son ficticios (`Cliente Ficticio Fase2`, `cliente.ficticio@example.cl`).

## Verificación del manifiesto

Desde este directorio:

```powershell
Get-Content manifiesto-sha256.txt | ForEach-Object { $h, $r = $_ -split ' \*', 2; if ((Get-FileHash -Algorithm SHA256 -LiteralPath $r).Hash.ToLower() -ne $h) { "DIFERENTE $r" } }
```

```bash
sha256sum -c manifiesto-sha256.txt
```

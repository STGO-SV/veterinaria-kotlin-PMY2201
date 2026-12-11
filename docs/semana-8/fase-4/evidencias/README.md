# Evidencias de Fase 4

Artefactos de la secuencia formal del 10 y el 11/12/2026, rama `semana-8`. El código productivo, las pruebas y la configuración Gradle corresponden al commit `e0f795e262c6bd7e0f72bb0a91d42dab5dc3515f`; los procedimientos ADB, al commit indicado para cada paso en [Validación de Fase 4](../validacion-fase-4.md#commits-validados) (`38ef0e6` para los pasos 08 a 10 y 12; `585f29d` para los pasos 11 y 13). Los pasos con dispositivo usan el APK debug compilado en el paso 01. Los informes XML de Gradle no contienen un campo de commit; la asociación se establece por el HEAD registrado al iniciar cada paso. Las horas corresponden a Chile continental (UTC−03:00); las marcas de los XML están en UTC.

Los resultados y su interpretación se encuentran en [Validación de Fase 4](../validacion-fase-4.md). Las evidencias de Fase 1, Fase 2 y Fase 3 no se modificaron.

## Estructura

| Directorio | Contenido | Comprobación |
|---|---|---|
| [`unitarias/app/`](unitarias/app/) | XML de las siete suites de `:app` | V2 |
| [`unitarias/datos/`](unitarias/datos/) | XML de las diez suites de `:datos` | V2 |
| [`unitarias/utilidades/`](unitarias/utilidades/) | XML de las dos suites de `:utilidades` | V2 |
| [`lint/`](lint/) | XML de Android Lint, variante debug | V3 |
| [`instrumentadas/pixel-6-api-35/`](instrumentadas/pixel-6-api-35/) | XML, código de salida, `device-info.pb` y 79 registros de Logcat en `logcat/` | V4, V7 |
| [`instrumentadas/medium-phone-api-37/`](instrumentadas/medium-phone-api-37/) | Igual que el anterior | V4, V7 |
| [`procedimiento-externo/pixel-6-api-35/`](procedimiento-externo/pixel-6-api-35/) | Paso 13: `resultado.json`, `comandos.txt` (órdenes ADB con códigos de retorno y salidas), `logcat-aplicacion.txt` (líneas del UID de la aplicación), `logcat-apariciones-externas.txt` (líneas de otros orígenes con datos ficticios), 21 capturas y sus jerarquías de interfaz | V5, V8 |
| [`procedimiento-externo/medium-phone-api-37/`](procedimiento-externo/medium-phone-api-37/) | Paso 11 repetido; mismo contenido | V5, V8 |
| [`procedimiento-externo/ejecuciones-anteriores/`](procedimiento-externo/ejecuciones-anteriores/) | `resultado.json` de los intentos 1 a 4 del paso 08 y del primer intento del paso 11, y la captura 17 de este último | Incidencias I6 a I9 |
| [`actualizacion/pixel-6-api-35/`](actualizacion/pixel-6-api-35/) | Paso 09: `resultado.json`, `comandos.txt`, 3 capturas y sus jerarquías | V6 |
| [`actualizacion/medium-phone-api-37/`](actualizacion/medium-phone-api-37/) | Paso 12; mismo contenido | V6 |
| [`manifiestos/`](manifiestos/) | Manifiestos combinados de debug y release | V9 |
| [`registros/gradle/`](registros/gradle/) | Salida de cada paso, incluidos los intentos descartados, y resumen de comandos con códigos de retorno | V0 a V6 |
| [`registros/emulador/`](registros/emulador/) | Salida del proceso de cada sesión de emulador | V4 a V6 |
| [`manifiesto-sha256.txt`](manifiesto-sha256.txt) | SHA-256 de todos los artefactos de este directorio, salvo este índice y el propio manifiesto | Integridad |

## Procedencia

| Artefacto | Tarea o comando de origen | Ubicación de origen |
|---|---|---|
| XML unitarios | `:datos:test --rerun :utilidades:test --rerun :app:testDebugUnitTest --rerun --continue` | `*/build/test-results/` |
| XML de Lint | `:app:lintDebug --rerun-tasks` | `app/build/reports/lint-results-debug.xml` |
| XML instrumentados, `test-result-exit-code.txt`, `device-info.pb`, Logcat | `:app:connectedDebugAndroidTest -PdemostrarProgreso=false`, una corrida por AVD | `app/build/outputs/androidTest-results/connected/debug/`, copiado al terminar cada corrida. Se excluyeron los dos `test-result.pb`, que duplican en binario el contenido del XML. |
| Procedimiento externo | [`validacion_fase4.py`](../../herramientas/validacion_fase4.py) | Directorio indicado con `--salida` |
| Actualización | [`actualizacion_fase4.py`](../../herramientas/actualizacion_fase4.py) | Directorio indicado con `--salida` |
| Manifiestos combinados | `:app:processDebugMainManifest` (dentro de `assembleDebug`) y `:app:processReleaseMainManifest` | `app/build/intermediates/merged_manifest/<variante>/` |
| Registros de Gradle y de los procedimientos | Redirección de la salida estándar y de error de cada paso | Directorio temporal de diagnóstico |
| Registros del emulador | Salida del proceso `emulator` | Directorio temporal de diagnóstico |

Los registros de Logcat y `device-info.pb` se reubicaron sin modificar su contenido desde el subdirectorio con el nombre del dispositivo a `logcat/` y a la raíz del directorio de cada dispositivo, como en las fases anteriores, para que las rutas no superen el límite de 260 caracteres de Windows. Los `resultado.json` y la captura de `ejecuciones-anteriores/` se renombraron con el paso y el intento al que corresponden, sin modificar su contenido.

Cada emulador se usó en dos sesiones. La sesión 1 de API 35 abarca los pasos 07 a 09 y las reproducciones de la incidencia I7; la sesión 2, el paso 13. La sesión 1 de API 37 abarca los pasos 10, 12 y el primer intento del paso 11, además de las reproducciones de la incidencia I8; la sesión 2, el paso 11 repetido. En el resumen de comandos el paso 12 aparece antes que el paso 11 repetido, porque este se ejecutó después; el resumen conserva también las líneas de los intentos con código de retorno 1.

Las copias de la base de datos consultadas por los procedimientos se eliminaron al terminar y no forman parte de las evidencias. No se incorporaron APK, bases de datos ni credenciales; los datos son ficticios (`Cliente Ficticio Fase3`, `cliente.fase3@example.cl` y las mascotas Toby, Luna, Kira, Milo y Nala).

## Tratamiento de los artefactos

- **Original íntegro:** copia byte a byte del archivo producido por la herramienta.
- **Copia derivada:** copia en la que solo se sustituyeron datos del equipo. Los XML unitarios cambian el atributo `hostname` por `host-local`. Los registros, los `comandos.txt` y el XML de Lint sustituyen la ruta del repositorio por `<repositorio>`, la del directorio temporal de diagnóstico por `<temporal>`, la carpeta del usuario por `%USERPROFILE%` y el nombre del equipo por `host-local`. Los registros del emulador cambian además la extensión `.log` a `.txt`, porque `.gitignore` excluye `*.log`. Se conservan la codificación y los finales de línea.

Los originales de las copias derivadas se conservan fuera del repositorio. Sus SHA-256 permiten contrastarlos:

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AgendaViewModelTest.xml` | Host anonimizado | `780bf44ff297665d32c04d57f5655e73ff8b435400cd0fe398579b3da78ad6df` | `41e03eddc8bcb5a601f7ca3c553f1e9357609823a4b6f3e45b5894712f451ae6` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.AlmacenamientoViewModelTest.xml` | Host anonimizado | `aa6411a638fdbd04ce88abfa7ad1cebd41e38a99b5cbbd20745a7baf166eb6af` | `6f97a38893710ddec677bc8f559dcbbc9ab09d3bc11f4d00d0053680b0aa156c` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.DetallePedidoViewModelTest.xml` | Host anonimizado | `6893230c157eda8ff25e2062e6a00de1e0bbea0a615b71eb8c7791c36a52b350` | `2e39d44112476e90e914a52f40186c42d95c23ba3f165c75177ed41d36766f08` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml` | Host anonimizado | `fb172389ce41c34ae7aeef46125b4c89f02b3e5cdb090b551a3b51cc86205ccb` | `4b35796e1652ba2cd718b0926654bb496f384b54214b94bffe18f92a053ebedd` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.ResumenCompartidoTest.xml` | Host anonimizado | `2bf4d5d56036c7ecb9346afa3e650b51eefa826e4be4bbec0e119dc16840a07c` | `1963ca839563e1df813539f3db6bce32da424ce64ac512ad137fdb4fbd63348b` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.SolicitudExternaTest.xml` | Host anonimizado | `32c7b2ac774889d0e21d763a983d713afad01e7dde42d7e56b023e49bd3bcde8` | `525d10b9c078745930af12655393b2d6ad3149a499b1bc19588beed1068d1767` |
| `unitarias/app/TEST-cl.duoc.veterinariaapp.persistencia.MapeoPersistenciaTest.xml` | Host anonimizado | `37a61cc531c6a8c37b6e7d7db9be75539997ac0b5cb79367e00ae7e6a68af491` | `c24a98a9ea447cf66c05b084afb09f07f8f03a23d484416ac803ba4031cb7120` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.AgendaVeterinariaTest.xml` | Host anonimizado | `7283f385ee98fb40690d2e65a52205104c042cfbd9ad35bb03779e92a76fc559` | `77c9672ce0163b5ce3baf9425e7069309734c88fce08d20eafe987fa36c95fa9` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml` | Host anonimizado | `49930e4cc615d796f8ec735458087aacac201e569f6cbbccc1952ae255a71209` | `60376b6afc27c1ceb0e3d4a6a8080b74385e94c39d3ba6bca4dba8486ab42b23` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml` | Host anonimizado | `5a2385a2993d087dee9323921ec91d177dc4bf3a78deaa27fd0d30b8c43e83a7` | `aea5c07576aeb4a8984ffeb9dedf0b055e42205cf1db56c26f288d47deed6158` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ConsultaPedidoTest.xml` | Host anonimizado | `d603abc4f8be764ea6e441b6f110aa7cd64ca4efe0cf907ccae80466b732769f` | `6b6d778d93f8cb4f967d8b543dae14dcd3e6173728528a2e868af5b163502978` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml` | Host anonimizado | `207eba6e8e5197ccaade7cc491e51dc826271232f3a9a1cb4b91b2bd84568b1d` | `3d5c815692a50541277c59896cdf1bd47dbb319c97421c887b6d79d5a347d2ca` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml` | Host anonimizado | `5cd2b833461fe4ec0aa9d672bd84fd23d6123c7422476b4899a62bf0e090e43e` | `a629490dea79f5878d7c25d735e850d1b20ebc65c16b98be680be00409f1b5df` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml` | Host anonimizado | `a100334ebd403e7e3839a4932ba9c6a3352b5b31e37f7b84f82b82547a5643e9` | `4557d21c436e4ac348ec3e9e7536dcdfe6f81ad129b9e1a06d6212c2a78a7912` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.ReglasCompartidasTest.xml` | Host anonimizado | `1941bc93d75bc52b2ee24a14ea5ebaf8e0de56029a50959eb9d78b524136a4d5` | `9866dcfcfcbf94bca3872e59b7e31319023d5e690ea5335e4946f1776d9b7ab3` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml` | Host anonimizado | `9bf859cf9668b06ce91cf7b8a3f43b8172276bef200d51f241f46c3683eaafbb` | `57800b9924cf25757b805f1efabe7b48fd7dce574184419007765e9617528ef1` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.SeleccionClienteTest.xml` | Host anonimizado | `bee96eb775c5b5fc8ef7e151492b90ee3d36ec172568b47a042a4ca62b7bc7b5` | `5706e257ae0222844ac6cbd6be06ffe8c93a92e0a9d027bd33cecf50287a0b2d` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml` | Host anonimizado | `122fa83f6499ba063c694a6cfe22635ed2b5586b1dbfc0076a87be25b06a91c6` | `8cb734489c6d7e109515e4596a26415ab018cd46239da4f8a2199b1fa62d95a3` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml` | Host anonimizado | `359a55754c036ec86eec7c6aa3b6aa90f4ac1157a7bd46492af3004f7378d92a` | `f25a7d8120bd86e0823df605126598072e0aadbc5cd1ac8274cc89a795e0b146` |
| `lint/lint-results-debug.xml` | Rutas sustituidas | `b0fbed2c97d561f0ff70cb679d713525e5ea90f1b5d77ccaee4efd004b0763d8` | `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c` |
| `actualizacion/pixel-6-api-35/comandos.txt` | Rutas sustituidas | `f26cce064af9c48d95b229677832000d251c1afd0a01c8e5074701176e249c91` | `8700104724334b64b2c73afe2437ef390c9a0a17b337103e31b81c5722a9b468` |
| `actualizacion/medium-phone-api-37/comandos.txt` | Rutas sustituidas | `934ae644bfe9a450b7ece63584708d80132f1fdcc87f2ff629a6bb4535bb624f` | `ee919a0daf73675cc9dab7b40f5c0ecc07141664f1860964279e54e6ac262df0` |
| `procedimiento-externo/pixel-6-api-35/comandos.txt` | Rutas sustituidas | `5e43f0368175dd72055e70449444633f4b9a47cdc9a29474adcba4ff4b2ffd0e` | `5aa4c8658ebb07f313c0fccf0aa2e125784343be761524d24ae219f3b2e3c6be` |
| `procedimiento-externo/medium-phone-api-37/comandos.txt` | Rutas sustituidas | `361ed98f0bdd61243f400a6d939936011c6f5e84976fa43f57dca27f4668d5bf` | `0603a2e201f5770fb1be60d3545e2be69376b3848d990cfcd1cb349940a4382f` |
| `registros/gradle/06-lint.txt` | Rutas sustituidas | `93c48fa3e3d13bb9517d0a880082235b0d7673cb5c9b09c41f8a5974ed80d499` | `ce550c4dd6f8d706eaa8092947e97d17222969bf0f38ee449aee4031683e7ce7` |
| `registros/gradle/07-instrumentadas-api-35.txt` | Rutas sustituidas | `05da829dd5fe47c003d6e179eeb0f569a14177e9ab381eacf207f9b102f037e0` | `f0857ae8d60c2040bdda458bb66bbdc3a48207c8efee340adc9bae20ecded44f` |
| `registros/gradle/10-instrumentadas-api-37.txt` | Rutas sustituidas | `f3aa82ee4cfaf61d2fea96d9db2f9ff81a940b4d31735e3c7e275600025ffd66` | `2dfa75613a6388466e1b2d6c78fb1177d4152f538f8d1e34fe3fa9376672a975` |
| `registros/gradle/resumen-comandos.txt` | Rutas sustituidas | `82ed8aef0bf7675edbdbdadf28a872fe1cdaed18bf3689ba5ee3a2e3bc2fe47b` | `7161b62c5ecb26634626c778fa2992388684f02b474704c8181c65017b3591df` |
| `registros/emulador/emulador-medium-phone-api-37-sesion-1.txt` | Rutas sustituidas; extensión `.txt` | `4fe201ca276ef59eedfbe534e1510a202a5a870ce7d13d6db8775138cd782eb4` | `deed363aa68030dade15be96032dfb4609186db73a306e7603624dc529493a94` |
| `registros/emulador/emulador-medium-phone-api-37-sesion-2.txt` | Rutas sustituidas; extensión `.txt` | `2ac3b00dc9ba6ce35ca332d5a52678e33c634a6a750352b1d479cb5f369d372a` | `f541b6d7787222353abeb0e8b61b6321ce18c0e384d554ed635fa45ae15f9271` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-1.txt` | Rutas sustituidas; extensión `.txt` | `1aabb7608b9a0e3f15cb60d32211f741ffaf8bf0e551da55f78906aec6f4402b` | `25b4547231047b66ae5ca95564aa911fa1256e6aeed2b86876703df667a7b038` |
| `registros/emulador/emulador-pixel-6-api-35-sesion-2.txt` | Rutas sustituidas; extensión `.txt` | `d037c2cb8355a053050060a9bdb9e3e324e83d15bb04716bec94246e60030d80` | `2086d2986b2cca477b7aa88dfa5ccdab2259730496f108e56acb0d52562af0ab` |

Los demás artefactos son originales íntegros. El SHA-256 original del XML de Lint (`1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c`) coincide con el de Fase 1, Fase 2 y Fase 3: el informe es idéntico byte a byte al de la línea base. Los registros de los pasos 08, 09, 11, 12 y 13 están codificados en Windows-1252, la codificación de la consola utilizada; los registros de Gradle, los `resultado.json`, los `comandos.txt` y los extractos de Logcat están en UTF-8.

## Capturas del procedimiento externo

Cada captura (`.png`, 1080 × 2400 en vertical y 2400 × 1080 en horizontal) se acompaña de la jerarquía de interfaz (`.xml`) obtenida en el mismo instante con `uiautomator dump`. Se verificó visualmente el contenido de cada captura de ambos dispositivos y, además, que la jerarquía de cada una contiene el texto que acredita su estado. Los horarios de las citas dependen de la hora de ejecución y difieren entre dispositivos.

| Archivo | Estado que acredita | Caso |
|---|---|---|
| `01-seccion-agenda.png` | Sección Agenda de `MainActivity` con «Abrir agenda» | F01 |
| `02-agenda-vacia.png` | `AgendaActivity` sin citas: «Todavía no hay citas registradas.» | F01, F12 |
| `03-formulario-nueva-cita.png` | Formulario con el cliente seleccionado como valor inicial | F03 |
| `04-formulario-validaciones.png` | Errores de mascota, motivo y hora al intentar registrar sin datos | F03 |
| `05-listado-citas.png` | Tres citas registradas (Toby, Luna, Kira) y aviso «Cita de Kira registrada.» | F03 |
| `06-cita-incompatible-rechazada.png` | Formulario de Milo con «horario ocupado» y aviso de superposición con Luna junto a los botones; datos conservados | F04 |
| `07-reprogramacion.png` | Reprogramación de Luna a 45 minutos con «Horario disponible.» | F05 |
| `08-cancelacion-confirmacion.png` | Diálogo «¿Cancelar la cita?» de Kira | F06 |
| `09-cancelacion-confirmada.png` | Kira cancelada en el historial; Toby pendiente de registrar | F06 |
| `10-atencion-confirmacion.png` | Diálogo «¿Marcar la cita como atendida?» de Toby | F07 |
| `11-historial-atendidas.png` | Filtro Atendidas: Toby | F07 |
| `12-historial-canceladas.png` | Filtro Canceladas: Kira | F06 |
| `13-listado-todas-tema-claro.png` | Filtro Todas: Luna programada con observaciones e historial con dos citas | F08 |
| `14-formulario-horizontal.png` | Borrador «Borrador» conservado tras rotar a horizontal | F08 |
| `15-listado-tema-oscuro.png` | Listado con tema oscuro | F08 |
| `16-listado-fuente-ampliada.png` | Listado con escala de fuente 1,5 | F08 |
| `17-enlace-con-agenda-visible.png` | Historial de pedidos tras `veterinariaapp://pedidos` con la agenda visible | F13 |
| `18-enlace-con-detalle-visible.png` | Historial de pedidos tras el enlace con el detalle de PED-001 visible | F14 |
| `19-enlace-invalido-con-agenda.png` | Aviso «Enlace no admitido» ante una URI no admitida emitida con la agenda visible | F15 |
| `20-agenda-tras-reinicio.png` | Agenda restaurada con sus citas tras finalizar el proceso y reiniciar desde el ícono | F09, F10 |
| `21-enlace-tras-finalizar-proceso.png` | Historial tras el enlace con el proceso finalizado y la agenda abierta | F13 |

Capturas de la actualización:

| Archivo | Estado que acredita | Caso |
|---|---|---|
| `01-version-anterior-agenda-en-desarrollo.png` | Versión de Fase 3: sección Agenda «En desarrollo» con el cliente y el pedido registrados | Actualización |
| `02-actualizada-historial.png` | Tras `adb install -r`: PED-001 conservado en el historial | Actualización |
| `03-actualizada-agenda-con-cita.png` | Agenda de la versión actualizada con la cita de Nala registrada; su recuperación tras finalizar el proceso se comprueba en la interfaz y en la base (`resultado.json`) | Actualización |

La captura `ejecuciones-anteriores/medium-phone-api-37-paso-11-intento-1-17-enlace-con-agenda-visible.png` muestra la sección Agenda de `MainActivity`, tomada durante el bloqueo descrito en la incidencia I8; documenta el fallo y no se usa como evidencia de aceptación.

## Verificación del manifiesto

Desde este directorio:

```powershell
Get-Content manifiesto-sha256.txt | ForEach-Object { $h, $r = $_ -split ' \*', 2; if ((Get-FileHash -Algorithm SHA256 -LiteralPath $r).Hash.ToLower() -ne $h) { "DIFERENTE $r" } }
```

```bash
sha256sum -c manifiesto-sha256.txt
```

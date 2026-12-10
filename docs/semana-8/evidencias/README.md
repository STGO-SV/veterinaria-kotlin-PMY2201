# Evidencias de Fase 1

Artefactos de las ejecuciones del 10/12/2026 sobre el commit productivo `bf11d5a85525f62c056277754859d5153990d675`, rama `semana-8`. Los informes XML de Gradle no contienen un campo de commit; la asociación se establece porque todas las ejecuciones se realizaron con HEAD en ese commit y el árbol de trabajo limpio, según el [informe de auditoría](../auditoria-fase-1.md). Las horas corresponden a Chile continental (UTC−03:00).

## Estructura

| Directorio | Contenido | Comprobación |
|---|---|---|
| [`unitarias/app/`](unitarias/app/) | XML de `PresentacionClinicaTest` | V2 |
| [`unitarias/datos/`](unitarias/datos/) | XML de las seis suites de `:datos` | V2 |
| [`unitarias/utilidades/`](unitarias/utilidades/) | XML de las dos suites de `:utilidades` | V2 |
| [`instrumentadas/pixel-6-api-35/`](instrumentadas/pixel-6-api-35/) | XML, código de salida, `device-info.pb` y 19 registros de Logcat | V3 |
| [`instrumentadas/medium-phone-api-37/`](instrumentadas/medium-phone-api-37/) | XML, código de salida, `device-info.pb` y 19 registros de Logcat | V4 |
| [`lint/`](lint/) | XML de Android Lint, variante debug | V5 |
| [`registros/gradle/`](registros/gradle/) | Salida de cada invocación de Gradle y resumen de comandos | V1 a V5 |
| [`registros/emulador/`](registros/emulador/) | Salida del proceso de cada emulador | V3, V4, V6 |
| [`ejecucion/pixel-6-api-35/`](ejecucion/pixel-6-api-35/) | Capturas y jerarquía de interfaz | V6 |
| [`ejecucion/medium-phone-api-37/`](ejecucion/medium-phone-api-37/) | Captura y jerarquía de interfaz | V6 |
| [`manifiesto-sha256.txt`](manifiesto-sha256.txt) | SHA-256 de todos los artefactos de este directorio, salvo este índice y el propio manifiesto | Integridad |

Los identificadores V1 a V6 se describen en [Resultados de validación](../resultados-validacion.md).

## Procedencia

| Artefacto | Tarea o comando de origen | Ubicación de origen |
|---|---|---|
| XML unitarios | `:app:testDebugUnitTest`, `:datos:test`, `:utilidades:test` con `--rerun` | `*/build/test-results/` |
| XML instrumentados, `test-result-exit-code.txt`, `device-info.pb`, Logcat | `:app:connectedDebugAndroidTest`, una corrida por AVD | `app/build/outputs/androidTest-results/connected/debug/`, copiado al terminar cada corrida |
| XML de Lint | `:app:lintDebug --rerun` | `app/build/reports/lint-results-debug.xml` |
| Registros de Gradle | Redirección de la salida estándar y de error de cada invocación | Directorio temporal de diagnóstico |
| Registros del emulador | Salida del proceso `emulator` | Directorio temporal de diagnóstico |
| Capturas | `adb exec-out screencap -p` | Emulador |
| Jerarquía de interfaz | `adb shell uiautomator dump` | Emulador |

Los registros de Logcat conservan sus nombres originales, con el prefijo `logcat-` seguido de la suite y el caso.

## Tratamiento de los artefactos

Se aplicaron dos tratamientos:

- **Original íntegro:** copia byte a byte del archivo producido por la herramienta.
- **Copia derivada:** copia en la que solo se sustituyeron datos del equipo. Los XML unitarios cambian el atributo `hostname` por `host-local`, como en las evidencias de Semana 7. El XML de Lint convierte la ruta absoluta de `gradle/libs.versions.toml` en relativa. Los registros sustituyen la carpeta del usuario por `%USERPROFILE%` y la ruta del repositorio por `<repositorio>`. Se comprobó con `diff` que solo difieren las líneas que contienen esos valores, y que se conservan los finales de línea. Los registros de Gradle cambian además la extensión `.log` a `.txt`, porque `.gitignore` excluye `*.log`.

Los originales de las copias derivadas se conservan fuera del repositorio. Sus SHA-256 permiten contrastarlos:

| Archivo | Tratamiento | SHA-256 incorporado | SHA-256 original |
|---|---|---|---|
| `unitarias/app/TEST-cl.duoc.veterinariaapp.PresentacionClinicaTest.xml` | Host anonimizado | `6e3aa6dbeefae69918b0e77ede95e53614f25edc1a361c63b0da28e31505a0dc` | `4b0647845d1257c5b58f675853cc13390efe06c5594a82fe05aae138b4a706ab` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CalculosHistoricosTest.xml` | Host anonimizado | `a71777df480bc4373119604f43166e4c39185f69da19777ed2b3ab72e0aebf64` | `be1fc8094d665b491ce37129f45a87c94b5e993d8b0ee1880a2b51d0618c20a2` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.CompraVeterinariaTest.xml` | Host anonimizado | `2c6f04fc00778545b6c88dcb1e374d158392c83223e293a6a82916da0257ff2b` | `67de964bd2ac253cb92b6d9e0114f2928a511aab5842b4aa97a57b58dc8fc0da` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.IdentidadClienteHistoricaTest.xml` | Host anonimizado | `5d51a1e28a940dce1cb8a23834c56bac3ba34678350d43e7319983bee985c6de` | `7eb19697ac1134a65fcb03a6621ba954932c632965a3a5e243d87eed9c4ee7dc` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.PromocionTest.xml` | Host anonimizado | `ebc1b3416026571acc86ee1684196dc2992a5a909f1dffcbc958f778e6a2336e` | `7bce7917aeb876a37d91001f2c228729f79744bf0e579861cb64ce2efc97c1af` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RegistroVeterinarioTest.xml` | Host anonimizado | `ef3be7f6e6c087f82c7cf2c420fe5573c3dfa637c730f7582c809a5bf7f6fbc5` | `f6c64078bf8c74777e745a676ecb4d8a35fb991a1548571ccd693d0f689c4a1c` |
| `unitarias/datos/TEST-cl.duoc.veterinariaapp.datos.RepositoriosClinicaTest.xml` | Host anonimizado | `4e71c69728e074337811cc36c4e8a955a7dbadbb1605352927b903294c0004af` | `5589104b62d0edd012b88923235ee6bbda3d4f5d9a76ef01d58cedabfc9c4d9c` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.TelefonosHistoricosTest.xml` | Host anonimizado | `9cd78375b3f603f6c00011584e878cd16d2dc95c87fc02047aee5e16ebeab082` | `a9fabcb9be750939d12ba49c087e6536f36530258cdb4c302692af2b70213daa` |
| `unitarias/utilidades/TEST-cl.duoc.veterinariaapp.utilidades.ValidacionSemana3Test.xml` | Host anonimizado | `b0806792132abf231c096f202a73661ff82f8e075c5de821ba720376eaaea4c2` | `d973605ef86cc34b06c9e01b6beab937d4fbd0a0eee7b640109798e5826c030c` |
| `lint/lint-results-debug.xml` | Ruta convertida a relativa | `dc79e275d18d59dc2ec90e93f3c58fede085720259e8684ddf865261d75d6078` | `1042b847bb575a8f310ca7e7f8c8d3d722fda311f7351981e172771b89c4152c` |
| `registros/gradle/07-lint.txt` | Rutas sustituidas | `0afec9e929469491ea7e3a28b0a1075923c2ad0b7f39f9360b73a8fadd2f3a76` | `f45b25c8bdf969af9b737e5330eb6bff099bb8b006a1e90c0889b70dccc90b60` |
| `registros/gradle/08-connected35.txt` | Rutas sustituidas | `1aaeb0af1a43b4795a480829ad03cd69c8c27cd7cd8d8cf48d8b34e056795300` | `4ee2a95074678116c0a0d7c7cecec71e61ba029a17412b559d38289c8e862150` |
| `registros/gradle/09-connected37.txt` | Rutas sustituidas | `9a76e9bea88c6ae333c65b20213276907f5ee4d52043e777cc59e7827d5ce94a` | `cf4ac811bb9a37d5290a4d390d6760fa124c55c7969dd236d82d65cd13a0a502` |
| `registros/gradle/10-fullRebuild.txt` | Rutas sustituidas | `7133c3f92bfa9c92c3b19ab4843ec85fa9008a67a37573e9a90580542f7b915f` | `5f00ea36c9105daccfcd52a1b6552c2d015edb9ff6a43a91de66df443c8e8f7d` |
| `registros/emulador/emulador-pixel-6-api-35.txt` | Rutas sustituidas | `19feb53eb53cbaa5e9878e13f5d281acccc5f391eeb8b24c3cc47ebec9db6e49` | `72c23934bc272af984d9e6a8230035444a4763437327275010491673540549cf` |
| `registros/emulador/emulador-medium-phone-api-37.txt` | Rutas sustituidas | `14909618733cead116f1740caccccfdd57153f5b6ff012dbc47d5318f3f7edb1` | `c10c2bd72aacd38dec257808ffb079ecc34a8ecf8bac62b93af66c6c84e8f2e5` |

Los demás artefactos son originales íntegros. Entre ellos están los XML instrumentados, los registros de Logcat, `device-info.pb`, `test-result-exit-code.txt`, las capturas, las jerarquías de interfaz, el resumen de comandos y los registros de Gradle `00` a `06`. Estos registros no contenían rutas del equipo.

## Ejecución de la aplicación

Las capturas y jerarquías proceden de la comprobación V6. Se verificó visualmente el contenido de cada captura.

| Archivo | Dispositivo | Estado que acredita |
|---|---|---|
| [`clientes-tras-arranque.png`](ejecucion/pixel-6-api-35/clientes-tras-arranque.png) | Pixel 6 API 35 | Arranque en frío completado: barra con cinco pestañas, resumen vacío y formulario de registro de clientes |
| [`clientes-tras-recorrer-pestanas.png`](ejecucion/pixel-6-api-35/clientes-tras-recorrer-pestanas.png) | Pixel 6 API 35 | La aplicación sigue operativa en Clientes después de recorrer las cinco pestañas |
| [`jerarquia-ui-clientes-tras-arranque.xml`](ejecucion/pixel-6-api-35/jerarquia-ui-clientes-tras-arranque.xml) | Pixel 6 API 35 | Textos y límites de los elementos visibles tras el arranque |
| [`clientes-tras-recorrer-pestanas.png`](ejecucion/medium-phone-api-37/clientes-tras-recorrer-pestanas.png) | Medium Phone API 37.0 | La aplicación sigue operativa en Clientes después de recorrer las cinco pestañas |
| [`jerarquia-ui-clientes-tras-arranque.xml`](ejecucion/medium-phone-api-37/jerarquia-ui-clientes-tras-arranque.xml) | Medium Phone API 37.0 | Textos y límites de los elementos visibles tras el arranque |

Las capturas muestran la sección Clientes; no acreditan visualmente el contenido de las demás secciones. Esa comprobación se realizó mediante volcados intermedios de la jerarquía, que no se conservaron ([artefactos no disponibles](../resultados-validacion.md#artefactos-no-disponibles)).

## Exclusiones

No se incorporaron APK, cachés, dependencias descargadas ni los archivos `test-result.pb`, que contienen rutas absolutas del equipo en formato binario. Tampoco se incorporaron los informes HTML, TXT y SARIF de Lint, porque su contenido coincide con el XML. Los informes conservados no contienen credenciales ni datos personales; los datos usados por las pruebas son ficticios.

## Verificación de integridad

La regla `docs/semana-8/evidencias/** -text -diff` de `.gitattributes` impide que Git convierta los finales de línea al extraer el repositorio. De este modo los artefactos conservan los bytes registrados en el manifiesto, también con `core.autocrlf=true`.

Desde este directorio:

```bash
sha256sum -c manifiesto-sha256.txt
```

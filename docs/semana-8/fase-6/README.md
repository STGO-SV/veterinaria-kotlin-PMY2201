# Semana 8, Fase 6: Content Provider e intercambio seguro de información

Esta fase incorpora `ProveedorPedidos`, un Content Provider de solo lectura que permite a otras aplicaciones autorizadas consultar los pedidos persistidos. Solo expone su identificador, estado, total y fecha. El acceso exige un permiso personalizado de nivel `signature`.

## Referencias Git

| Commit | Contenido |
|---|---|
| `3e48848` | Punto de partida (cierre de Fase 5) |
| `4bb23ad` | Código productivo: `ContratoPedidos`, `ProveedorPedidos`, permisos y declaración en el manifiesto |
| `b352e95` | `ProveedorPedidosTest` y módulo de consumidores de prueba `:consumidor-pedidos` |
| `d5455ec` | Procedimiento ADB [`consumo_fase6.py`](../herramientas/consumo_fase6.py) |
| Commit posterior | Esta documentación y sus evidencias |

## Contrato público

El contrato está definido en [`ContratoPedidos`](../../../app/src/main/java/cl/duoc/veterinariaapp/ContratoPedidos.kt). La authority deriva del `applicationId` (`cl.duoc.veterinariaapp`).

| Elemento | Valor |
|---|---|
| Authority | `cl.duoc.veterinariaapp.pedidos` |
| Listado | `content://cl.duoc.veterinariaapp.pedidos/pedidos`, ordenado por número de pedido |
| Pedido individual | `content://cl.duoc.veterinariaapp.pedidos/pedidos/PED-001` (identificador canónico `PED-NNN`) |
| Tipo MIME del listado | `vnd.android.cursor.dir/vnd.cl.duoc.veterinariaapp.pedido` |
| Tipo MIME del pedido | `vnd.android.cursor.item/vnd.cl.duoc.veterinariaapp.pedido` |
| Permiso de lectura | `cl.duoc.veterinariaapp.permission.LEER_PEDIDOS` (`signature`) |

| Columna | Tipo | Contenido |
|---|---|---|
| `id_pedido` | texto | Identificador visible (`PED-001`) |
| `estado` | texto | Estado vigente: `CONFIRMADO`, `EN_PREPARACION`, `LISTO_PARA_RETIRO`, `ENTREGADO` o `CANCELADO` |
| `total_clp` | entero | Total histórico confirmado, en pesos chilenos |
| `fecha` | texto | Fecha de confirmación ISO-8601 (`aaaa-mm-dd`) |

No se exponen el cliente, sus datos de contacto, las líneas del pedido, las citas ni ninguna otra tabla.

## Comportamiento e integración con Room

- **Fuente de datos.** `query` lee el repositorio de la aplicación (`RepositorioClinicaPersistente` sobre Room) con sus métodos tipados `pedidosConfirmados()` y `pedido(id)`. Por eso refleja los pedidos persistidos y los cambios de estado de la Fase 5 sin copias propias. El esquema Room no cambia.
- **Validación:**
  - Solo se admiten las dos URI del contrato y columnas del contrato en la proyección; una proyección vacía equivale a todas.
  - El identificador debe tener la forma `PED-NNN`; si está bien formado pero no existe, se devuelve un cursor vacío.
  - `selection`, `selectionArgs` y `sortOrder` no se admiten.
  - Cualquier otra entrada provoca `IllegalArgumentException`.
  - Ningún parámetro externo se incorpora a texto SQL.
- **Escritura.** `insert`, `update` y `delete` lanzan `UnsupportedOperationException`. Además, el manifiesto exige un permiso de escritura distinto (`ESCRIBIR_PEDIDOS`, `signature`) que ninguna aplicación solicita, por lo que una aplicación con permiso de lectura recibe `SecurityException` antes de llegar al proveedor.
- **Concurrencia.** Android invoca `query` en hilos del pool de Binder para los llamadores externos, nunca en el hilo principal de VeterinariaApp. El repositorio es seguro para uso concurrente. Si un componente del propio proceso consultara desde el hilo principal, la consulta se rechaza con `IllegalStateException` en lugar de bloquear la interfaz. `onCreate` no abre la base de datos.
- **Recursos.** El resultado es un `MatrixCursor` en memoria, ya poblado. No se retienen cursores de Room; el consumidor cierra el cursor recibido.

## Permisos y modelo de confianza

- `LEER_PEDIDOS` tiene nivel `signature`. Android solo lo concede a una aplicación firmada con el mismo certificado que VeterinariaApp; no se muestra al usuario ni puede concederse manualmente. La confianza, por tanto, se deposita en quien controla la clave de firma: solo las aplicaciones de ese mismo desarrollador pueden leer.
- En las pruebas, VeterinariaApp debug y los consumidores se firman con la clave de depuración local del SDK, que no forma parte del repositorio. Una versión de distribución requeriría firmar ambas con la misma clave de publicación.
- El proveedor está exportado (`exported="true"`) solo para aplicaciones con el permiso. `grantUriPermissions="false"`: no se conceden permisos temporales por URI. No se exportan otros componentes nuevos.
- La aplicación consumidora declara `<queries><provider android:authorities=.../></queries>` para que el proveedor le sea visible desde Android 11. Esta declaración no concede acceso.

## Ejemplo de consulta

Una aplicación firmada con el mismo certificado declara `<uses-permission android:name="cl.duoc.veterinariaapp.permission.LEER_PEDIDOS" />` y el bloque `<queries>`, y consulta fuera del hilo principal:

```kotlin
val uri = Uri.parse("content://cl.duoc.veterinariaapp.pedidos/pedidos")
contentResolver.query(uri, arrayOf("id_pedido", "estado", "total_clp"), null, null, null)?.use { cursor ->
    while (cursor.moveToNext()) {
        val id = cursor.getString(0)
        val estado = cursor.getString(1)
        val total = cursor.getLong(2)
    }
}
```

El ejemplo completo está en [`ConsultaExternaTest`](../../../consumidor-pedidos/src/androidTest/java/cl/duoc/veterinariaapp/consumidor/ConsultaExternaTest.kt).

## Consumidores de prueba

El módulo [`:consumidor-pedidos`](../../../consumidor-pedidos/build.gradle.kts) no tiene interfaz. Define dos variantes, cada una con paquete y UID propios:

| Variante | Paquete | Permiso |
|---|---|---|
| `autorizado` | `cl.duoc.veterinariaapp.consumidor.autorizado` | Solicita `LEER_PEDIDOS`; misma firma de depuración |
| `sinPermiso` | `cl.duoc.veterinariaapp.consumidor.sinpermiso` | No lo solicita |

`ConsultaExternaTest` se ejecuta en el proceso de cada variante. Cada prueba se omite (`assume`) en la variante que no le corresponde.

## Resultados

| Comprobación | Resultado |
|---|---|
| Compilación debug, Kotlin de release y `:consumidor-pedidos` | Correcta |
| Android Lint (`:app`) | 0 errores y 8 advertencias, las mismas categorías que la línea base |
| Android Lint (`:consumidor-pedidos`) | 0 errores y 1 advertencia (`MissingApplicationIcon`, sin efecto en un consumidor de prueba sin interfaz) |
| Pruebas unitarias | 136 de 136; no cambian en esta fase |
| Instrumentadas, Pixel 6 API 35 (suite completa) | 97 de 97 (91 heredadas y 6 nuevas) |
| Instrumentadas, Medium Phone API 37.0 (`ProveedorPedidosTest`) | 6 de 6 |
| Procedimiento ADB, API 37 | 13 de 13 |
| Procedimiento ADB, API 35 | 12 de 13; ver la incidencia I1 |

Pruebas de `ProveedorPedidosTest`, en el proceso de la aplicación con Room aislado:

| Id | Comportamiento |
|---|---|
| C01 | El listado devuelve los pedidos persistidos con las columnas del contrato |
| C02 y C03 | Consulta individual con proyección parcial; un identificador inexistente devuelve un cursor vacío |
| C04 | Un cambio de estado persistido se refleja en la consulta siguiente |
| C05 | Se rechazan URI ajenas (`clientes`, subrutas), identificadores mal formados, columnas privadas, filtros y ordenamientos; tipos MIME |
| C06 | `insert`, `update` y `delete` se rechazan sin modificar datos |
| C07 | Una consulta desde el hilo principal del proceso se rechaza |

Pruebas entre aplicaciones, ejecutadas con [`consumo_fase6.py`](../herramientas/consumo_fase6.py) sobre datos creados mediante la interfaz (PED-001 avanzado a «En preparación» desde el detalle):

| Id | Identidad | Comportamiento | API 35 | API 37 |
|---|---|---|---|---|
| E01 y E02 | `autorizado` | Listado y pedido individual con el estado vigente `EN_PREPARACION`; `PED-999` devuelve un cursor vacío | Aprobada | Aprobada |
| E03 | `autorizado` | `insert`, `update` y `delete` reciben `SecurityException`; se rechazan una columna privada, una URI ajena y un filtro | Aprobada | Aprobada |
| E04 | `sinPermiso` | La lectura y la escritura reciben `SecurityException` («Permission Denial … requires …LEER_PEDIDOS») | Aprobada | Aprobada |
| Shell | usuario `shell` (UID 2000) | `content query` recibe la misma denegación | Denegación registrada manualmente (I1) | Aprobada |

El procedimiento comprueba además que el sistema concedió `LEER_PEDIDOS` solo a la variante autorizada y que los UID de las consumidoras son distintos del de VeterinariaApp.

## Incidencias y limitaciones

- **I1.** En API 35, la comprobación del usuario `shell` falló por un defecto del procedimiento: `content query` escribe la denegación en stderr y la envoltura `Dispositivo.ejecutar` solo captura stdout. La denegación se registró con una ejecución manual del mismo comando ([`content-query-shell-api35.txt`](evidencias/consumo/content-query-shell-api35.txt)). El script se corrigió (`2>&1`) antes de API 37, donde aprobó 13 de 13. El procedimiento no se repitió en API 35 porque las demás comprobaciones ya habían aprobado y la corrección solo afecta la captura de esa salida.
- El nivel `signature` vincula el acceso a la clave de firma. Con builds de depuración, cualquier aplicación firmada con la misma clave de depuración local obtiene el permiso, lo que es aceptable para la validación pero no para la distribución.
- El proveedor no notifica cambios a los consumidores (`ContentObserver`); deben volver a consultar. No forma parte del requisito.
- La regresión externa de fases anteriores no se repitió y queda reservada para Fase 8, junto con la revalidación pendiente de Fase 5 en API 35.

## Reproducción

Requisitos generales: los de la [reproducción de Fase 4](../fase-4/README.md#reproducción).

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :consumidor-pedidos:lintAutorizadoDebug :app:compileReleaseKotlin
```

```powershell
$env:ANDROID_SERIAL = "emulator-5554"; .\gradlew.bat :app:connectedDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
.\gradlew.bat :app:assembleDebug :consumidor-pedidos:assembleDebug :consumidor-pedidos:assembleAutorizadoDebugAndroidTest :consumidor-pedidos:assembleSinPermisoDebugAndroidTest -PdemostrarProgreso=false
```

```powershell
python docs/semana-8/herramientas/consumo_fase6.py --adb <adb> --serial emulator-5554 --apk app/build/outputs/apk/debug/app-debug.apk --consumidor consumidor-pedidos/build/outputs/apk --salida <directorio>
```

El procedimiento borra los datos de VeterinariaApp, registra datos ficticios e instala las dos variantes consumidoras. Debe ejecutarse con un límite de tiempo externo, según la [guía de herramientas](../herramientas/README.md). Las cuatro APK deben compilarse en el mismo equipo, para que compartan la clave de depuración.

## Evidencias

[`evidencias/`](evidencias/) contiene:

- `consumo/`: la captura del detalle con PED-001 en preparación (API 37), las salidas de `am instrument` de ambas variantes, el extracto de Logcat con la identidad y los datos consultados, la denegación al usuario `shell` y los resultados JSON del procedimiento.
- `instrumentadas/`: los informes XML de API 35 y API 37.
- Un [manifiesto SHA-256](evidencias/manifiesto-sha256.txt) que se excluye a sí mismo.

| Evidencia | Acredita |
|---|---|
| [Captura del detalle](evidencias/consumo/detalle-en-preparacion-api37.png) | Pedido real PED-001 en estado «En preparación», origen de los datos consultados |
| [Logcat API 37](evidencias/consumo/logcat-consulta-externa-api37.txt) | Consulta autorizada desde otro UID (`[PED-001, EN_PREPARACION, 36652, 2026-12-12]`) y denegación a la variante sin permiso |
| [Salida de la variante autorizada](evidencias/consumo/instrument-autorizado-api37.txt) | E01 a E03 aprobadas |
| [Salida de la variante sin permiso](evidencias/consumo/instrument-sin-permiso-api37.txt) | E04 aprobada |

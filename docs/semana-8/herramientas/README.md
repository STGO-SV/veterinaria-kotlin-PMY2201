# Herramientas de validación externa

Procedimientos ADB en Python 3 usados en Semana 8. Cada uno corresponde al commit y a la fase que lo documenta, y se conserva sin cambios como registro histórico.

| Script | Fase | Uso |
|---|---|---|
| `supervivencia_proceso.py` | 2 | Persistencia tras la finalización del proceso. Define `Dispositivo`, la envoltura de `adb` que reutilizan los demás. |
| `validacion_fase3.py` | 3 | Activities e Intents. Define `Validacion`, `preparar`, `ajustes` y `restablecer`. |
| `validacion_fase4.py` | 4 | Agenda y regresión externa de Fase 4. |
| `actualizacion_fase4.py` | 4 | Actualización desde el APK de Fase 3. |
| `navegacion_fase4b.py` | 4B | Matriz de navegación N01 a N20. |
| `servicio_fase5.py` | 5 | Service en segundo plano, apertura del historial desde el aviso, permiso denegado y evento real `ACTION_POWER_CONNECTED`. |
| `consumo_fase6.py` | 6 | Consulta del Content Provider desde las variantes de `:consumidor-pedidos` y desde el usuario `shell`. |
| `capturas_fase7.py` | 7 | Capturas de la interfaz: principal, historial, cantidad no válida, horizontal, fuente al 200 % y tema oscuro. |
| `integracion_fase8.py` | 8 | Secuencia integrada: cliente y pedido, Service y aviso en segundo plano, notificación hacia el historial, cancelación, receptor, Content Provider, enlace externo, agenda y recuperación tras finalizar el proceso. |

## Mecanismos reutilizables

Un procedimiento nuevo debe importar estos mecanismos en lugar de reimplementarlos. Todos provienen de los incidentes I1 a I4 de la validación de Fase 4B (`docs/semana-8/fase-4b/validacion-fase-4b.md`, en el repositorio Git).

| Riesgo | Mecanismo existente |
|---|---|
| Interactuar sin que la aplicación esté en primer plano | `Validacion.esperar_superior(componente, segundos)` antes de cada gesto. `Navegacion.pestana` lo combina con `plegar_panel` (`cmd statusbar collapse`), porque un deslizamiento sobre el lanzador despliega el panel de notificaciones (I1). |
| Escribir texto sin foco | `Navegacion.escribir` toca el campo y espera `mInputShown=true` en `dumpsys input_method` (máximo 5 s) antes de `input text`. Tras escribir, conviene confirmar el texto con `Dispositivo.esperar`. |
| Pulsar Atrás suponiendo que el teclado está abierto | `Dispositivo.ocultar_teclado` envía Atrás solo si `dumpsys input_method` indica teclado visible. Las pulsaciones de navegación se envían por separado con `atras`. |
| Interpretar Activities en estado transitorio | `Navegacion.registros` y `Navegacion.pila` excluyen las Activities con `finishing=true` (marcador `f}` en `dumpsys`), que el sistema aún está destruyendo (I3). |
| Repetir procedimientos completos | `navegacion_fase4b.py --repeticiones N` repite solo los escenarios críticos dentro de una misma ejecución. Por política, cada procedimiento admite como máximo dos intentos. |
| Ejecuciones indefinidas ante fallos del entorno | Las llamadas a `adb` no tienen límite de tiempo propio. Se ejecutan con un límite externo, por ejemplo `timeout 2400 python ...` en Git Bash. Un emulador degradado (I2, I4) se reinicia como máximo una vez por AVD. |

Las políticas de documentación del proyecto (`docs/politicas-documentacion.md`, en el repositorio Git) establecen los límites de intentos, reinicios y diagnóstico.

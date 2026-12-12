# Políticas de documentación

Políticas transversales de documentación, evidencias y control de versiones del proyecto `veterinaria-kotlin`. Se aplican a todas las fases de desarrollo salvo instrucción expresa en contrario.

Este documento se incorporó en la Fase 2 de Semana 8 a partir de las políticas generales vigentes del proyecto. Excluye las instrucciones operativas destinadas a asistentes de desarrollo y la configuración local del entorno, que no forman parte del repositorio.

Las siguientes políticas son transversales a todas las fases de desarrollo del proyecto y deberán respetarse salvo instrucción expresa en contrario.

## Principios de proporcionalidad, alcance y cierre

El proyecto constituye un ejercicio académico y no tiene por objetivo el desarrollo de un producto comercial viable.

1. Alcance: la rúbrica y las instrucciones académicas determinan las funcionalidades exigidas. Toda ampliación deberá tener una justificación funcional, técnica o académica concreta.
2. Validación: las pruebas deberán acreditar comportamientos relevantes y criterios de aceptación identificables. No se establecerán objetivos arbitrarios de cantidad de pruebas, cobertura, repeticiones o artefactos.
3. Incidencias: los defectos bloqueantes deberán resolverse. Las limitaciones no bloqueantes deberán documentarse y no originarán automáticamente nuevas investigaciones, refactorizaciones o intervenciones.
4. Documentación: deberá facilitar la comprensión, reproducción y evaluación del proyecto terminado. No será necesario reconstruir exhaustivamente el proceso de desarrollo ni incorporar registros redundantes al entregable académico.
5. Cierre: una vez satisfechos los criterios de aceptación, se concluirá la intervención. No se realizarán optimizaciones, ampliaciones o refactorizaciones por el mero hecho de que sean técnicamente posibles.
6. Preservación de resultados: no se repetirán validaciones previamente aprobadas cuando pueda demostrarse que los cambios posteriores no afectan su validez.
7. Continuidad operativa: las incidencias de infraestructura estarán sujetas a límites explícitos de diagnóstico y reintentos. Agotado el presupuesto autorizado, se preservarán los resultados y se continuará con las tareas independientes.
8. Integridad: la simplificación de los procedimientos no autoriza ocultar defectos, debilitar comprobaciones relevantes, fabricar evidencias ni declarar aprobados criterios no acreditados.

Estos principios prevalecerán sobre disposiciones anteriores que impongan esfuerzos desproporcionados respecto del alcance académico.

## Política de pruebas y validación

Esta política concreta los principios anteriores. Prevalece sobre las disposiciones de las secciones 8 a 11 cuando estas impliquen repetir validaciones o ampliar los procedimientos.

- Se utilizará un AVD principal para el desarrollo y las comprobaciones exploratorias.
- Se utilizará un segundo AVD solo para acreditar comportamientos nuevos cuya compatibilidad entre versiones de Android sea relevante.
- Las pruebas unitarias e instrumentadas se centrarán en los requisitos y en los riesgos reales de cada fase. La regresión automatizada cubrirá los puntos de integración afectados por los cambios.
- La validación externa (procedimientos ADB) se consolidará en Fase 8. No se repetirán en cada fase las matrices históricas completas.
- Cada procedimiento externo admite como máximo dos intentos, incluida la ejecución inicial.
- Cada AVD admite como máximo un reinicio adicional ante incidencias.
- El diagnóstico activo de una incidencia de infraestructura no superará 15 minutos.
- No se reintentará sin una justificación técnica concreta.
- Los contadores son acumulativos y no se restablecen mediante cambios de script, commits ni reinicios.
- Agotado un presupuesto, se preservarán los resultados obtenidos y se continuará con las tareas independientes.
- Un defecto productivo confirmado que impida satisfacer la rúbrica se tratará como bloqueante. Los problemas secundarios se documentarán sin ampliar automáticamente el alcance.
- Los procedimientos ADB se ejecutarán con un límite de tiempo externo y reutilizarán los mecanismos descritos en [`docs/semana-8/herramientas/`](semana-8/herramientas/README.md).

## Conjuntos documentales y entregable académico

Se distinguen tres conjuntos:

- **Documentación académica:** información necesaria para comprender, compilar, ejecutar y evaluar el proyecto conforme a la rúbrica.
- **Documentación técnica:** decisiones arquitectónicas relevantes, limitaciones y procedimientos de desarrollo.
- **Archivo de auditoría:** registros originales, resultados completos, diagnósticos y evidencias detalladas.

En las fases restantes:

- La documentación será concisa y no duplicará información entre documentos.
- Se conservarán capturas representativas de los requisitos acreditados.
- Los resultados de las pruebas se presentarán resumidos.
- Los registros detallados se incorporarán solo cuando sean necesarios para acreditar una afirmación relevante.
- Se mantendrán la trazabilidad y la integridad (manifiesto SHA-256) de los artefactos que se preserven.
- No se generarán expedientes extensos por defecto.

Se preservan los informes, evidencias y manifiestos históricos existentes, sin eliminarlos ni reescribir el historial. El contenido del ZIP académico se seleccionará durante la consolidación final: se excluirán los registros redundantes, los diagnósticos intermedios y las evidencias innecesarias, y se conservará el código de las pruebas relevantes.

## 1. Principios generales

- La documentación constituye parte integral del desarrollo.
- Toda modificación significativa deberá contar con documentación proporcional a su alcance.
- La documentación deberá representar fielmente el estado efectivo del proyecto.
- No se documentarán funcionalidades proyectadas como si estuvieran implementadas.
- Se distinguirá explícitamente entre implementación, compilación, ejecución, validación y aceptación.
- No se fabricarán resultados, registros de ejecución ni evidencias.
- Las limitaciones, incidencias y comprobaciones pendientes deberán quedar registradas.

## 2. Idioma y redacción

- La documentación técnica se redactará en español.
- Se preservará la terminología técnica en inglés cuando su traducción resulte imprecisa o innecesaria.
- Se respetarán las convenciones de nomenclatura existentes en el proyecto.
- Se utilizará un registro formal, técnico, preciso y objetivo.
- Se evitarán expresiones promocionales, valoraciones subjetivas, adornos y afirmaciones que no estén respaldadas por evidencia.
- No se utilizarán emojis como elementos decorativos de la documentación.

## 3. Organización documental

- El archivo `README.md` constituirá el punto principal de acceso a la documentación.
- La documentación especializada se organizará dentro de `docs/`.
- Se preservará la estructura documental existente cuando resulte adecuada.
- Cada iteración deberá disponer de un directorio identificable para sus documentos y evidencias.
- Se evitará concentrar toda la documentación en un único archivo de extensión excesiva.
- Se evitará duplicar información entre documentos cuando pueda utilizarse una referencia interna.
- Los documentos deberán contar con encabezados descriptivos y una jerarquía coherente.

## 4. Preservación histórica

- No se eliminará ni sobrescribirá la documentación correspondiente a iteraciones anteriores.
- Los informes históricos deberán conservar los resultados correspondientes al estado del proyecto en que fueron generados.
- Las modificaciones posteriores no invalidarán ni reemplazarán retrospectivamente resultados históricos.
- Se distinguirá entre documentación histórica y documentación vigente.
- Los documentos históricos deberán identificar el commit al que corresponden.
- Las correcciones documentales deberán quedar registradas mediante el historial de Git.

## 5. Documentación de arquitectura

Toda modificación arquitectónica significativa deberá documentar, cuando corresponda:

- Contexto y problema abordado.
- Estado anterior.
- Decisión adoptada.
- Justificación técnica.
- Alternativas consideradas.
- Componentes afectados.
- Responsabilidades.
- Dependencias.
- Flujo de datos.
- Gestión del estado.
- Ciclo de vida.
- Implicaciones de seguridad.
- Limitaciones conocidas.
- Consecuencias sobre la mantenibilidad.

Se utilizarán diagramas Mermaid cuando contribuyan efectivamente a comprender la arquitectura o los flujos de información.

Los diagramas deberán representar la implementación real y mantenerse sincronizados con el código correspondiente.

## 6. Documentación del código fuente

- Se priorizará el código legible y autoexplicativo.
- Se utilizarán comentarios para explicar decisiones, restricciones, invariantes y comportamientos no evidentes.
- No se agregarán comentarios que se limiten a repetir literalmente lo que hace una instrucción.
- Se utilizará KDoc para documentar contratos, interfaces y operaciones cuya comprensión requiera información adicional.
- Se documentarán especialmente las operaciones transaccionales, los mecanismos de concurrencia, los contratos entre componentes y las restricciones de seguridad.
- Los comentarios deberán actualizarse cuando cambie el comportamiento del código asociado.
- No se introducirán comentarios redundantes con el único propósito de aumentar artificialmente el volumen de documentación.

## 7. Trazabilidad de requisitos

Cada fase deberá permitir establecer una correspondencia verificable entre:

1. Requerimiento.
2. Criterio de aceptación.
3. Implementación.
4. Archivos y componentes involucrados.
5. Pruebas asociadas.
6. Resultados obtenidos.
7. Evidencias disponibles.
8. Commit correspondiente.

Se utilizarán identificadores estables para los requerimientos, pruebas, hallazgos y evidencias cuando resulte pertinente.

Un requerimiento no se considerará satisfecho únicamente porque exista código relacionado con él.

## 8. Documentación de pruebas

Los informes de validación deberán identificar:

- Objetivo de la prueba.
- Comportamiento esperado.
- Condiciones iniciales.
- Comandos de ejecución.
- Entorno utilizado.
- Resultados efectivos.
- Código de retorno.
- Pruebas aprobadas, fallidas, omitidas o bloqueadas.
- Ubicación de los artefactos originales.
- Limitaciones de la comprobación.

Se distinguirá entre casos de prueba distintos y número total de ejecuciones.

Las ejecuciones realizadas en diferentes dispositivos o versiones de Android deberán registrarse independientemente.

No se presentará la compilación de una prueba como evidencia de su ejecución exitosa.

## 9. Preservación de evidencias técnicas

Se conservarán los artefactos originales relevantes, incluyendo, cuando corresponda:

- Informes XML de pruebas unitarias.
- Informes XML de pruebas instrumentadas.
- Informes de Android Lint.
- Registros de compilación.
- Registros de ejecución.
- Extractos pertinentes de Logcat.
- Capturas de pantalla.
- Grabaciones de ejecución.
- Resultados de comprobaciones de integridad.

Los artefactos deberán organizarse por fase, tipo de comprobación y entorno de ejecución.

Se evitará depender exclusivamente de archivos temporales o de directorios `build/` susceptibles de ser sobrescritos por ejecuciones posteriores.

Los artefactos preservados no deberán modificarse para mejorar artificialmente sus resultados.

Si resulta necesario generar una versión depurada para evitar la exposición de información sensible, deberá identificarse explícitamente como una copia derivada.

## 10. Evidencias visuales

Las capturas y grabaciones deberán:

- Proceder de ejecuciones reales de la aplicación.
- Mostrar efectivamente el comportamiento que pretenden acreditar.
- Poseer una resolución suficiente para permitir su inspección.
- Identificar el dispositivo o configuración utilizada.
- Utilizar nombres descriptivos y consistentes.
- Estar asociadas a un requerimiento o caso de prueba.
- Incluir estados alternativos y condiciones de error cuando corresponda.

No se utilizarán imágenes generadas artificialmente, simulaciones gráficas ni representaciones estáticas como sustitutos de evidencias de ejecución.

Se verificará visualmente el contenido de cada captura antes de incorporarla a la documentación definitiva.

Una captura obtenida correctamente no constituye evidencia válida si no muestra el estado que se pretendía demostrar.

## 11. Integridad de evidencias

Los conjuntos de evidencias correspondientes a cierres técnicos deberán contar con manifiestos de integridad SHA-256.

Los manifiestos deberán:

- Utilizar rutas relativas.
- Identificar inequívocamente cada artefacto.
- Permitir una comprobación independiente.
- Corresponder a la versión definitiva de los archivos.
- Excluir el propio manifiesto para evitar referencias circulares.

Se verificará la integridad antes del cierre de cada fase que incorpore evidencias y nuevamente antes de generar el entregable definitivo.

## 12. Enlaces y portabilidad

- Se utilizarán rutas relativas para referencias internas del repositorio.
- Los enlaces internos deberán funcionar tanto desde una copia local como desde GitHub, cuando corresponda.
- No se utilizarán rutas absolutas dependientes del equipo del desarrollador.
- No se incorporarán enlaces a sesiones privadas de conversación con asistentes de IA como dependencias documentales.
- Los enlaces externos deberán dirigir a sus fuentes originales.
- Se evitarán parámetros de seguimiento innecesarios en las URL.
- Se comprobará la validez de los enlaces antes del cierre documental.
- La documentación deberá poder consultarse desde una extracción independiente del proyecto.

## 13. Fuentes y referencias técnicas

- Se priorizará la documentación oficial de Android, Kotlin, Gradle y las bibliotecas utilizadas.
- Las decisiones técnicas que dependan de restricciones de plataforma deberán fundamentarse en fuentes pertinentes.
- No se inventarán referencias, citas ni enlaces.
- Se distinguirá entre documentación oficial, recomendaciones de terceros y decisiones propias del proyecto.
- No se incorporarán referencias bibliográficas innecesarias cuando una explicación técnica directa resulte suficiente.

## 14. Seguridad y privacidad

La documentación y los artefactos versionados no deberán contener:

- Credenciales.
- Tokens de acceso.
- Claves privadas.
- Contraseñas.
- Información personal innecesaria.
- Datos reales de clientes.
- Configuraciones privadas del entorno.
- Rutas personales innecesarias.
- Información sensible obtenida durante las pruebas.

Los datos utilizados en pruebas y evidencias deberán ser ficticios.

Si se detecta información sensible, deberá informarse de su naturaleza y ubicación sin reproducir su contenido.

## 15. Control de versiones

- Las modificaciones deberán registrarse mediante commits de alcance coherente.
- Los mensajes de commit se redactarán en español y describirán la modificación realizada.
- Se distinguirán los cambios productivos de los exclusivamente documentales cuando resulte conveniente.
- No se mezclarán modificaciones no relacionadas dentro de un mismo commit.
- Los informes deberán identificar el commit productivo al que corresponden.
- Los commits intermedios constituirán puntos de control, no puntos de detención, salvo instrucción expresa.
- No se reescribirá el historial sin autorización.
- No se publicarán cambios en repositorios remotos sin autorización expresa.

## 16. Informes de cierre

Cada fase deberá concluir con un informe que incluya, según corresponda:

- Resumen de los objetivos.
- Modificaciones realizadas.
- Archivos creados, modificados o eliminados.
- Decisiones técnicas adoptadas.
- Requerimientos satisfechos.
- Resultados de compilación.
- Resultados de pruebas.
- Resultados de análisis estático.
- Evidencias generadas.
- Incidencias detectadas.
- Limitaciones del entorno.
- Comprobaciones pendientes.
- Hash completo de HEAD.
- Hash del árbol Git.
- Estado final del árbol de trabajo.
- Dictamen técnico.

Los informes deberán distinguir los resultados comprobados de las inferencias y recomendaciones.

## 17. Reproducibilidad

La documentación deberá proporcionar información suficiente para que un tercero pueda:

- Obtener el proyecto.
- Identificar sus requisitos de entorno.
- Configurar las herramientas necesarias.
- Compilar la aplicación.
- Ejecutar las pruebas.
- Interpretar sus resultados.
- Comprobar las evidencias.
- Verificar la integridad del entregable.

No deberá depender de conocimientos implícitos, archivos privados, conversaciones previas ni configuraciones exclusivas del equipo original.

## 18. Proporcionalidad documental

La documentación deberá ser exhaustiva respecto de los requerimientos autorizados, pero proporcional a la complejidad efectiva del proyecto.

No se crearán documentos redundantes, procedimientos ceremoniales ni estructuras documentales propias de proyectos empresariales de mayor escala cuando no aporten utilidad concreta.

Se privilegiarán la precisión, trazabilidad, verificabilidad y reproducibilidad por sobre el volumen documental.

## 19. Condición de aceptación

La documentación forma parte de los criterios de aceptación de cada fase.

Una fase que requiera documentación, pruebas o evidencias no podrá declararse completamente finalizada mientras dichos elementos permanezcan pendientes.

Cuando una limitación del entorno impida completar alguna comprobación, deberá registrarse explícitamente y continuarse con las tareas restantes que no dependan de ella.

No se declarará cumplimiento total cuando existan comprobaciones esenciales pendientes.

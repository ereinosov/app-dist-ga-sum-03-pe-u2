# Bitácora — GA-SUM-03 / PE-U2 (grupo GLMR)

Cada integrante registra, el día que trabaje: fecha, quiénes estuvieron, qué se hizo y qué problemas se resolvieron.

## 7 de diciembre de 2026 · Kevin García

Avancé en la contenerización de Inspecciones y en la preparación de B1 con ayuda de Codex. Docker Desktop estaba detenido al empezar, así que primero lo iniciamos y comprobamos que el motor estaba en la versión 29.4.3.

Revisamos las cinco etiquetas de imagen y levantamos un entorno de prueba con Docker Compose. El Dockerfile principal compiló el JAR y lo ejecutó con el usuario `app` (UID 100). En ese entorno, el gateway devolvió `{"status":"UP"}` y Portainer respondió con la versión 2.33.5. La imagen multietapa y la configuración de Compose quedaron en `main` con los commits `f36038f` y `4207001`.

También hicimos un ensayo de B1 con el JAR de prueba, con tres repeticiones por variante. El CSV del ensayo quedó en la carpeta local de pruebas. Por separado, comprobamos que la versión actual del script añade un comentario distinto en cada construcción con caché y deja intacto el archivo Java original.

Me queda integrar el proyecto Spring y las configuraciones de Nginx del equipo. Cuando el sistema integrado esté funcionando, podremos hacer las corridas oficiales de B1.

## 7 de diciembre de 2026 · Eduardo Reinoso

Preparé la base común del repositorio con ayuda de Claude: estructura de carpetas, `.gitignore`, `BITACORA.md`, un `README.md` con encabezado y secciones por completar, `.env.example` y `docs/INTEGRACION.md`. INTEGRACION.md fija puertos, redes, volúmenes, variables de entorno, healthchecks, claims del JWT, formatos del contrato de FORM-TL-03, los casos del stub de Turnos y las columnas de los CSV de `data/`, para que cada bloque pueda desarrollarse sin esperar a los demás.

Al revisar el contrato vimos que un POST repetido con el mismo turno devuelve 409 desde la segunda solicitud. Si B3 repitiera el POST, el porcentaje de errores quedaría falseado, así que B2 y B3 se miden sobre el GET por id de una inspección creada antes con el turno 101. Ese límite (solo se mide lectura) se declarará en el Protocolo del informe.

## 8 de diciembre de 2026 · Eduardo Reinoso

Reuní el entorno de las cuatro máquinas. Bryan y Carlos usan Linux con Docker Engine; Kevin y yo usamos Windows 11 con Docker Desktop. En mi máquina Docker ve 4 CPU y 5,79 GiB de memoria, la más limitada del grupo, así que fijé en INTEGRACION.md los límites de memoria por contenedor tomándola de referencia: unos 3,2 GiB en total con 3 réplicas de Inspecciones. Son valores de partida y se ajustan si algún contenedor muere por falta de memoria.

Escribí `scripts/entorno.sh`, que registra el sistema operativo, el procesador, la RAM y los datos de Docker de cada máquina. Para leer el sistema en Windows usa `Get-CimInstance`. Lo ejecuté primero en PowerShell, donde `bash` abre WSL sin distribución instalada y falla, y después en Git Bash. El resultado quedó en `data/entorno_eduardo.txt`.

`git status` en mi copia marcaba archivos de Kevin como modificados sin cambios reales: solo cambiaban los saltos de línea, CRLF en mi copia y LF en el repo. Agregué `.gitattributes` con `* text=auto eol=lf`.

Escribí los objetivos y las hipótesis de B2 y B3 en `docs/secciones/b2-b3.tex` y las subí antes de medir. En B2 voy a provocar la caída del servicio con `docker kill`, porque `docker stop` no activa la política `unless-stopped`. Claude me sirvió de asistente durante el desarrollo para validar la sintaxis de los comandos y revisar la redacción en LaTeX.


## 9 de diciembre de 2026 · Bryan Lombeida

Revisé el contrato OpenAPI y los acuerdos de `INTEGRACION.md` para definir la estructura interna del microservicio MS-02 Inspecciones mediante una arquitectura por capas.

Preparé mi entorno de desarrollo en Omarchy (Arch Linux). Tenía Java 11 y no disponía de Maven, por lo que instalé OpenJDK 21.0.13.1 y Maven 3.10.0. También verifiqué el funcionamiento de Docker Engine y Docker Compose.

Generé el proyecto base mediante Spring Initializr con el paquete `com.rtv.inspecciones` y las dependencias Spring Web, Spring Data JPA, PostgreSQL Driver, Lombok, Validation y Actuator. Integré el proyecto en `src/inspecciones/`, conservando los archivos de Kevin.

El proyecto generado utilizaba Spring Boot 4.2.0, por lo que corregí el `pom.xml` para utilizar la versión 3.5.16 y adapté las dependencias y plugins. Configuré `application.properties` con las variables de entorno acordadas para PostgreSQL, el puerto del servicio, Actuator y el cliente HTTP de Turnos.

Ejecuté `mvn clean package -DskipTests` y obtuve `BUILD SUCCESS` en 7.046 segundos, generando un JAR ejecutable de 57 MB. Las pruebas quedaron pendientes hasta integrar PostgreSQL. Utilice ChatGPT como asistente para revisar las configuraciones, resolver incompatibilidades y comprender las decisiones técnicas, verificando los cambios mediante la compilación del proyecto en mi máquina.

## 9 de diciembre de 2026 · Eduardo Reinoso

Escribí `experimentos/b2/b2.sh` y `experimentos/b3/b3.sh`. B2 detiene la base de datos y mide la respuesta del API y el tiempo de recuperación; después mata el servicio con `docker kill` y mide el tiempo hasta que vuelve a estar saludable. B3 compara 1 y 3 réplicas con 500 solicitudes y 20 clientes usando `hey`, y guarda muestras de `docker stats`. Ambos guardan sus CSV con el nombre de la máquina en `data/`, para que mi corrida y la de referencia no se pisen.

En INTEGRACION.md agregué la columna `espera_respuesta_s` a los CSV de B2, necesaria para comprobar la espera de unos 30 s de la hipótesis H2.1, el nombre por máquina de los CSV de B2 y B3, y la fila del archivo de `docker stats`.

Aún no se han probado los scripts con el sistema real porque el servicio, el gateway y el stub todavía no corren juntos, pero esa prueba se realizará en cuanto estén levantados. Por ahora validé la lógica y el cálculo del p95, los rps y el porcentaje de errores con Docker, curl y hey simulados. Completé en el README los requisitos y las instrucciones de B2 y B3; B1 queda para Kevin. Claude me sirvió de asistente para revisar la sintaxis y el formato de los scripts.

## 9 de diciembre de 2026 · Bryan Lombeida

Implementé la entidad `Inspeccion`, el enumerado `EstadoInspeccion`, el repositorio JPA y el archivo `schema.sql`, estableciendo las restricciones de integridad, el estado inicial y el almacenamiento de la clave de idempotencia.

Configuré las variables de entorno locales y desplegué PostgreSQL 17.7 y el microservicio de Inspecciones mediante Docker Compose. Durante la implementación, corregí una importación incorrecta de `@NonNull` de Lombok y un error de sintaxis SQL que provocaba el reinicio continuo del contenedor.

Verifiqué la conexión con PostgreSQL, la estructura y las restricciones de la tabla `inspecciones`, el estado saludable de ambos contenedores y la respuesta `UP` de Actuator. Registré una captura como evidencia del despliegue parcial.

Implementé los tres DTO correspondientes a las operaciones REST y obtuve `BUILD SUCCESS` en 2.988 segundos. También desarrollé el stub de Turnos y Pagos mediante Nginx 1.27.5, verificando la comunicación entre contenedores y los códigos HTTP de los ocho casos de prueba.

Utilicé ChatGPT como un asistente de apoyo para comprender las anotaciones de JPA y Lombok, revisar la implementación y resolver errores, verificando los cambios mediante ejecuciones reales de Maven, Docker Compose y PostgreSQL en mi máquina.

## 9 de diciembre de 2026 · Carlos Manotoa

Bloque D: filtro JWT, gateway, contrato OpenAPI, colección de Postman, análisis de CSV e integración del informe.

En el primer ensayo, el servicio del equipo todavía no tenía `pom.xml` ni stub en `main`. Se verificaron por separado el filtro y Nginx con Spring Boot y Docker. Newman aprobó 33 comprobaciones en ese entorno de prueba.

Con el proyecto base de Bryan en `main`, el filtro pasó a `com.rtv.inspecciones.seguridad`. `mvn clean verify` pasó con PostgreSQL 17.7 y la imagen multietapa quedó saludable. En una red Docker de prueba, Nginx recibió los 401 y 403 del filtro para POST, GET y PATCH. Las solicitudes autorizadas llegaron a Spring, que devolvió 404 porque faltaban los controladores. El analizador se ajustó a los CSV por máquina y se verificó con datos sintéticos fuera del repositorio.

## 10 de diciembre de 2026 · Carlos Manotoa

Probé el Compose del equipo con la persistencia y el stub de Bryan y los límites de memoria de Kevin. PostgreSQL, Inspecciones, el stub y Nginx quedaron saludables. Portainer respondió 200 y PostgreSQL creó la tabla `inspecciones`. Desde el contenedor de Inspecciones consulté los siete turnos definidos en el stub. Por el gateway, las tres rutas respondieron 401 sin token o con token vencido y 403 sin el permiso de la operación. Con los permisos correctos, Spring devolvió 404 mientras estaban pendientes los controladores.

Guardé en `evidencias/carlos/` las capturas de la ejecución de Compose y de la lista de contenedores de Portainer, con usuario, equipo y fecha visibles. Preparé el entorno local de Postman con el turno 102 y comprobé que sigue libre en la base local. También incluí en la tabla de aportes los enlaces a mis tres commits publicados.

Con los controladores de Bryan disponibles, actualicé la colección para firmar los JWT solamente dentro de la carpeta de solicitudes autenticadas. Ejecuté Newman contra el Compose local con el turno 102: completó 9 solicitudes y aprobó 33 aserciones. El reintento conservó el UUID y PostgreSQL registró una sola inspección del turno 102, en estado `EN_EJECUCION`. El turno 101 siguió libre para B2 y B3. Las dos solicitudes sin autenticación también pasaron en una ejecución independiente sin credenciales. Guardé la captura de Newman en `evidencias/carlos/`.


## 10 de diciembre de 2026 · Bryan Lombeida

Configuré el cliente HTTP mediante `RestClient` y `@ConfigurationProperties`, utilizando los tiempos de espera de conexión de 1000 ms y de lectura de 2000 ms establecidos en `INTEGRACION.md`. Implementé `TurnosClient` y una excepción personalizada para gestionar respuestas inválidas, servicios no disponibles y tiempos de espera agotados.

Implementé la lógica de negocio en `InspeccionService` para crear, consultar y actualizar inspecciones, incorporando las validaciones de Turnos y Pagos, el control de idempotencia y las transiciones de estado. Utilicé las restricciones de unicidad de PostgreSQL y el bloqueo pesimista con transacciones para controlar operaciones concurrentes entre réplicas.

Durante la implementación, corregí una declaración duplicada de variables y ajusté la comprobación de idempotencia para contemplar posibles creaciones concurrentes.

Ejecuté `mvn clean compile` y obtuve `BUILD SUCCESS` en 3.322 segundos, compilando 13 archivos Java. Reconstruí la imagen Docker en 11.3 segundos y verifiqué el arranque de Spring Boot en 5.329 segundos, la conexión con PostgreSQL y el estado saludable de los tres contenedores. Las pruebas funcionales quedaron pendientes hasta implementar los controladores REST.

Utilicé ChatGPT como un asistente de apoyo para comprender la comunicación HTTP, el manejo de excepciones, las transacciones y los mecanismos de concurrencia, verificando la compilación y el arranque del microservicio mediante Maven y Docker Compose en mi máquina.

## 10 de diciembre de 2026 · Bryan Lombeida

Implementé `InspeccionController` con las operaciones POST, GET y PATCH, respetando las rutas y los códigos HTTP del contrato OpenAPI. Incorporé las validaciones de solicitudes, UUID y claves de idempotencia, además de `ErrorResponse` y `GlobalExceptionHandler` para gestionar los errores y la trazabilidad mediante `X-Request-Id`.

Ejecuté la compilación del proyecto y obtuve `BUILD SUCCESS` en 6.054 segundos, compilando 18 archivos Java. Desplegué el sistema completo mediante Docker Compose, integrando el Gateway y la seguridad JWT desarrollados por Carlos. Configuré Portainer y registré las evidencias del despliegue.

Durante las pruebas identifiqué un error en el script de pre-solicitud de Postman relacionado con el acceso a `pm.request.auth.type`. Resolví el problema en una copia local de la colección, conservando las pruebas originales y sin modificar el archivo versionado.

Ejecuté nueve solicitudes en Postman con 33 aserciones aprobadas y 37 comprobaciones HTTP complementarias, obteniendo un total de 46 pruebas aprobadas y ninguna fallida. Verifiqué las operaciones REST, la idempotencia, las reglas de negocio, las validaciones, las transiciones de estado y las respuestas de seguridad JWT. Registré nueve capturas adicionales como evidencia.

Comprobé en PostgreSQL la persistencia de las inspecciones, la ausencia de duplicados y que las solicitudes rechazadas no generaron registros. El turno 102 quedó en estado FINALIZADA, el 103 en INICIADA y el 101 quedó disponible para los experimentos B2 y B3.

Utilicé ChatGPT como un asistente de apoyo para comprender e implementar la capa REST y el manejo de excepciones, revisar las pruebas funcionales.

## 10 de diciembre de 2026 · Eduardo Reinoso

Redacté `docs/secciones/protocolo.tex` detallando el protocolo de B2 y B3: versiones, límites de memoria del despliegue, especificaciones tanto de la máquina de referencia (Bryan) como de la mía, y la carga de trabajo. Justifiqué por qué se mide únicamente el GET de la inspección base —reenviar el POST con la misma clave no escribe nada nuevo y con otra clave el turno ya está autorizado—, además de fijar los topes de espera de B2 y las fórmulas de latencia media, p95, solicitudes por segundo y porcentaje de errores de B3. Tras pasar el borrador por Claude para revisar coherencia, noté que `b3.sh` ejecuta siempre primero la prueba de 1 réplica y luego la de 3, por lo que añadí una nota advirtiendo que la variación térmica del equipo puede sesgar los resultados entre ambas corridas.

Avancé con `docs/secciones/conceptos.tex` analizando qué propiedades cumple realmente nuestro despliegue: se cubren las transparencias de acceso, ubicación, replicación y concurrencia, pero la de fallos queda a medias porque el cliente recibe error durante el reinicio del contenedor, y no existe migración ni reubicación al correr todo en un mismo host. En cuanto a disponibilidad, señalé que el gateway y la base de datos son puntos únicos de fallo que tres réplicas del servicio no mitigan, algo que B2 y B3 no miden de forma directa. Verifiqué en el código fuente que el servicio no mantiene estado de sesión ni caché local, condición que permite balancear peticiones entre réplicas sin pérdida de contexto.

Incorporé tres referencias en `docs/referencias.bib`: Al-Ratrout (recuperación de contenedores y PostgreSQL), Šarić et al. (tiempos de escalado de 1 a 10 réplicas) y Pakrijauskas y Mažeika (failover transparente). Contrasté autores, títulos, revista, volumen, número, fecha y DOI directamente en las páginas de las editoriales, así como los datos citados en el texto, incluida la tabla 6 de Šarić. Utilicé Claude como apoyo para contrastar términos de búsqueda bibliográfica y pulir la redacción de los párrafos.

Actualicé el README con los requisitos de Python y LaTeX, los pasos para regenerar las tablas mediante `analysis/analizar.py` y los comandos de compilación del informe. Quedan pendientes la ejecución de los scripts sobre el sistema integrado y mis propias corridas de B2 y B3.

## 11 de diciembre de 2026 · Bryan Lombeida

Registré las características de mi máquina como entorno de referencia, regeneré el secreto JWT local y verifiqué el funcionamiento de los servicios y el acceso autenticado.

Ejecuté el experimento B2, completando las cinco repeticiones correspondientes a la caída de PostgreSQL. Todas devolvieron HTTP 500 y estado unhealthy, con tiempos de recuperación entre 6,1 y 9,9 segundos según el cronómetro del script. Durante la primera caída de Inspecciones, el contenedor no se reinició automáticamente dentro de los 180 segundos establecidos, por lo que conservé los resultados parciales y restauré manualmente el servicio después de la medición.

Completé las seis mediciones de carga de B3, con 3000 solicitudes y un 0 % de errores. Obtuve medianas de 2449,8 RPS con una réplica y 718,5 RPS con tres réplicas. Identifiqué inconsistencias en la correspondencia entre las configuraciones de escala y las muestras de Docker Stats.

Registré diez capturas de evidencias experimentales y conservé los resultados originales sin modificar las hipótesis ni los scripts oficiales. Utilicé ChatGPT Sol 6.2 como apoyo interpretar a fondo las mediciones, comprobar los datos y calcular los estadísticos.

B1 quedó pendiente de los archivos oficiales de Kevin. La finalización de B2 y la validación de las muestras de recursos de B3 requieren coordinación con Eduardo.

## 11 de diciembre de 2026 · Eduardo Reinoso

Revisé los resultados que subió Bryan de la máquina de referencia. En B3, calculé la duración de cada medición a partir de sus propios rps: con 500 solicitudes, cada una duró entre 0,14 y 0,96 segundos. La latencia media de una réplica bajó de 10,1 a 7,6 y a 5,3 ms entre repeticiones, lo que indica que se estaba midiendo el arranque en frío de la JVM y no el servicio en régimen. Por eso el 0,293× de la corrida no se puede atribuir al escalado. El archivo de `docker stats` mostró además réplicas de una configuración bajo la etiqueta de la otra: mi función de muestreo seguía escribiendo después de cambiar el número de réplicas.

En B2, las cinco caídas de PostgreSQL cumplieron lo previsto para el código y el estado (500 `ERROR_INTERNO` y `unhealthy`), pero el GET falló en 7 a 22 ms y no a los 30 s de H2.1. Con `docker kill`, `inspecciones` quedó en `exited (137)` sin reiniciarse, de modo que H2.3 queda refutada y se reporta así.

Corregí `b3.sh` (20.000 solicitudes con 2.000 de calentamiento, orden que alterna entre repeticiones, muestreo repetido de `docker stats` con el número de réplicas vistas y espera a que termine antes de escalar) y `b2.sh` (la fase de servicio termina el proceso con `docker exec ... kill 1` y, si no se reinicia, lo arranca a mano para no abortar). Escribí dos hipótesis nuevas, H2.3b y H3.3, antes de repetir las mediciones, y dejé H2.1 a H3.2 sin cambios. Actualicé el protocolo, el texto de conceptos, `INTEGRACION.md` y el README, y completé el entorno de referencia con los datos de `entorno_bryan.txt`.

Probé los scripts en mi máquina (Windows 11, Docker Desktop) con corridas cortas que no se versionan. `kill 1` sí reinicia el servicio: a los 25 s `inspecciones` estaba `healthy` con 24 s de actividad. Esas pruebas encontraron dos errores míos. En B3, la versión de `hey` para Windows escribe la columna `offset` con valores negativos, así que el rps salía como 3,2 y en otra repetición `awk` dividía por cero; ahora la duración se calcula como el último fin menos el primer inicio. En B2, el GET posterior a `kill 1` devolvió 200 porque el comando retorna antes de que la JVM termine; ahora el script consulta cada 0,2 s hasta la primera respuesta distinta de 200. Con eso, la fase de base de datos dio 503 tras 30 s (en la máquina de Bryan fue 500 en milisegundos) y la de servicio dio 502 en el gateway. Me apoyé en Claude para revisar las salidas de los CSV, contrastar la causa de esos errores y pulir la redacción de los cambios.

Con los scripts corregidos hice mis corridas oficiales en mi máquina: cinco repeticiones de cada fase de B2 y tres por configuración en B3, con 20.000 solicitudes. En B2, la base detenida dio 503 `SERVICIO_NO_DISPONIBLE` tras 30,0 a 30,4 s en las cinco, y el primer 200 llegó entre 7,9 y 10,8 s después de arrancarla, por lo que H2.2 (10 s o menos en cada una) se cumple solo en dos de cinco. Tras `kill 1`, el servicio volvió a estar saludable en 23,6 a 24,5 s (mediana 23,8 s), dentro de lo previsto en H2.3b. En B3, la mediana fue de 466,4 rps con una réplica y 371,6 con tres (razón 0,80), con 0 % de errores. Quedan guardados `b2_recuperacion_eduardo.csv`, `b3_carga_eduardo.csv` y `b3_docker_stats_eduardo.csv`, más siete capturas en `evidencias/eduardo/` (compose, Portainer, tres de Postman con 33 pruebas aprobadas, B2 y B3).

Quedan pendientes `SHA256SUMS` cuando estén todos los CSV y que Bryan repita las suyas con los scripts nuevos.

## 11 de diciembre de 2026 · Kevin García

Completé B1 en mi equipo con el microservicio del grupo. Hice tres
repeticiones por variante y guardé el CSV original y los datos del
entorno. La mediana del tamaño bajó de 403,61 a 118,18 MiB con la
imagen multietapa.

Docker Desktop no respondía al inicio. Después de iniciarlo, levanté
PostgreSQL y el stub para medir. Al terminar B1, levanté el resto del
despliegue y comprobé que el gateway y Portainer respondían. Quedó
pendiente la corrida de referencia de Bryan.

## 11 de diciembre de 2026 · Bryan Lombeida

En B2 completé las diez mediciones. PostgreSQL recuperó el acceso en diez segundos o menos en los cinco intentos, según el cronómetro del script, mientras que Inspecciones logró cinco reinicios automáticos con una mediana de recuperación de 11,5 segundos. En B3 obtuve un factor de rendimiento de 2,090 al comparar los RPS medianos de una y tres réplicas, observando errores en dos mediciones con una réplica. En B1 comprobé una reducción del 63,71 % en el tamaño mediano de la imagen multietapa.

Conservé los CSV originales y sus respaldos, registré nuevas evidencias experimentales, corregí la nomenclatura de las capturas de Postman y Portainer y sustituí una evidencia que exponía el secreto JWT anterior. Utilicé OpenCode como apoyo para ejecutar los experimentos, verificar la integridad de los datos y calcular los estadísticos. Finalmente, dejé el sistema saludable con una réplica de Inspecciones y los registros de PostgreSQL intactos. Utilicé ChatGPT Sol 6.2 como apoyo interpretar a fondo las mediciones, comprobar los datos y calcular los estadísticos.

## 12 de diciembre de 2026 · Bryan Lombeida
Elaboré la documentación individual del microservicio MS-02 Inspecciones, describiendo su arquitectura interna, persistencia, comunicación con Turnos y Pagos, idempotencia, control de concurrencia, reglas de negocio y manejo de excepciones. Incorporé una tabla de correspondencia entre las operaciones REST implementadas y el contrato OpenAPI.

Preparé dos referencias bibliográficas relacionadas con las decisiones técnicas, mi declaración individual de uso de inteligencia artificial y la tabla de aportes con los enlaces a los commits publicados.

Utilicé ChatGPT con el modelo Sol 6.2 como apoyo para ordenar ideas y comprobar la documentación mediante la compilación de una copia temporal del informe LaTeX.

## 12 de diciembre de 2026 · Eduardo Reinoso

Revisé los CSV definitivos que subió Bryan y el B1 de Kevin, ejecuté `analysis/analizar.py` para generar las tablas de resultados y compilé el informe completo. En B2, Bryan obtuvo cuatro respuestas 500 en menos de 0,1 s y un 503 tras 30 s con la base detenida, frente a cinco 503 tras unos 30 s en mi equipo; con `kill 1`, el servicio volvió a estar saludable a los 11,5 s de mediana en su máquina y a los 23,8 s en la mía. En B3, la razón fue de 2,09 en su equipo y de 0,80 en el mío. Al revisar sus corridas vi que la mediana de una réplica (1279,9 rps) es de una corrida con 72,95 % de errores, y que `hey` cuenta como solicitud también las respuestas con error, así que esa razón no es comparable. Frente a su única corrida con una réplica sin errores, las razones van de 0,85 a 1,68.

Reescribí `docs/secciones/discusion.tex` con una columna por máquina y el veredicto de las siete hipótesis. Ninguna se cumplió en las dos máquinas: H2.3b, H3.1 y H3.2 solo en la mía, H2.2 solo en la de Bryan. Detecté que, en las dos máquinas, la medición con tres réplicas posterior a un escalado fue menor que la hecha con las tres ya activas. Dejé como pendiente de una próxima corrida el código de estado de cada respuesta y el estado del pool al caer la base, porque no se registraron. Redacté `docs/secciones/conclusiones.tex` con cifras de B1, B2 y B3, generé `data/SHA256SUMS` sobre los 14 archivos de `data/` y comprobé que `sha256sum -c` pasa.

Al compilar encontré tres problemas fuera de mis archivos: `referencias-bryan.bib` no está cargado en `main.tex`, las declaraciones y aportes de Bryan no se incluyen, y el B1 de Kevin deja de aparecer cuando existe `analysis/resultados/b1.tex`. Preparé mi declaración de IA y mi fila de la tabla de aportes en archivos aparte. Usé Claude como apoyo para verificar los cálculos de medianas, contrastar el texto con los CSV y pulir la redacción. Quedan el enlace del video en el README y el cierre de `main.tex`.


## 12 de diciembre de 2026 · Kevin García

Comparé mi corrida de B1 con la de referencia de Bryan. La imagen multietapa redujo la mediana del tamaño un 70,7 % en mi equipo y un 63,7 % en el suyo. Los tiempos de construcción bajaron en ambos equipos y el tiempo hasta el estado saludable cambió poco. Dejé la comparación en el informe y aclaré en el README de B1 qué CSV corresponde a cada corrida.

Preparé el diagrama del despliegue en draw.io y subí el archivo editable y el PDF. También guardé en `evidencias/kevin/` las capturas de Docker Compose, B1 y la ejecución de la colección de Postman. La ejecuté con Newman contra mi despliegue local y pasaron las 33 comprobaciones de las 9 solicitudes.

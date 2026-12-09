# Bitácora — GA-SUM-03 / PE-U2 (grupo GLMR)

Cada integrante registra, el día que trabaje: fecha, quiénes estuvieron, qué se hizo y qué problemas se resolvieron.

| Fecha | Integrantes presentes | Realizado | Problemas y cómo se resolvieron |
|-------|-----------------------|-----------|----------------------------------|
|       |                       |           |                                  |
| 7 de diciembre de 2026 | Kevin García | Contenerización de Inspecciones y ensayo local de B1. | Docker Desktop estaba detenido. Se inició y se verificó el motor 29.4.3. |
| 7 de diciembre de 2026 | Eduardo Reinoso | Estructura inicial del repositorio, README, docs/INTEGRACION.md, .env.example y reparto de bloques del grupo. | Un POST repetido con el mismo turno devuelve 409 desde la segunda solicitud y falsearía el porcentaje de errores de B3; se decidió medir B2 y B3 sobre el GET por id. |
| 8 de diciembre de 2026 | Eduardo Reinoso | Datos de entorno de las cuatro máquinas, límites de memoria en INTEGRACION.md, .gitattributes, script de entorno y objetivos e hipótesis de B2 y B3. | El `bash` de PowerShell abre WSL sin distribución instalada; se ejecutó el script en Git Bash. Archivos de Kevin aparecían como modificados solo por los saltos de línea (CRLF contra LF); se agregó `.gitattributes`. |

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

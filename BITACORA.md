# Bitácora — GA-SUM-03 / PE-U2 (grupo GLMR)

Cada integrante registra, el día que trabaje: fecha, quiénes estuvieron, qué se hizo y qué problemas se resolvieron.

| Fecha | Integrantes presentes | Realizado | Problemas y cómo se resolvieron |
|-------|-----------------------|-----------|----------------------------------|
|       |                       |           |                                  |
| 7 de diciembre de 2026 | Kevin García | Contenerización de Inspecciones y ensayo local de B1. | Docker Desktop estaba detenido. Se inició y se verificó el motor 29.4.3. |
| 7 de diciembre de 2026 | Eduardo Reinoso | Estructura inicial del repositorio, README, docs/INTEGRACION.md, .env.example y reparto de bloques del grupo. | Un POST repetido con el mismo turno devuelve 409 desde la segunda solicitud y falsearía el porcentaje de errores de B3; se decidió medir B2 y B3 sobre el GET por id. |

## 7 de diciembre de 2026 · Kevin García

Avancé en la contenerización de Inspecciones y en la preparación de B1 con ayuda de Codex. Docker Desktop estaba detenido al empezar, así que primero lo iniciamos y comprobamos que el motor estaba en la versión 29.4.3.

Revisamos las cinco etiquetas de imagen y levantamos un entorno de prueba con Docker Compose. El Dockerfile principal compiló el JAR y lo ejecutó con el usuario `app` (UID 100). En ese entorno, el gateway devolvió `{"status":"UP"}` y Portainer respondió con la versión 2.33.5. La imagen multietapa y la configuración de Compose quedaron en `main` con los commits `f36038f` y `4207001`.

También hicimos un ensayo de B1 con el JAR de prueba, con tres repeticiones por variante. El CSV del ensayo quedó en la carpeta local de pruebas. Por separado, comprobamos que la versión actual del script añade un comentario distinto en cada construcción con caché y deja intacto el archivo Java original.

Me queda integrar el proyecto Spring y las configuraciones de Nginx del equipo. Cuando el sistema integrado esté funcionando, podremos hacer las corridas oficiales de B1.

## 7 de diciembre de 2026 · Eduardo Reinoso

Preparé la base común del repositorio con ayuda de Claude: estructura de carpetas, `.gitignore`, `BITACORA.md`, un `README.md` con encabezado y secciones por completar, `.env.example` y `docs/INTEGRACION.md`. INTEGRACION.md fija puertos, redes, volúmenes, variables de entorno, healthchecks, claims del JWT, formatos del contrato de FORM-TL-03, los casos del stub de Turnos y las columnas de los CSV de `data/`, para que cada bloque pueda desarrollarse sin esperar a los demás.

Al revisar el contrato vimos que un POST repetido con el mismo turno devuelve 409 desde la segunda solicitud. Si B3 repitiera el POST, el porcentaje de errores quedaría falseado, así que B2 y B3 se miden sobre el GET por id de una inspección creada antes con el turno 101. Ese límite (solo se mide lectura) se declarará en el Protocolo del informe.

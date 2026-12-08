# Bitácora — GA-SUM-03 / PE-U2 (grupo GLMR)

Cada integrante registra, el día que trabaje: fecha, quiénes estuvieron, qué se hizo y qué problemas se resolvieron.

| Fecha | Integrantes presentes | Realizado | Problemas y cómo se resolvieron |
|-------|-----------------------|-----------|----------------------------------|
|       |                       |           |                                  |
| 7 de diciembre de 2026 | Kevin García | Contenerización de Inspecciones y ensayo local de B1. | Docker Desktop estaba detenido. Se inició y se verificó el motor 29.4.3. |

## 7 de diciembre de 2026 · Kevin García

Avancé en la contenerización de Inspecciones y en la preparación de B1 con ayuda de Codex. Docker Desktop estaba detenido al empezar, así que primero lo iniciamos y comprobamos que el motor estaba en la versión 29.4.3.

Revisamos las cinco etiquetas de imagen y levantamos un entorno de prueba con Docker Compose. El Dockerfile principal compiló el JAR y lo ejecutó con el usuario `app` (UID 100). En ese entorno, el gateway devolvió `{"status":"UP"}` y Portainer respondió con la versión 2.33.5. La imagen multietapa y la configuración de Compose quedaron en `main` con los commits `f36038f` y `4207001`.

También hicimos un ensayo de B1 con el JAR de prueba, con tres repeticiones por variante. El CSV del ensayo quedó en la carpeta local de pruebas. Por separado, comprobamos que la versión actual del script añade un comentario distinto en cada construcción con caché y deja intacto el archivo Java original.

Me queda integrar el proyecto Spring y las configuraciones de Nginx del equipo. Cuando el sistema integrado esté funcionando, podremos hacer las corridas oficiales de B1.

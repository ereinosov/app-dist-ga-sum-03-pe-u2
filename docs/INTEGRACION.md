# Acuerdos de integración — GA-SUM-03 / PE-U2

Parámetros comunes del sistema: puertos, redes, variables de entorno, formatos de datos y casos de prueba. El contrato de la API es `docs/api/openapi.yaml`; si algo de aquí lo contradice, prevalece el contrato.

## 1. Servicios, puertos y redes

| Servicio (compose) | Imagen | Puerto interno | Publicado en el anfitrión | Redes |
|--------------------|--------|----------------|---------------------------|-------|
| gateway | nginx 1.27-alpine | 8080 | `${GATEWAY_PORT}` = 8080 | entrada, servicios |
| inspecciones | build de `src/inspecciones` | 8082 | ninguno | servicios, datos |
| turnos-stub | nginx 1.27-alpine | 8081 | ninguno | servicios |
| db-inspecciones | postgres 17-alpine | 5432 | ninguno | datos |
| portainer | portainer/portainer-ce | 9000 | `${PORTAINER_PORT}` = 9000 | entrada |

- Redes: `entrada` (lo que ve el anfitrión), `servicios` (gateway, inspecciones, turnos-stub) y `datos` (inspecciones y su base; `internal: true`).
- Volúmenes: `pgdata-inspecciones` (datos de PostgreSQL) y `portainer-data`.
- Construcción: contexto `./src/inspecciones`, con `Dockerfile`, `Dockerfile.single` y `.dockerignore` en esa carpeta; `docker-compose.yml` en la raíz.
- El servicio `inspecciones` no lleva `container_name` ni `ports`, para poder escalarlo con `docker compose up --scale inspecciones=3`.
- Los tags exactos (con versión de parche) los fija Kevin en el compose y los anota en la columna Imagen de esta tabla. La versión de Spring Boot utilizada por el microservicio Inspecciones es 3.5.16, con Java 21, configurada en `src/inspecciones/pom.xml`. El paquete base del microservicio es `com.rtv.inspecciones`.
- Límites de memoria por contenedor (`mem_limit` en el compose), iguales en todas las máquinas para que las mediciones sean comparables: `inspecciones` 768 MiB por réplica, `db-inspecciones` 512 MiB, `gateway` 128 MiB, `turnos-stub` 64 MiB y `portainer` 256 MiB. Con 3 réplicas suman unos 3,2 GiB, que caben en los 5,79 GiB que Docker Desktop asigna en la máquina más limitada del grupo. Kevin los aplica en el compose; si un contenedor muere por falta de memoria (`OOMKilled`), se sube su límite, se actualiza esta línea y se avisa al grupo.
- El heap de la JVM de `inspecciones` se deja en el valor por defecto (25 % del límite del contenedor). Si Bryan observa `OutOfMemoryError`, ajusta `-XX:MaxRAMPercentage` en `JAVA_TOOL_OPTIONS` y lo anota aquí.

## 2. Gateway (Nginx)

- Escucha en 8080 y reenvía `/api/v1/inspecciones` (misma ruta) a `http://inspecciones:8082`. Pasa la cabecera `Authorization` sin tocarla.
- Agrega `X-Request-Id` con `$request_id` si la solicitud no lo trae. El servicio lo devuelve en `idSolicitud` del esquema Error; si falta, genera un UUID.
- Para repartir entre réplicas: `resolver 127.0.0.11 valid=5s;` y `proxy_pass` con una variable (`set $destino http://inspecciones:8082;`), de modo que Nginx vuelva a resolver el nombre al escalar.
- Ruta de salud propia: `GET /gateway-health` responde 200 sin token.
- Sin `limit_req` ni `limit_conn` para no sesgar B3. Si Kevin agrega alguno, va con valores numéricos exactos y se avisa al grupo.

## 3. Variables de entorno

Los nombres y valores de ejemplo están en `.env.example` (raíz). Reglas:
- El compose y Spring leen todo de `.env`; no hay secretos en el código, el Dockerfile ni el compose.
- Spring toma la conexión a la base de `DB_HOST`, `DB_PORT`, `POSTGRES_DB`, `POSTGRES_USER` y `POSTGRES_PASSWORD`; Bryan arma la URL JDBC con ellas.
- Si alguien necesita una variable nueva, la agrega a `.env.example` y a esta sección en el mismo commit.

## 4. Salud y arranque

| Contenedor | Comprobación | interval | timeout | retries | start_period |
|------------|--------------|----------|---------|---------|--------------|
| db-inspecciones | `pg_isready -U $POSTGRES_USER -d $POSTGRES_DB` | 5s | 3s | 10 | 10s |
| inspecciones | GET `http://localhost:8082/actuator/health` con `wget`, debe contener `UP` | 10s | 3s | 5 | 40s |
| turnos-stub | GET `http://localhost:8081/turnos/101/estado` con `wget` | 5s | 3s | 5 | 5s |

- `/actuator/health` es público (sin token) y es el único endpoint de Actuator expuesto.
- `inspecciones` depende de `db-inspecciones` y `turnos-stub` con `condition: service_healthy`; `gateway` depende de `inspecciones`.
- Política de reinicio de todos los servicios: `restart: unless-stopped`.
- La imagen final del servicio debe traer `wget` (viene con Alpine/BusyBox) o el healthcheck se cambia por uno equivalente que Kevin documente.

## 5. Seguridad (JWT)

- Algoritmo HS256 con `JWT_SECRET`; cabecera `Authorization: Bearer <token>`.
- Claims: `sub` (usuario), `iss` (debe ser igual a `JWT_ISSUER`), `iat`, `exp` y `permisos` (arreglo de textos).
- Permisos por operación (el contrato no define roles, solo permiso por operación): `inspecciones:crear` (POST), `inspecciones:consultar` (GET) y `inspecciones:actualizar` (PATCH).
- Sin token, token mal firmado, vencido o con `iss` distinto → 401, `codigo` = `CREDENCIAL_INVALIDA`, cabecera `WWW-Authenticate: Bearer`.
- Token válido sin el permiso de la operación → 403, `codigo` = `PERMISO_INSUFICIENTE`.
- No hay endpoint de login. Carlos entrega en Postman un script de pre-solicitud que firma tres tokens de prueba con el secreto del entorno: completo, sin permisos (para probar el 403) y vencido.
- Públicos (sin token): `/actuator/health` en el servicio y `/gateway-health` en el gateway.

## 6. Formatos del contrato que el código debe respetar

- `turnoId`: entero int64, mínimo 1. `inspeccionId` y `autorizacionId`: UUID. `estado`: `INICIADA` al crear; PATCH acepta `EN_EJECUCION` y `FINALIZADA`.
- Transiciones: INICIADA → EN_EJECUCION → FINALIZADA. Cualquier otra (incluida repetir el estado actual) → 409 `TRANSICION_INVALIDA` sin modificar la inspección.
- `Idempotency-Key`: obligatorio en POST; texto de 1 a 128 caracteres con `^[A-Za-z0-9._-]+$`. Misma clave con el mismo cuerpo repite la respuesta original (200); misma clave con otro cuerpo → 409 `CLAVE_REUTILIZADA`.
- Esquema Error: `codigo` y `mensaje` obligatorios; `idSolicitud` y `detalles[{campo, motivo}]` opcionales.
- Códigos por caso: 400 `SOLICITUD_INVALIDA`; 401 `CREDENCIAL_INVALIDA`; 403 `PERMISO_INSUFICIENTE`; 404 `TURNO_INEXISTENTE` (POST) o `INSPECCION_INEXISTENTE` (GET y PATCH); 409 `PAGO_NO_CONFIRMADO`, `TURNO_NO_HABILITADO`, `TURNO_YA_AUTORIZADO`, `CLAVE_REUTILIZADA` o `TRANSICION_INVALIDA`; 500 `ERROR_INTERNO`; 502 `RESPUESTA_TURNOS_INVALIDA`; 503 sin código fijo en el contrato (Bryan usa `SERVICIO_NO_DISPONIBLE` y lo anota en el informe); 504 `TURNOS_TIEMPO_AGOTADO`.

## 7. Stub de Turnos y Pagos (`nginx/stub-turnos.conf`)

Escucha en 8081. El servicio hace `GET /turnos/{turnoId}/estado` con timeout de conexión de 1000 ms y de lectura de 2000 ms (variables `TURNOS_*`). Respuesta JSON de los casos válidos:
`{"turnoId":101,"pagoConfirmado":true,"habilitado":true,"yaAutorizado":false,"autorizacionId":"<uuid>"}`

| turnoId | Respuesta del stub | Resultado esperado en el POST |
|---------|--------------------|-------------------------------|
| 101 | 200, todo válido, autorizacionId d747ef3b-ef2d-4c55-8b87-f4a91ac01234 | 201 |
| 102 | 200, todo válido, autorizacionId 167c9144-29fc-41e1-80d3-f2dfee962e56 | 201 |
| 103 | 200, todo válido, autorizacionId 66b23a79-ef8f-4b8e-b145-e624c0d8dc59 | 201 |
| 201 | 200, `pagoConfirmado` false | 409 `PAGO_NO_CONFIRMADO` |
| 202 | 200, `habilitado` false | 409 `TURNO_NO_HABILITADO` |
| 203 | 200, `yaAutorizado` true | 409 `TURNO_YA_AUTORIZADO` |
| 301 | 200 con cuerpo que no es JSON | 502 `RESPUESTA_TURNOS_INVALIDA` |
| cualquier otro | 404 | 404 `TURNO_INEXISTENTE` |
| stub detenido | sin conexión | 503 |

- El stub no simula demora (Nginx no la ofrece sin módulos extra), así que 504 no tiene caso de prueba con el stub; Bryan igual implementa el timeout de 2000 ms.
- Los valores de `autorizacionId` son de prueba.

## 8. Qué se mide en B2 y B3

- B2 y B3 se aplican sobre `GET /api/v1/inspecciones/{inspeccionId}` de una inspección creada antes con el turno 101: es una lectura y no cambia el estado entre repeticiones. Un POST repetido con el mismo turno devolvería 409 desde la segunda solicitud, y eso falsearía el porcentaje de errores de B3. Esta decisión y su límite (solo se mide lectura) se escriben en el Protocolo experimental del informe.
- La carga de B3 usa un token completo vigente (válido por más tiempo que la corrida).
- Los scripts de B2 y B3 crean la inspección base con `POST /api/v1/inspecciones`, cuerpo `{"turnoId":101}` y `Idempotency-Key: b2-b3-inspeccion-base`. Repetir esa solicitud devuelve la misma inspección (200), por lo que el servicio debe responder así a una clave repetida con el mismo cuerpo. Los scripts leen el `inspeccionId` de la respuesta; si el campo se llama distinto, se avisa a Eduardo.

## 9. CSV en `data/` (separador coma, encabezado en la primera fila, fecha en ISO 8601)

| Archivo | Columnas |
|---------|----------|
| `b1_build.csv` | variante (una_etapa o multi_etapa), repeticion, tamano_bytes, build_sin_cache_s, build_con_cache_s, arranque_saludable_s, fecha_hora |
| `b2_recuperacion_<nombre>.csv` | repeticion, fase (bd_detenida o servicio_detenido), codigo_http, codigo_error, estado_salud, tiempo_recuperacion_s, fecha_hora, espera_respuesta_s |
| `b3_carga_<nombre>.csv` | replicas, repeticion, solicitudes, clientes, latencia_media_ms, p95_ms, rps, errores_pct, fecha_hora |
| `b3_docker_stats_<nombre>.csv` | replicas, repeticion, replicas_vistas, contenedor, cpu_pct, memoria_uso, fecha_hora (muestras de `docker stats` durante la carga de B3) |
| `entorno_<nombre>.txt` | salida del script de `scripts/` con SO, procesador, RAM y versiones de Docker |

- En B2 y B3, `<nombre>` es el mismo de `entorno_<nombre>.txt` (bryan, carlos, kevin o eduardo): cada máquina escribe sus propios archivos y no se mezclan. La corrida de referencia es la de `bryan`.
- `espera_respuesta_s`: segundos que tarda en responder el GET hecho justo después de provocar la falla. `tiempo_recuperacion_s`: en `bd_detenida`, desde `docker compose start db-inspecciones` hasta el primer 200; en `servicio_detenido`, desde `docker exec ... kill 1` hasta que `inspecciones` está healthy otra vez (con `NA` si no ocurre en el tiempo límite).
- Los CSV son crudos: no se editan a mano. Después de cada corrida oficial se regenera `data/SHA256SUMS` (lo hace Eduardo).
- Las tablas y gráficos del informe salen de `analysis/` leyendo estos archivos.

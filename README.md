<div align="center">

# GA-SUM-03 / PE-U2

**Arquitectura, API y contenerización del sistema**

![UTEQ](https://img.shields.io/badge/UTEQ-Ingenier%C3%ADa%20de%20Software-1f6feb?style=flat-square)
![ISR-701](https://img.shields.io/badge/Aplicaciones%20Distribuidas-ISR--701-8957e5?style=flat-square)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)
![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat-square&logo=postgresql&logoColor=white)

</div>

---

Séptimo nivel, paralelo A, SPA 2026-2027. El grupo GLMR empaqueta en contenedores el microservicio de Inspecciones (MS-02) del sistema de Revisión Técnica Vehicular, lo despliega con Docker Compose detrás de un Gateway Nginx y mide con experimentos propios el efecto del multi-stage build, la recuperación ante fallos y el escalado horizontal.

**Integrantes**

- Kevin Leonel García Bazurto
- Bryan Humberto Lombeida Escaleras
- Carlos Alexander Manotoa Alava
- Eduardo David Reinoso Vélez

---

## Estructura

```
/src/inspecciones/    microservicio MS-02 Inspecciones (código, Dockerfile, .dockerignore)
/nginx/               Gateway y stub de Turnos y Pagos
/experimentos/        scripts y protocolo de B1, B2 y B3
/data/                CSV crudos y SHA256SUMS
/analysis/            script de tablas y gráficos
/scripts/             utilidades (datos del entorno)
/docs/                .tex, .bib, figuras y PDF compilado
/docs/api/            openapi.yaml y colección de Postman
/evidencias/          capturas de cada integrante
docker-compose.yml, .env.example, BITACORA.md
```

## Requisitos

- Docker con Compose v2 (se usa `docker compose`, no `docker-compose`). Las versiones de cada máquina del grupo están en `data/entorno_<nombre>.txt`.
- Un bash para los scripts de `experimentos/` y `scripts/`: en Windows, Git Bash (viene con Git for Windows; en PowerShell, `bash` abre WSL y falla); en Linux, el de la distribución. Los scripts usan `curl` y `awk`, que ya vienen con ambos.
- [hey](https://github.com/rakyll/hey) en el `PATH`, solo para B3.
- Un JWT completo en la variable `TOKEN`, con los permisos `inspecciones:crear` e `inspecciones:consultar`, firmado con el `JWT_SECRET` del `.env`. `bash scripts/token.sh` lo genera (ver «Cómo levantar el sistema»); la colección de Postman de `docs/api/` firma los suyos por su cuenta.
- Java 21 y Maven solo si se compila el servicio fuera de Docker; la imagen de `src/inspecciones/Dockerfile` ya los incluye. El servicio usa Spring Boot 3.5.16 (ver `pom.xml`) y PostgreSQL 17.

- Python 3 para `analysis/analizar.py`; usa solo la biblioteca estándar, no hay nada que instalar con `pip`.
- Una distribución de LaTeX con `pdflatex` y `biber` (TeX Live o MiKTeX). El informe usa `babel`, `biblatex` con estilo IEEE, `csquotes`, `pgfplots`, `booktabs`, `tabularx`, `xltabular` y `microtype`; MiKTeX instala los que falten al compilar.


## Cómo levantar el sistema

Los comandos son para bash (en Windows, Git Bash) y se ejecutan desde la raíz del repositorio.

1. Clonar y entrar:

   ```
   git clone https://github.com/ereinosov/app-dist-ga-sum-03-pe-u2.git
   cd app-dist-ga-sum-03-pe-u2
   ```

2. Crear el `.env` a partir de la plantilla. El `.env` no se sube al repositorio. Hay que cambiar `POSTGRES_PASSWORD` y poner en `JWT_SECRET` un secreto propio de al menos 32 caracteres; el resto de los valores sirve tal cual:

   ```
   cp .env.example .env
   ```

3. Construir y levantar los cinco contenedores (base de datos, stub de Turnos y Pagos, Inspecciones, gateway y Portainer). La primera vez descarga las imágenes y compila el servicio, y tardó unos 3 minutos en una de nuestras máquinas:

   ```
   docker compose up -d --build
   ```

4. Comprobar que todo está en pie. Inspecciones tarda cerca de 25 segundos en pasar a `healthy`; Portainer no tiene healthcheck y aparece solo como `Up`:

   ```
   docker compose ps
   curl http://localhost:8080/gateway-health
   ```

5. Generar un token y crear la inspección base, la misma que usan B2 y B3 (turno 101). Sin token, el gateway responde 401; con un token válido, la primera vez responde 201 y las siguientes, 200 con la misma inspección:

   ```
   export TOKEN=$(bash scripts/token.sh)
   curl -i -X POST http://localhost:8080/api/v1/inspecciones \
     -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
     -H "Idempotency-Key: b2-b3-inspeccion-base" -d '{"turnoId":101}'
   ```

   La colección de `docs/api/` prueba los tres endpoints, la idempotencia y los rechazos 401 y 403: se importa en Postman, se crea un entorno con `JWT_SECRET` y `JWT_ISSUER` iguales a los del `.env` y se ejecuta completa con Runner.

6. Portainer queda en `http://localhost:9000`. Pide crear el usuario administrador en los primeros 5 minutos desde que arranca; si la página muestra un aviso de tiempo agotado, se reinicia con `docker compose restart portainer`.

Para detener el sistema, `docker compose down`; con `-v` se borran también los volúmenes con los datos.

## Cómo repetir los experimentos

Todos los comandos se ejecutan desde la raíz del repositorio, en bash, con el sistema ya levantado (`docker compose up -d`). `<nombre>` identifica la máquina (por ejemplo `eduardo`) y debe coincidir con el de `data/entorno_<nombre>.txt`, que se genera antes con:

```
bash scripts/entorno.sh <nombre>
```

**B1, construcción multietapa.** Compara la imagen de una sola etapa con la multietapa: tamaño, tiempo de build sin caché y con caché, y tiempo de arranque hasta el primer healthcheck saludable. Antes de cronometrar hay que descargar las imágenes base y levantar `db-inspecciones` y `turnos-stub` (los pasos exactos están en `experimentos/b1/README.md`). Una corrida completa registra seis filas.

```
python experimentos/b1/medir.py data/b1_build_<nombre>.csv src/main/java/com/rtv/inspecciones/InspeccionesApplication.java
```

**B2, recuperación.** Detiene `db-inspecciones` y mide qué responde el API y cuánto tarda en recuperarse; después termina el proceso de `inspecciones` con `docker exec ... kill 1` (`docker kill` no activa el reinicio automático) y mide el tiempo hasta que vuelve a estar saludable. Hace 5 repeticiones por fase (`REPS=3` las cambia).

```
TOKEN=<jwt> bash experimentos/b2/b2.sh <nombre>
```

Salida: `data/b2_recuperacion_<nombre>.csv`.

**B3, escalado.** Levanta 1 y 3 réplicas de `inspecciones` (`docker compose up -d --scale inspecciones=N`) y lanza 20000 solicitudes (tras 2000 de calentamiento) con 20 clientes contra `GET /api/v1/inspecciones/{inspeccionId}`. Hace 3 repeticiones por configuración, alternando el orden 1→3 y 3→1, y deja el sistema con 1 réplica al terminar. `REPS`, `SOLICITUDES`, `CALENTAMIENTO` y `CLIENTES` cambian los valores.

```
TOKEN=<jwt> bash experimentos/b3/b3.sh <nombre>
```

Salida: `data/b3_carga_<nombre>.csv` y `data/b3_docker_stats_<nombre>.csv`.

Ambos scripts crean la inspección base con `POST /api/v1/inspecciones` (turno 101 y `Idempotency-Key: b2-b3-inspeccion-base`), así que repetirlos reutiliza la misma inspección. Las columnas de cada CSV están en la sección 9 de `docs/INTEGRACION.md`. Después de una corrida oficial se regeneran los checksums:

```
cd data && sha256sum *.csv *.txt > SHA256SUMS
```

## Cómo compilar el informe

Con los CSV oficiales ya en `data/`, desde la raíz del repositorio se generan las tablas y los gráficos de resultados. El script toma como referencia los archivos `*_bryan.csv` y como contraste los `*_eduardo.csv`, y escribe `analysis/resultados/b1.tex`, `b2.tex` y `b3.tex`:

```
python3 analysis/analizar.py
```

En Windows el comando es `python analysis/analizar.py`. Después se compila el informe desde `docs/`; el archivo principal es `main.tex`:

```
cd docs
pdflatex main.tex
biber main
pdflatex main.tex
pdflatex main.tex
```

El resultado es `docs/main.pdf`. Se ejecuta `pdflatex` dos veces después de `biber` para que las referencias y los enlaces internos queden resueltos. Si aún no existe un CSV, la sección correspondiente del informe muestra que sus resultados están pendientes.

## Video de demostración

Video de respaldo con los cuatro integrantes: demostración del sistema y del experimento B3. Está en YouTube como no listado: <https://youtu.be/6LZy9yKvQdQ>

## Fuentes de diseño

- **FORM-TL-03:** el contrato `docs/api/openapi.yaml` parte de las operaciones y los esquemas del taller, commit [e72f808](https://github.com/CarlosManotoa007/FORM-TL-03-Taller/blob/e72f80817517a58f6e7a6f6163eba5449c6530e5/docs/api/openapi.yaml); la colección de Postman es una adaptación de ese mismo taller.
- **PE-U1:** la forma de organizar `data/` (CSV crudos con `SHA256SUMS`), `analysis/` y `docs/`, y el protocolo experimental (corridas repetidas, calentamiento que se descarta, ficha de la máquina de cada integrante) se tomaron de [GA-SUM-02-PE-U1](https://github.com/yaser-uwu/GA-SUM-02-PE-U1).
- **TA-PFC-E2** ([NixonPiguave/TA-PFC-E2](https://github.com/NixonPiguave/TA-PFC-E2)): referencia de diseño de la topología. De ahí se tomaron los puertos (8080 el gateway, 8081 Turnos y 8082 Inspecciones), la separación en redes de entrada, servicios y datos, los healthchecks con `wget` a `/actuator/health` y PostgreSQL 17 con volumen. El código de GLMR es propio y no se copió.

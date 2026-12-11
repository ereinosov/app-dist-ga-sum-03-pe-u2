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
- Un JWT completo en la variable `TOKEN`, con los permisos `inspecciones:crear` e `inspecciones:consultar`, firmado con el `JWT_SECRET` del `.env`.
- Java 21 y Maven solo si se compila el servicio fuera de Docker; la imagen de `src/inspecciones/Dockerfile` ya los incluye. El servicio usa Spring Boot 3.5.16 (ver `pom.xml`) y PostgreSQL 17.

- Python 3 para `analysis/analizar.py`; usa solo la biblioteca estándar, no hay nada que instalar con `pip`.
- Una distribución de LaTeX con `pdflatex` y `biber` (TeX Live o MiKTeX). El informe usa `babel`, `biblatex` con estilo IEEE, `csquotes`, `pgfplots`, `booktabs`, `tabularx` y `microtype`; MiKTeX instala los que falten al compilar.

<!-- Falta: cómo se genera el JWT (colección de Postman de Carlos). -->

## Cómo levantar el sistema

<!-- Clonar, copiar .env.example a .env, docker compose up, verificación de salud. -->

## Cómo repetir los experimentos

Todos los comandos se ejecutan desde la raíz del repositorio, en bash, con el sistema ya levantado (`docker compose up -d`). `<nombre>` identifica la máquina (por ejemplo `eduardo`) y debe coincidir con el de `data/entorno_<nombre>.txt`, que se genera antes con:

```
bash scripts/entorno.sh <nombre>
```

<!-- B1: pendiente, lo documenta Kevin con su script. -->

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

<!-- Enlace. -->

## Fuentes de diseño

<!-- Una línea por fuente y qué se tomó: TA-PFC-E2, FORM-TL-03, PE-U1. -->

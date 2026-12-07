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

<!-- Versiones exactas: Docker Desktop, Docker Compose v2, Java 21, Maven, Postman, hey, LaTeX (compilador y paquetes). -->

## Cómo levantar el sistema

<!-- Clonar, copiar .env.example a .env, docker compose up, verificación de salud. -->

## Cómo repetir los experimentos

<!-- B1, B2 y B3: carpeta, comando, salida esperada. -->

## Cómo compilar el informe

<!-- Archivo principal en docs/, orden: pdflatex → biber → pdflatex → pdflatex. -->

## Video de demostración

<!-- Enlace. -->

## Fuentes de diseño

<!-- Una línea por fuente y qué se tomó: TA-PFC-E2, FORM-TL-03, PE-U1. -->

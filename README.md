# app-dist-ga-sum-03-pe-u2

GA-SUM-03 / PE-U2 — Arquitectura, API y Contenerización del Sistema. Aplicaciones Distribuidas (ISR-701), UTEQ, 7mo nivel A, SPA 2026–2027. Grupo GLMR.

Integrantes: García Bazurto Kevin Leonel, Lombeida Escaleras Bryan Humberto, Manotoa Alava Carlos Alexander, Reinoso Vélez Eduardo David.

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

## Estructura del repositorio
- `src/inspecciones/`: microservicio MS-02 Inspecciones
- `nginx/`: Gateway y stub de Turnos
- `experimentos/b1`, `b2`, `b3`: scripts y protocolo de cada experimento
- `data/`: CSV crudos y SHA256SUMS
- `analysis/`: scripts de tablas y gráficos
- `scripts/`: utilidades (p. ej. captura de datos del entorno)
- `docs/`: informe LaTeX, `api/` (contrato y Postman), `figuras/`
- `evidencias/<nombre>/`: capturas de cada integrante
- `BITACORA.md`: registro diario de trabajo

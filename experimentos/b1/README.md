# B1 · Efecto de la construcción multietapa

Usa Python 3.11 o posterior, Docker Desktop y el mismo commit integrado
en ambas máquinas. Crea `.env` desde `.env.example` y mantén los mismos
puertos internos y condiciones de carga en las dos corridas.

Desde la raíz, descarga las imágenes de base antes de cronometrar.
Levanta PostgreSQL y el stub de Turnos y comprueba sus estados.

```bat
docker pull maven:3.9.13-eclipse-temurin-21-alpine
docker pull eclipse-temurin:21.0.9_10-jre-alpine
docker compose up -d --wait db-inspecciones turnos-stub
docker compose ps
```

Usa con Bryan el mismo archivo Java en ambas máquinas.

```bat
python experimentos/b1/medir.py data/b1_build_kevin.csv src/main/java/com/rtv/inspecciones/InspeccionesApplication.java
docker image ls rtv-b1-una-etapa
docker image ls rtv-b1-multi-etapa
```

Bryan utiliza `data/b1_build.csv` como salida de referencia. Para incluir
el contraste, ejecuta desde la raíz
`python analysis/analizar.py --b1-contraste data/b1_build_kevin.csv`. Usa una carpeta
fuera de `data/` para ensayos. Una corrida completa registra seis filas.
Si falla a mitad, conserva esa salida por separado y usa una ruta
nueva para repetir. Registra el entorno y entrega los CSV íntegros
para que Eduardo regenere `data/SHA256SUMS`.

La medición en frío usa `docker build --no-cache` con las imágenes base
ya descargadas. La medición en caliente añade un comentario Java distinto
en cada build a la copia temporal y vuelve a construir. Se mide el tamaño local de
la segunda imagen con `docker image inspect`. El tiempo de arranque
se obtiene de la hora de inicio del contenedor y del fin del primer
healthcheck saludable. Los contenedores de medición se eliminan al
terminar y las dos imágenes quedan disponibles para la captura.

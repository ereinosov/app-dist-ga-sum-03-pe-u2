"""Compara ambas imágenes con tres repeticiones sobre el mismo código."""

import argparse
import csv
import json
import re
import shutil
import subprocess
import tempfile
import time
from datetime import datetime
from pathlib import Path
from uuid import uuid4


RAIZ = Path(__file__).resolve().parents[2]
SERVICIO = RAIZ / "src" / "inspecciones"
COMPOSE = ("compose", "-f", str(RAIZ / "docker-compose.yml"))
VARIANTES = {"una_etapa": "Dockerfile.single", "multi_etapa": "Dockerfile"}


def docker(*args, capturar=True):
    proceso = subprocess.run(["docker", *map(str, args)], cwd=RAIZ, text=True,
                             check=True, capture_output=capturar)
    return proceso.stdout.strip() if capturar else None


def construir(contexto, dockerfile, imagen, *opciones):
    inicio = time.perf_counter()
    docker("build", *opciones, "-f", contexto / dockerfile, "-t", imagen, contexto,
           capturar=False)
    return time.perf_counter() - inicio


def arranque(imagen, contexto):
    nombre = f"b1-inspecciones-{uuid4().hex[:12]}"
    override = contexto.parent / "b1.override.json"
    override.write_text(json.dumps({"services": {"inspecciones": {
        "image": imagen, "pull_policy": "never",
    }}}), encoding="utf-8")
    contenedor = docker(*COMPOSE, "-f", override, "run", "-d", "--no-deps",
                        "--name", nombre, "inspecciones")
    try:
        limite = time.monotonic() + 120
        while time.monotonic() < limite:
            estado = json.loads(docker("inspect", "--format", "{{json .State}}", contenedor))
            salud = estado["Health"]
            if salud["Status"] == "healthy":
                fin = datetime.fromisoformat(salud["Log"][-1]["End"])
                inicio = datetime.fromisoformat(estado["StartedAt"])
                return (fin - inicio).total_seconds()
            if salud["Status"] == "unhealthy" or not estado["Running"]:
                break
            time.sleep(0.25)
        raise RuntimeError(f"El contenedor {nombre} no alcanzó el estado healthy.")
    finally:
        docker("rm", "-f", contenedor)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", type=Path, help="Ruta nueva: b1_build.csv o b1_build_<nombre>.csv")
    parser.add_argument("archivo_java", type=Path,
                        help="Fuente .java relativa a src/inspecciones, igual en ambos equipos")
    args = parser.parse_args()
    salida = args.csv.resolve()
    if salida.exists() or not re.fullmatch(r"b1_build(?:_[a-z0-9-]+)?\.csv", salida.name):
        parser.error("Indica una ruta nueva: b1_build.csv o b1_build_<nombre>.csv.")
    cambio = (SERVICIO / args.archivo_java).resolve()
    if (not cambio.is_relative_to(SERVICIO / "src") or cambio.suffix != ".java"
            or not cambio.is_file()):
        parser.error("El archivo debe ser una fuente .java existente en src/inspecciones/src.")
    for servicio in ("db-inspecciones", "turnos-stub"):
        id_ = docker(*COMPOSE, "ps", "-q", servicio)
        if not id_ or docker("inspect", "--format", "{{.State.Health.Status}}", id_) != "healthy":
            parser.error(f"Arranca {servicio} y comprueba su estado antes de medir.")
    salida.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="rtv-b1-") as tmp:
        contexto = Path(tmp) / "contexto"
        contexto.mkdir()
        for archivo in ("pom.xml", ".dockerignore", *VARIANTES.values()):
            shutil.copy2(SERVICIO / archivo, contexto)
        shutil.copytree(SERVICIO / "src", contexto / "src")
        fuente = contexto / cambio.relative_to(SERVICIO)
        original = fuente.read_bytes()
        with salida.open("x", encoding="utf-8", newline="") as stream:
            filas = csv.writer(stream)
            filas.writerow(("variante", "repeticion", "tamano_bytes", "build_sin_cache_s",
                            "build_con_cache_s", "arranque_saludable_s", "fecha_hora"))
            for repeticion in range(1, 4):
                orden = list(VARIANTES.items())
                if repeticion == 2:
                    orden.reverse()
                for variante, archivo in orden:
                    imagen = f"rtv-b1-{variante.replace('_', '-')}:medicion"
                    fuente.write_bytes(original)
                    frio = construir(contexto, archivo, imagen, "--no-cache")
                    # Un comentario distinto por build evita reutilizar el empaquetado
                    # de una repetición anterior o de la otra variante.
                    comentario = f"\n// B1: cambio {uuid4().hex}\n".encode("ascii")
                    fuente.write_bytes(original + comentario)
                    caliente = construir(contexto, archivo, imagen)
                    tamano = int(docker("image", "inspect", "--format", "{{.Size}}", imagen))
                    tiempo = arranque(imagen, contexto)
                    filas.writerow((variante, repeticion, tamano, round(frio, 3),
                                    round(caliente, 3), round(tiempo, 3),
                                    datetime.now().astimezone().isoformat(timespec="seconds")))
                    stream.flush()
                    print(f"B1 #{repeticion} {variante}: {tamano} B, arranque {tiempo:.3f} s")


if __name__ == "__main__":
    main()

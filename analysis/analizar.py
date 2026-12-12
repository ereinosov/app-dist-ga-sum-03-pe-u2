#!/usr/bin/env python3
"""Genera fragmentos LaTeX con tablas y gráficos a partir de los CSV de PE-U2."""

import argparse
import csv
from datetime import datetime
from decimal import Decimal, InvalidOperation
from pathlib import Path
from statistics import median


RAIZ = Path(__file__).resolve().parent.parent
ARCHIVOS = {
    "b1": "b1_build.csv",
    "b2": "b2_recuperacion.csv",
    "b3": "b3_carga.csv",
}
# Campo del CSV, encabezado de tabla y unidad del gráfico.
METRICAS = {
    "b1": (
        ("tamano_bytes", "Tamaño (MiB)", "Tamaño (MiB)"),
        ("build_sin_cache_s", "Sin caché (s)", "Build sin caché (s)"),
        ("build_con_cache_s", "Con caché (s)", "Build con caché (s)"),
        ("arranque_saludable_s", "Arranque (s)", "Arranque saludable (s)"),
    ),
    "b2": (
        ("tiempo_recuperacion_s", "Recup. (s)", "Recuperación (s)"),
        ("espera_respuesta_s", "GET (s)", "Espera del GET (s)"),
    ),
    "b3": (
        ("latencia_media_ms", "Media (ms)", "Latencia media (ms)"),
        ("p95_ms", "p95 (ms)", "p95 (ms)"),
        ("rps", "sol./s", "Solicitudes por segundo"),
        ("errores_pct", r"Errores (\%)", r"Errores (\%)"),
    ),
}
CONDICIONES = {
    "b1": ("variante", {"una_etapa": "Una etapa", "multi_etapa": "Multietapa"}),
    "b2": ("fase", {"bd_detenida": "Caída de BD", "servicio_detenido": "Caída del servicio"}),
    "b3": ("replicas", {"1": "1 réplica", "3": "3 réplicas"}),
}
CAMPOS_EXTRA = {
    "b1": set(),
    "b2": {"codigo_http", "codigo_error", "estado_salud"},
    "b3": {"solicitudes", "clientes"},
}


def latex(valor):
    escapes = {
        "\\": r"\textbackslash{}", "&": r"\&", "%": r"\%", "$": r"\$",
        "#": r"\#", "_": r"\_", "{": r"\{", "}": r"\}",
        "~": r"\textasciitilde{}", "^": r"\textasciicircum{}",
    }
    return "".join(escapes.get(caracter, caracter) for caracter in valor)


def decimal(valor):
    numero = Decimal(valor)
    if not numero.is_finite() or numero < 0:
        raise ValueError("se esperaba un número finito y no negativo")
    return numero


def leer(ruta, experimento):
    campo, condiciones = CONDICIONES[experimento]
    metricas = [metrica[0] for metrica in METRICAS[experimento]]
    esperados = {campo, "repeticion", "fecha_hora", *metricas} | CAMPOS_EXTRA[experimento]
    if experimento == "b2":
        esperados.remove("espera_respuesta_s")  # Puede faltar en CSV anteriores.
    grupos = {condicion: {} for condicion in condiciones}

    with ruta.open(encoding="utf-8-sig", newline="") as archivo:
        lector = csv.DictReader(archivo)
        encabezados = lector.fieldnames or []
        if len(encabezados) != len(set(encabezados)) or not esperados.issubset(encabezados):
            raise ValueError(f"{ruta}: encabezado incompatible. Campos requeridos: {', '.join(sorted(esperados))}")
        for fila in lector:
            try:
                if None in fila or any(valor is None for valor in fila.values()):
                    raise ValueError("cantidad de columnas distinta del encabezado")
                fila = {clave: valor.strip() for clave, valor in fila.items()}
                fecha = fila["fecha_hora"]
                if "T" not in fecha and " " not in fecha:
                    raise ValueError("fecha_hora debe incluir fecha y hora ISO 8601")
                datetime.fromisoformat(fecha)
                repeticion = int(fila["repeticion"])
                grupo = grupos[fila[campo]]
                if repeticion < 1 or repeticion in grupo:
                    raise ValueError("repetición inválida o duplicada para esta condición")
                for metrica in metricas:
                    valor = fila.get(metrica, "")
                    sin_medicion = (experimento == "b2" and valor in {"", "NA"}) or (
                        experimento == "b3" and metrica != "errores_pct" and valor == "NA"
                    )
                    fila[metrica] = None if sin_medicion else decimal(valor)

                if experimento == "b1":
                    tamano = fila["tamano_bytes"]
                    if tamano <= 0 or tamano != int(tamano):
                        raise ValueError("tamano_bytes debe ser un entero positivo")
                    fila["tamano_bytes"] = tamano / (1024 ** 2)
                if experimento == "b2":
                    if not fila["estado_salud"]:
                        raise ValueError("estado_salud vacío")
                    if fila["codigo_http"] and not (
                        fila["codigo_http"] == "000" or 100 <= int(fila["codigo_http"]) <= 599
                    ):
                        raise ValueError("codigo_http debe ser un estado HTTP o 000 para ausencia de respuesta")
                if experimento == "b3":
                    if int(fila["solicitudes"]) < 500 or int(fila["clientes"]) != 20:
                        raise ValueError("se requieren 500 solicitudes o más y 20 clientes")
                    if fila["errores_pct"] > 100:
                        raise ValueError("errores_pct excede 100")
                    if fila["errores_pct"] < 100 and any(fila[metrica] is None for metrica in metricas):
                        raise ValueError("faltan métricas de B3 en una corrida con respuestas exitosas")
                grupo[repeticion] = fila
            except (ValueError, KeyError, InvalidOperation) as error:
                raise ValueError(f"{ruta}:{lector.line_num}: {error}") from error

    repeticiones = [set(grupo) for grupo in grupos.values()]
    minimo = 5 if experimento == "b2" else 3
    if len(repeticiones[0]) < minimo or repeticiones[0] != repeticiones[1]:
        raise ValueError(f"{ruta}: se requieren {minimo} o más repeticiones emparejadas por condición")
    if experimento == "b3":
        solicitudes = {int(fila["solicitudes"]) for grupo in grupos.values() for fila in grupo.values()}
        if len(solicitudes) != 1:
            raise ValueError(f"{ruta}: usa el mismo número de solicitudes en todas las corridas de B3")
    return grupos


def numero(valor):
    return "--" if valor is None else f"{valor:.2f}".replace(".", ",")


def valores(filas, campo):
    return [fila[campo] for fila in filas.values() if fila[campo] is not None]


def fila_tabla(celdas):
    return " & ".join(celdas) + r" \\"


def tabla(experimento, grupos, titulo):
    _, etiquetas = CONDICIONES[experimento]
    metricas = METRICAS[experimento]
    if experimento == "b2":
        cabecera = ["Fase", "Rep.", "HTTP", "Código de error", "Salud", *(m[1] for m in metricas)]
        formato = "@{}lrrp{.27\\linewidth}lrr@{}"
        filas = []
        for condicion, corridas in grupos.items():
            for rep, fila in sorted(corridas.items()):
                codigo = latex(fila["codigo_error"]) or "--"
                filas.append(fila_tabla([
                    etiquetas[condicion], str(rep), latex(fila["codigo_http"]) or "--",
                    r"\texttt{" + codigo + "}", latex(fila["estado_salud"]),
                    *(numero(fila[campo]) for campo, _, _ in metricas),
                ]))
    else:
        cabecera = ["Condición", "$n$", *(metrica[1] for metrica in metricas)]
        formato = "@{}l" + "r" * (len(cabecera) - 1) + "@{}"
        filas = [
            fila_tabla([etiquetas[condicion], str(len(corridas)), *(
                numero(median(datos) if datos else None)
                for datos in (valores(corridas, campo) for campo, _, _ in metricas)
            )])
            for condicion, corridas in grupos.items()
        ]
    return "\n".join([
        r"\begin{table}[H]", r"\centering\small\setlength{\tabcolsep}{3pt}",
        r"\caption{" + titulo + "}", r"\begin{tabular}{" + formato + "}",
        r"\toprule", fila_tabla(cabecera), r"\midrule", *filas, r"\bottomrule",
        r"\end{tabular}", r"\end{table}",
    ])


def grafico(experimento, grupos, titulo):
    _, etiquetas = CONDICIONES[experimento]
    ejes = []
    for campo, _, eje_y in METRICAS[experimento]:
        corridas = [valores(filas, campo) for filas in grupos.values()]
        if not any(corridas):
            continue
        limite_y = "ymax=1," if max(dato for grupo in corridas for dato in grupo) == 0 else ""
        puntos = " ".join(f"({x},{dato:f})" for x, grupo in enumerate(corridas, 1) for dato in grupo)
        medianas = " ".join(f"({x},{median(grupo):f})" for x, grupo in enumerate(corridas, 1) if grupo)
        ejes.extend([
            r"\begin{tikzpicture}",
            r"\begin{axis}[width=.48\linewidth,height=5cm,"
            r"xmin=.5,xmax=2.5,ymin=0," + limite_y + r"xtick={1,2},xticklabels={" + ",".join(etiquetas.values()) + "},"
            r"ylabel={" + eje_y + r"},tick label style={font=\scriptsize},"
            r"label style={font=\small},ymajorgrids,grid style={gray!20}]",
            r"\addplot[only marks,mark=o,blue!75!black] coordinates {" + puntos + "};",
            r"\addplot[only marks,mark=diamond*,red!75!black] coordinates {" + medianas + "};",
            r"\end{axis}", r"\end{tikzpicture}",
        ])
    if not ejes:
        return ""
    return "\n".join([
        r"\begin{figure}[H]", r"\centering", *ejes,
        r"\caption{" + titulo + " Cada círculo representa una corrida y el rombo marca la mediana.}",
        r"\end{figure}",
    ])


def resultados(experimento, grupos, maquina):
    titulo = experimento.upper() + ", " + latex(maquina)
    detalle = {
        "b1": "Medianas por variante. El tamaño se convierte de bytes a MiB.",
        "b2": r"\texttt{000} indica que no hubo respuesta HTTP. GET (s) indica la espera de la respuesta tras la caída. Un guion indica un dato ausente o una recuperación fuera del plazo.",
        "b3": (
            "Medianas de los valores disponibles por número de réplicas. "
            "El p95 se calcula por corrida. Los RPS incluyen las respuestas registradas con error."
        ),
    }[experimento]
    return tabla(experimento, grupos, titulo + ". " + detalle) + "\n" + grafico(experimento, grupos, titulo + ".")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--datos", type=Path, default=RAIZ / "data")
    parser.add_argument("--salida", type=Path, default=RAIZ / "analysis" / "resultados")
    parser.add_argument("--referencia", default="referencia (Bryan)")
    for experimento in ARCHIVOS:
        parser.add_argument(f"--{experimento}-contraste", type=Path, metavar="CSV")
        parser.add_argument(f"--{experimento}-maquina", default="contraste (" + (
            "Kevin" if experimento == "b1" else "Eduardo"
        ) + ")")
    args = parser.parse_args()

    fragmentos = {}
    try:
        for experimento, nombre in ARCHIVOS.items():
            ruta = args.datos / nombre
            contraste = getattr(args, f"{experimento}_contraste")
            if experimento == "b1" and ruta.is_file() and contraste is None:
                contraste_nominal = ruta.with_stem(ruta.stem + "_kevin")
                if contraste_nominal.is_file():
                    contraste = contraste_nominal
            if experimento in {"b2", "b3"}:
                referencia_nominal = ruta.with_stem(ruta.stem + "_bryan")
                if referencia_nominal.is_file():
                    ruta = referencia_nominal
                    contraste_nominal = ruta.with_name(Path(nombre).stem + "_eduardo.csv")
                    if contraste is None and contraste_nominal.is_file():
                        contraste = contraste_nominal
            if not ruta.exists():
                if contraste:
                    raise ValueError(f"{ruta}: falta la corrida principal")
                continue
            partes = [resultados(experimento, leer(ruta, experimento), args.referencia)]
            if contraste:
                if contraste.resolve() == ruta.resolve():
                    raise ValueError(f"{ruta}: la referencia y el contraste deben ser archivos distintos")
                partes.append(resultados(experimento, leer(contraste, experimento),
                                         getattr(args, f"{experimento}_maquina")))
            fragmentos[experimento] = "\n".join(partes) + "\n"
        if not fragmentos:
            raise ValueError(f"{args.datos}: no hay CSV oficiales de B1, B2 o B3")
        args.salida.mkdir(parents=True, exist_ok=True)
        for experimento in ARCHIVOS:
            destino = args.salida / f"{experimento}.tex"
            if experimento in fragmentos:
                temporal = destino.with_suffix(".tex.tmp")
                temporal.write_text("% Generado por analysis/analizar.py\n" + fragmentos[experimento], encoding="utf-8")
                temporal.replace(destino)
                print(destino)
            else:
                print(f"{experimento.upper()}: CSV pendiente")
    except (ValueError, OSError, csv.Error) as error:
        parser.exit(1, f"Error: {error}\n")


if __name__ == "__main__":
    main()

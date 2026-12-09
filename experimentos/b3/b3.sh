#!/usr/bin/env bash
# B3: escalado de inspecciones con 1 y con 3 réplicas.
# Uso, con el sistema ya levantado (docker compose up -d) y desde cualquier carpeta:
#   TOKEN=<jwt completo> bash experimentos/b3/b3.sh <nombre>
# Escribe data/b3_carga_<nombre>.csv y data/b3_docker_stats_<nombre>.csv.
# Opciones por variable: REPS=3 (repeticiones por configuración), SOLICITUDES=500, CLIENTES=20.
# Requiere hey (https://github.com/rakyll/hey): descarga el binario de su README y ponlo en el PATH.
set -u
nombre="${1:?Uso: TOKEN=<jwt> bash experimentos/b3/b3.sh <nombre>}"
: "${TOKEN:?Define TOKEN con un JWT completo (permisos inspecciones:crear e inspecciones:consultar, vigente durante toda la corrida)}"
command -v hey >/dev/null 2>&1 || { echo "Falta hey en el PATH."; exit 1; }
REPS="${REPS:-3}"
SOLICITUDES="${SOLICITUDES:-500}"
CLIENTES="${CLIENTES:-20}"
BASE="http://localhost:${GATEWAY_PORT:-8080}"

cd "$(dirname "$0")/../.." || exit 1
mkdir -p data
CSV="data/b3_carga_${nombre}.csv"
STATS="data/b3_docker_stats_${nombre}.csv"
CRUDO="$(mktemp)"
limpiar() { [ -n "${pid:-}" ] && kill "$pid" 2>/dev/null; rm -f "$CRUDO"; }
trap limpiar EXIT

ahora_ms() { date +%s%3N; }
contenedores() { docker compose ps -q inspecciones | wc -l | tr -d ' '; }
saludables() {
  local n=0 c
  for c in $(docker compose ps -q inspecciones); do
    [ "$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{end}}' "$c")" = "healthy" ] && n=$((n + 1))
  done
  echo "$n"
}

# Deja exactamente $1 réplicas de inspecciones, todas healthy.
escalar() {
  docker compose up -d --scale inspecciones="$1" >/dev/null 2>&1
  local fin=$(( $(ahora_ms) + 180000 ))
  until [ "$(contenedores)" = "$1" ] && [ "$(saludables)" = "$1" ]; do
    [ "$(ahora_ms)" -gt "$fin" ] && { echo "No hay $1 réplica(s) healthy tras 180 s."; exit 1; }
    sleep 2
  done
  sleep 10   # el gateway vuelve a resolver el nombre de inspecciones cada 5 s
}

# Anota CPU y memoria de todos los contenedores cada pocos segundos hasta que se mata el proceso.
muestrear() {
  while true; do
    docker stats --no-stream --format '{{.Name}},{{.CPUPerc}},{{.MemUsage}}' | tr -d '\r' \
      | awk -v r="$1" -v p="$2" -v f="$(date -Iseconds)" '{print r "," p "," $0 "," f}' >> "$STATS"
  done
}

# --- Preparación: inspección base (turno 101), la misma que usa B2.
if [ -z "${INSPECCION_ID:-}" ]; then
  resp=$(curl -s -m 20 -X POST "$BASE/api/v1/inspecciones" \
    -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -H "Idempotency-Key: b2-b3-inspeccion-base" -d '{"turnoId":101}')
  ID=$(echo "$resp" | grep -o '"inspeccionId"[[:space:]]*:[[:space:]]*"[^"]*"' | sed 's/.*"\([^"]*\)"$/\1/')
else
  ID="$INSPECCION_ID"
fi
[ -n "$ID" ] || { echo "No se obtuvo inspeccionId. Respuesta del POST: ${resp:-}"; echo "Pasa INSPECCION_ID=<uuid> si ya tienes una."; exit 1; }
URL="$BASE/api/v1/inspecciones/$ID"

echo "replicas,repeticion,solicitudes,clientes,latencia_media_ms,p95_ms,rps,errores_pct,fecha_hora" > "$CSV"
echo "replicas,repeticion,contenedor,cpu_pct,memoria_uso,fecha_hora" > "$STATS"
echo "Inspección base: $ID. Salidas: $CSV y $STATS"

for rep in $(seq 1 "$REPS"); do
  for replicas in 1 3; do
    escalar "$replicas"
    hey -n 100 -c "$CLIENTES" -H "Authorization: Bearer $TOKEN" "$URL" >/dev/null 2>&1   # calentamiento, no se registra
    muestrear "$replicas" "$rep" &
    pid=$!
    hey -n "$SOLICITUDES" -c "$CLIENTES" -o csv -H "Authorization: Bearer $TOKEN" "$URL" > "$CRUDO"
    kill "$pid" 2>/dev/null; wait "$pid" 2>/dev/null; pid=""

    datos=$(tr -d '\r' < "$CRUDO")
    # p95: el valor en la posición ceil(0.95 * n) de los tiempos ordenados, en ms.
    p95=$(echo "$datos" | awk -F, 'NR==1 { for (i=1;i<=NF;i++) if ($i=="response-time") c=i; next } { print $c }' \
          | sort -g | awk '{ a[NR]=$1 } END { if (NR==0) { print "NA"; exit } i=int(0.95*NR); if (i<0.95*NR) i++; printf "%.2f", a[i]*1000 }')
    # media (ms), rps (respuestas / tiempo hasta la última) y % de solicitudes sin 200.
    resto=$(echo "$datos" | awk -F, -v N="$SOLICITUDES" '
      NR==1 { for (i=1;i<=NF;i++) { if ($i=="response-time") rt=i; if ($i=="status-code") sc=i; if ($i=="offset") of=i } next }
      { k++; sum+=$rt; if ($sc==200) ok++; f=$of+$rt; if (f>max) max=f }
      END { if (k==0) { print "NA,NA,100"; exit } printf "%.2f,%.1f,%.2f", sum/k*1000, k/max, (N-ok)*100/N }')
    echo "$replicas,$rep,$SOLICITUDES,$CLIENTES,${resto%%,*},$p95,$(echo "$resto" | cut -d, -f2),${resto##*,},$(date -Iseconds)" >> "$CSV"
    echo "replicas=$replicas rep=$rep media_ms=${resto%%,*} p95_ms=$p95 rps=$(echo "$resto" | cut -d, -f2) errores_pct=${resto##*,}"
  done
done

escalar 1   # deja el sistema como estaba

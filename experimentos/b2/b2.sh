#!/usr/bin/env bash
# B2: recuperación del sistema ante la caída de la base de datos y del servicio.
# Uso, con el sistema ya levantado (docker compose up -d) y desde cualquier carpeta:
#   TOKEN=<jwt completo> bash experimentos/b2/b2.sh <nombre>
# Escribe data/b2_recuperacion_<nombre>.csv. Repeticiones por fase: 5 (REPS=3 las cambia).
set -u
nombre="${1:?Uso: TOKEN=<jwt> bash experimentos/b2/b2.sh <nombre>}"
: "${TOKEN:?Define TOKEN con un JWT completo (permisos inspecciones:crear e inspecciones:consultar)}"
REPS="${REPS:-5}"
BASE="http://localhost:${GATEWAY_PORT:-8080}"

cd "$(dirname "$0")/../.." || exit 1
mkdir -p data
CSV="data/b2_recuperacion_${nombre}.csv"
CUERPO="$(mktemp)"

# Si el script se interrumpe con la base detenida, la vuelve a levantar.
limpiar() { docker compose start db-inspecciones >/dev/null 2>&1; rm -f "$CUERPO"; }
trap limpiar EXIT

ahora_ms() { date +%s%3N; }
segundos() { awk -v ms="$1" 'BEGIN { printf "%.1f", ms / 1000 }'; }
cid() { docker compose ps -q inspecciones | head -1; }
salud() { docker inspect -f '{{if not .State.Running}}detenido{{else if .State.Health}}{{.State.Health.Status}}{{else}}sin_healthcheck{{end}}' "$(cid)"; }
arranque() { docker inspect -f '{{.State.StartedAt}}' "$(cid)"; }

# GET de la inspección base con tope de espera $1 (s). Deja en variables: codigo, codigo_error, espera.
consultar() {
  local r
  r=$(curl -s -m "$1" -o "$CUERPO" -w '%{http_code} %{time_total}' \
        -H "Authorization: Bearer $TOKEN" "$BASE/api/v1/inspecciones/$ID")
  codigo=${r%% *}
  espera=${r##* }
  codigo_error=$(grep -o '"codigo"[[:space:]]*:[[:space:]]*"[A-Z_]*"' "$CUERPO" | head -1 | sed 's/.*"\([A-Z_]*\)"$/\1/')
}

# Espera hasta $1 s a que inspecciones esté healthy.
esperar_saludable() {
  local fin=$(( $(ahora_ms) + $1 * 1000 ))
  until [ "$(salud)" = "healthy" ]; do
    [ "$(ahora_ms)" -gt "$fin" ] && return 1
    sleep 1
  done
}

registrar() { # repeticion fase codigo codigo_error estado_salud recuperacion espera
  echo "$1,$2,$3,$4,$5,$6,$(date -Iseconds),$7" >> "$CSV"
}

# --- Preparación: inspección base (turno 101). La misma Idempotency-Key devuelve siempre la misma inspección.
if [ -z "${INSPECCION_ID:-}" ]; then
  resp=$(curl -s -m 20 -X POST "$BASE/api/v1/inspecciones" \
    -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -H "Idempotency-Key: b2-b3-inspeccion-base" -d '{"turnoId":101}')
  ID=$(echo "$resp" | grep -o '"inspeccionId"[[:space:]]*:[[:space:]]*"[^"]*"' | sed 's/.*"\([^"]*\)"$/\1/')
else
  ID="$INSPECCION_ID"
fi
[ -n "$ID" ] || { echo "No se obtuvo inspeccionId. Respuesta del POST: ${resp:-}"; echo "Pasa INSPECCION_ID=<uuid> si ya tienes una."; exit 1; }

consultar 10
[ "$codigo" = "200" ] || { echo "GET base devolvió $codigo (se esperaba 200). Revisa el sistema."; exit 1; }
echo "repeticion,fase,codigo_http,codigo_error,estado_salud,tiempo_recuperacion_s,fecha_hora,espera_respuesta_s" > "$CSV"
echo "Inspección base: $ID. Salida: $CSV"

# --- Fase 1: base de datos detenida
for rep in $(seq 1 "$REPS"); do
  esperar_saludable 120 || { echo "inspecciones no está healthy antes de la repetición $rep"; exit 1; }
  docker compose stop db-inspecciones >/dev/null
  t_stop=$(ahora_ms)
  consultar 70                                  # el GET con la base caída
  c=$codigo; e=$codigo_error; w=$espera
  while [ "$(salud)" != "unhealthy" ] && [ $(( $(ahora_ms) - t_stop )) -lt 90000 ]; do sleep 1; done
  s=$(salud)                                    # estado de inspecciones tras hasta 90 s sin base
  docker compose start db-inspecciones >/dev/null
  t_start=$(ahora_ms)
  rec=NA
  while [ $(( $(ahora_ms) - t_start )) -lt 120000 ]; do
    consultar 5
    if [ "$codigo" = "200" ]; then rec=$(segundos $(( $(ahora_ms) - t_start ))); break; fi
    sleep 1
  done
  registrar "$rep" bd_detenida "$c" "$e" "$s" "$rec" "$w"
  echo "bd_detenida $rep: http=$c codigo=$e salud=$s recuperacion_s=$rec espera_s=$w"
done

# --- Fase 2: el proceso del servicio termina por dentro (kill 1 envía SIGTERM al JVM, que es el PID 1).
# Con docker kill / docker stop, Docker lo trata como parada manual y unless-stopped no reinicia.
# Si en 180 s el contenedor no volvió por sí solo, se registra NA y se arranca a mano para seguir.
for rep in $(seq 1 "$REPS"); do
  docker compose start inspecciones >/dev/null 2>&1
  esperar_saludable 120 || { echo "inspecciones no está healthy antes de la repetición $rep"; exit 1; }
  antes=$(arranque)
  t_kill=$(ahora_ms)
  docker exec "$(cid)" kill 1 >/dev/null
  # kill 1 retorna antes de que la JVM termine: se consulta cada 0,2 s hasta la primera respuesta distinta de 200 (máx. 15 s).
  while :; do
    consultar 3
    [ "$codigo" != "200" ] && break
    [ $(( $(ahora_ms) - t_kill )) -gt 15000 ] && break
    sleep 0.2
  done
  c=$codigo; e=$codigo_error; w=$espera
  rec=NA
  while [ $(( $(ahora_ms) - t_kill )) -lt 180000 ]; do
    if [ "$(arranque)" != "$antes" ] && [ "$(salud)" = "healthy" ]; then
      rec=$(segundos $(( $(ahora_ms) - t_kill ))); break
    fi
    sleep 1
  done
  s=$(salud)
  registrar "$rep" servicio_detenido "$c" "$e" "$s" "$rec" "$w"
  echo "servicio_detenido $rep: http=$c codigo=$e salud=$s recuperacion_s=$rec espera_s=$w"
done

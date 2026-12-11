#!/usr/bin/env bash
# Genera un JWT HS256 de prueba, válido 4 horas, con los permisos que usan B2 y B3.
# Uso, desde cualquier carpeta:  export TOKEN=$(bash scripts/token.sh)
# Lee JWT_SECRET y JWT_ISSUER del .env de la raíz (o de las variables de entorno, si ya existen).
set -eu
cd "$(dirname "$0")/.." || exit 1
if [ -f .env ]; then
  [ -n "${JWT_SECRET:-}" ] || JWT_SECRET=$(grep -E '^JWT_SECRET=' .env | head -1 | cut -d= -f2- | tr -d '\r')
  [ -n "${JWT_ISSUER:-}" ] || JWT_ISSUER=$(grep -E '^JWT_ISSUER=' .env | head -1 | cut -d= -f2- | tr -d '\r')
fi
: "${JWT_SECRET:?No se encontró JWT_SECRET en .env ni en el entorno}"
export JWT_SECRET JWT_ISSUER="${JWT_ISSUER:-rtv-identidad}"
PY=$(command -v python3 || command -v python) || { echo "Falta Python 3 en el PATH." >&2; exit 1; }
"$PY" - <<'PYEOF'
import base64, hashlib, hmac, json, os, time

def b64(b):
    return base64.urlsafe_b64encode(b).rstrip(b"=").decode()

secreto = os.environ["JWT_SECRET"]
if len(secreto) < 32:
    raise SystemExit("JWT_SECRET debe tener al menos 32 caracteres")
ahora = int(time.time())
cabecera = b64(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
carga = b64(json.dumps({
    "sub": "pruebas", "iss": os.environ["JWT_ISSUER"], "iat": ahora, "exp": ahora + 4 * 3600,
    "permisos": ["inspecciones:crear", "inspecciones:consultar"],
}).encode())
firma = b64(hmac.new(secreto.encode(), f"{cabecera}.{carga}".encode(), hashlib.sha256).digest())
print(f"{cabecera}.{carga}.{firma}")
PYEOF

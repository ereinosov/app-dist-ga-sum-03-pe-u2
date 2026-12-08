#!/usr/bin/env bash
# Registra el entorno de la máquina en data/entorno_<nombre>.txt.
# Uso (desde la raíz del repo, en Linux, WSL o Git Bash): bash scripts/entorno.sh <nombre>
# Docker debe estar en ejecución.
set -u
nombre="${1:?Uso: bash scripts/entorno.sh <nombre>}"
salida="data/entorno_${nombre}.txt"
mkdir -p data

# Ejecuta una orden de PowerShell y quita los retornos de carro de Windows.
ps() { powershell.exe -NoProfile -Command "$1" | tr -d '\r' | sed 's/[[:space:]]*$//'; }

{
  echo "fecha_hora: $(date -Iseconds)"
  case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*)
      echo "so: $(ps '$o = Get-CimInstance Win32_OperatingSystem; $o.Caption + " " + $o.Version')"
      echo "procesador: $(ps '(Get-CimInstance Win32_Processor).Name')"
      echo "hilos_logicos: $(ps '$env:NUMBER_OF_PROCESSORS')"
      echo "ram_fisica_gb: $(ps '[math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory/1GB,1)')"
      ;;
    *)
      echo "so: $(. /etc/os-release && echo "$PRETTY_NAME") (kernel $(uname -r))"
      echo "procesador: $(lscpu | sed -n 's/^Model name: *//p')"
      echo "hilos_logicos: $(nproc)"
      echo "ram_fisica_gib: $(awk '/MemTotal/ {printf "%.1f", $2/1048576}' /proc/meminfo)"
      ;;
  esac
  if command -v docker >/dev/null 2>&1; then
    echo "docker_cliente: $(docker version --format '{{.Client.Version}}' 2>&1)"
    echo "docker_servidor: $(docker version --format '{{.Server.Version}}' 2>&1)"
    echo "docker_compose: $(docker compose version --short 2>&1)"
    echo "docker_so_servidor: $(docker info --format '{{.OperatingSystem}}' 2>&1)"
    echo "docker_memoria_bytes: $(docker info --format '{{.MemTotal}}' 2>&1)"
    echo "docker_cpu: $(docker info --format '{{.NCPU}}' 2>&1)"
  else
    echo "docker: no encontrado"
  fi
} > "$salida"

cat "$salida"

#!/usr/bin/env bash
# Stops all services previously started by run_all.sh:
# - kills local java processes for spring-petclinic-*
# - removes the docker-compose infra containers (postgres, redis, kafka, grafana, prometheus, tracing, elasticsearch, logstash, kibana)

set -o errtrace
set -o nounset
set -o pipefail

# Git Bash ships no pkill: on Windows match java processes by command line via PowerShell/CIM
stop_apps() {
  if command -v pkill >/dev/null 2>&1; then
    pkill -f spring-petclinic || echo "No spring-petclinic apps were running"
  elif command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -NonInteractive -Command \
      "\$p = Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -like '*spring-petclinic*' }; if (\$p) { \$p | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force } } else { exit 1 }" \
      || echo "No spring-petclinic apps were running"
  else
    echo "Neither pkill nor PowerShell is available, cannot stop spring-petclinic apps" >&2
  fi
}

echo "Stopping spring-petclinic java apps"
stop_apps

echo "Stopping docker infra containers"
docker compose down --remove-orphans || echo "No docker containers are running"
docker rm --force postgres-server redis-server kafka-server kafka-ui grafana-server prometheus-server tracing-server elasticsearch-server logstash-server kibana-server > /dev/null 2>&1 || true

echo "Done"

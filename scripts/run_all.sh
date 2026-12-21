#!/usr/bin/env bash

set -o errexit
set -o errtrace
set -o nounset
set -o pipefail

usage() {
  echo "Usage: $0 [--chaos-monkey]"
  echo "  --chaos-monkey  Start all apps with the chaos-monkey Spring profile enabled (default: disabled)"
}

CHAOS_MONKEY="no"
for arg in "$@"; do
  case "${arg}" in
    --chaos-monkey) CHAOS_MONKEY="yes" ;;
    -h|--help) usage; exit 0 ;;
    *)
      echo "Unknown option: ${arg}" >&2
      usage
      exit 1
      ;;
  esac
done

INFRA_SERVICES=(postgres-server redis-server kafka-server kafka-ui grafana-server prometheus-server tracing-server elasticsearch-server logstash-server kibana-server)

APP_MODULES=(config-server discovery-server customers-service visits-service appointments-service notifications-service realtime-gateway-service vets-service genai-service api-gateway admin-server)

case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) IS_WINDOWS=1 ;;
  *) IS_WINDOWS=0 ;;
esac

# Resolves the executable jar of a module (ignores sources/javadoc/original jars).
find_jar() {
  ls "$1"/target/*.jar 2>/dev/null | grep -v -- '-sources\|-javadoc\|\.original' | head -n 1 || true
}

# Starts a Spring Boot jar detached from this shell and records its PID in target/<name>.pid,
# so the app is not killed when the script/terminal exits.
start_app() {
  local module="$1" port="$2" name="$3" jar profiles="${PROFILE_ARG}" args
  jar=$(find_jar "${module}")
  # config-server serves the local configuration repository, with the native profile
  if [[ "${name}" == "config-server" ]]; then
    profiles="--spring.profiles.active=native"
  fi
  args="-jar ${jar} --server.port=${port}"
  if [[ -n "${profiles}" ]]; then
    args="${args} ${profiles}"
  fi
  # Apps run on the host: Logstash is reached on localhost instead of its Compose service name.
  if (( IS_WINDOWS )); then
    # PID is written by PowerShell: capturing its stdout via $(...) would hang, because the
    # spawned java process inherits the pipe handle.
    SPRING_PROFILES_INCLUDE=elk LOGSTASH_HOST=localhost powershell.exe -NoProfile -NonInteractive -Command \
      "\$p = Start-Process -FilePath 'java' -ArgumentList '${args}' -WindowStyle Hidden -RedirectStandardOutput 'target/${name}.log' -RedirectStandardError 'target/${name}.err.log' -PassThru; Set-Content -Path 'target/${name}.pid' -Value \$p.Id -NoNewline"
  else
    # setsid puts the app into its own session, detached from the terminal
    local detach="setsid"
    command -v setsid >/dev/null 2>&1 || detach=""
    # shellcheck disable=SC2086
    SPRING_PROFILES_INCLUDE=elk LOGSTASH_HOST=localhost \
      ${detach} nohup java ${args} > "target/${name}.log" 2> "target/${name}.err.log" < /dev/null &
    echo $! > "target/${name}.pid"
  fi
}

# Git Bash kill -0 does not see native Windows PIDs returned by Start-Process
is_process_alive() {
  if (( IS_WINDOWS )); then
    powershell.exe -NoProfile -NonInteractive -Command \
      "if (Get-Process -Id $1 -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }"
  else
    kill -0 "$1" 2>/dev/null
  fi
}

# Polls a service actuator health endpoint until it answers.
# Fails fast if the process died, and only warns after a timeout.
wait_for_service() {
  local name="$1" port="$2" timeout="${3:-120}" waited=0
  echo "Waiting for ${name} on port ${port} (timeout: ${timeout}s)"
  until curl --silent --fail --output /dev/null "http://localhost:${port}/actuator/health"; do
    if ! is_process_alive "$(cat "target/${name}.pid")"; then
      echo "Error: ${name} exited unexpectedly, last log lines (target/${name}.log):" >&2
      tail -n 20 "target/${name}.log" "target/${name}.err.log" >&2
      exit 1
    fi
    if (( waited >= timeout )); then
      echo "Warning: ${name} did not become healthy within ${timeout}s (see target/${name}.log)" >&2
      return 0
    fi
    sleep 2
    waited=$((waited + 2))
  done
}

# Fail before touching anything if the project has not been built
for module in "${APP_MODULES[@]}"; do
  if [[ -z "$(find_jar "spring-petclinic-${module}")" ]]; then
    echo "Error: no jar found in spring-petclinic-${module}/target. Build the project first: ./mvnw clean install -DskipTests" >&2
    exit 1
  fi
done

# Git Bash ships no pkill: on Windows match java processes by command line via PowerShell/CIM
stop_apps() {
  if command -v pkill >/dev/null 2>&1; then
    pkill -9 -f spring-petclinic || echo "No spring-petclinic apps were running"
  elif command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -NonInteractive -Command \
      "\$p = Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -like '*spring-petclinic*' }; if (\$p) { \$p | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force } } else { exit 1 }" \
      || echo "No spring-petclinic apps were running"
  else
    echo "Neither pkill nor PowerShell is available, cannot stop spring-petclinic apps" >&2
  fi
}

stop_apps

# Containers have fixed names (container_name in docker-compose.yml): remove them, including
# stopped ones or ones created from another compose project/directory, to avoid name conflicts.
docker compose down --remove-orphans || echo "No docker containers are running"
docker rm --force "${INFRA_SERVICES[@]}" > /dev/null 2>&1 || true

PROFILE_ARG=""
if [[ "${CHAOS_MONKEY}" == "yes" ]]; then
  echo "Chaos Monkey activé (profil chaos-monkey)"
  PROFILE_ARG="--spring.profiles.active=chaos-monkey"
else
  echo "Chaos Monkey désactivé"
fi

echo "Running infra"
docker compose up -d "${INFRA_SERVICES[@]}"

echo "Running apps"
mkdir -p target
start_app spring-petclinic-config-server 8888 config-server
wait_for_service config-server 8888
start_app spring-petclinic-discovery-server 8761 discovery-server
wait_for_service discovery-server 8761
start_app spring-petclinic-customers-service 8081 customers-service
start_app spring-petclinic-visits-service 8082 visits-service
start_app spring-petclinic-vets-service 8083 vets-service
start_app spring-petclinic-appointments-service 8085 appointments-service
start_app spring-petclinic-notifications-service 8086 notifications-service
start_app spring-petclinic-realtime-gateway-service 8087 realtime-gateway-service
start_app spring-petclinic-genai-service 8084 genai-service
start_app spring-petclinic-api-gateway 8080 api-gateway
start_app spring-petclinic-admin-server 9090 admin-server
for service in "customers-service 8081" "visits-service 8082" "vets-service 8083" "appointments-service 8085" "notifications-service 8086" "realtime-gateway-service 8087" "genai-service 8084" "api-gateway 8080" "admin-server 9090"; do
  # shellcheck disable=SC2086
  wait_for_service ${service}
done
echo "All apps started"

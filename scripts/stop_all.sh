#!/usr/bin/env bash
# Stops all services previously started by run_all.sh:
# - kills local java processes for spring-petclinic-*
# - removes the docker-compose infra containers (postgres, redis, kafka, grafana, prometheus, tracing, elasticsearch, logstash, kibana)

set -o errtrace
set -o nounset
set -o pipefail

echo "Stopping spring-petclinic java apps"
pkill -f spring-petclinic || echo "No spring-petclinic apps were running"

echo "Stopping docker infra containers"
docker compose down --remove-orphans || echo "No docker containers are running"
docker rm --force postgres-server redis-server kafka-server grafana-server prometheus-server tracing-server elasticsearch-server logstash-server kibana-server > /dev/null 2>&1 || true

echo "Done"

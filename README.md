# Distributed version of the Spring PetClinic Sample Application built with Spring Cloud and Spring AI

[![Build Status](https://github.com/spring-petclinic/spring-petclinic-microservices/actions/workflows/maven-build.yml/badge.svg)](https://github.com/spring-petclinic/spring-petclinic-microservices/actions/workflows/maven-build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

This project demonstrates how to split the classic Spring PetClinic sample application into **[microservices](http://www.martinfowler.com/articles/microservices.html)**, with a **Vue.js frontend** and a Spring AI-powered chatbot.
To achieve that goal, it relies on Spring Boot, **Spring Cloud Gateway**, **Spring Cloud Circuit Breaker** with Resilience4j, **Spring Cloud Config**, Micrometer Tracing with Zipkin, Prometheus and Grafana for monitoring, Elasticsearch, Logstash and Kibana for centralized logging,
Spring Boot Admin, Chaos Monkey for Spring Boot,  and the Eureka Service Discovery from the [Spring Cloud Netflix](https://github.com/spring-cloud/spring-cloud-netflix) technology stack.

[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/spring-petclinic/spring-petclinic-microservices)

[![Open in Codeanywhere](https://codeanywhere.com/img/open-in-codeanywhere-btn.svg)](https://app.codeanywhere.com/#https://github.com/spring-petclinic/spring-petclinic-microservices)

## Starting services locally without Docker

Every microservice is a Spring Boot application and can be started locally using IDE or `../mvnw spring-boot:run` command.
Please note that supporting services (Config and Discovery Server, PostgreSQL, Redis and Kafka for the services that use them) must be started before the applications that depend on them.
Startup of Tracing server, Admin server, Grafana, Prometheus and the ELK stack (Elasticsearch, Logstash, Kibana) is optional.
If everything goes well, you can access the following services at given location:
* Discovery Server - http://localhost:8761
* Config Server - http://localhost:8888
* Vue.js frontend (API Gateway) - http://localhost:8080
* Unified API documentation (Swagger UI, Scalar, grpcui) - http://localhost:8080/docs
* Customers, Vets, Visits, Appointments, Notifications, Realtime Gateway and GenAI Services - random port, check Eureka Dashboard
* Redis - localhost:6379 (ephemeral shared state)
* Kafka - localhost:9092 (business events)
* Tracing Server (Zipkin) - http://localhost:9411/zipkin/ (we use [openzipkin](https://github.com/openzipkin/zipkin/tree/main/zipkin-server))
* Admin Server (Spring Boot Admin) - http://localhost:9090
* Grafana Dashboards - http://localhost:3030
* Prometheus - http://localhost:9091
* Elasticsearch - http://localhost:9200
* Logstash - localhost:5000 (TCP input, JSON lines)
* Kibana - http://localhost:5601

The configuration served by Config Server is local, in `charts/petclinic/files/config-repo/`:
`application.yml`, common to the services, and a `<service>.yml` per service. Config Server
reads it with the `native` Spring profile (`docker-compose.yml` mounts the directory into its
container). To serve another directory, set `GIT_REPO`, for example:
`-DGIT_REPO=/projects/spring-petclinic-microservices-config`

## Starting services locally with docker-compose

You can build the Docker images using either the project [Dockerfile](docker/Dockerfile) or Spring Boot's built-in [Cloud Native Buildpacks](https://docs.spring.io/spring-boot/maven-plugin/build-image.html) support (Paketo). Both require `Docker` (or `Docker Desktop`) to be installed and running.

### Option 1: Building images with Dockerfile

Build all microservice images using the `buildDocker` Maven profile:
```bash
./mvnw clean install -P buildDocker
```

Alternatively you can also build all the images on `Podman`, which requires Podman or Podman Desktop to be installed and running:
```bash
./mvnw clean install -PbuildDocker -Dcontainer.executable=podman
```
By default, the Docker OCI image is built for the `linux/amd64` platform.
For other architectures, you can change it by using the `-Dcontainer.platform` Maven command line argument.
For instance, if you target container images for Apple Silicon (M1/M2/M3/M4), you can use the `linux/arm64` architecture:
```bash
./mvnw clean install -P buildDocker -Dcontainer.platform="linux/arm64"
```

Once images are ready, you can start them with a single command:
```bash
docker compose up
```
(or `podman-compose up`).

Kafka UI is included in `docker-compose.yml` and available at http://localhost:8088 (cluster `petclinic`).

The `main` branch Dockerfile uses Eclipse Temurin with Java 17 as its Docker base image.

### Option 2: Building images with Cloud Native Buildpacks (Paketo)

Build all microservice images using Spring Boot's Paketo Buildpacks integration via the `buildImage` Maven profile (or directly via `./mvnw spring-boot:build-image`):
```bash
./mvnw clean install -PbuildImage
```

You can also build a single microservice image directly:
```bash
./mvnw spring-boot:build-image -pl spring-petclinic-config-server
```

Because Paketo's minimal runtime images do not include `curl` and rely on Paketo's JVM memory calculator, start the stack with the [`docker-compose.buildpacks.yml`](docker-compose.buildpacks.yml) override file:
```bash
docker compose -f docker-compose.yml -f docker-compose.buildpacks.yml up
```

This override switches the `config-server` and `discovery-server` healthchecks to Paketo's `health-checker` binary (`/workspace/health-check` hitting `/actuator/health`) and raises the container memory limit to `1G` for the Java microservices.

### Startup order and tips

Containers startup order is coordinated with the `service_healthy` condition of the Docker Compose [depends-on](https://github.com/compose-spec/compose-spec/blob/main/spec.md#depends_on) expression 
and the [healthcheck](https://github.com/compose-spec/compose-spec/blob/main/spec.md#healthcheck) of the service containers. 
After starting services, it takes a while for API Gateway to be in sync with service registry,
so don't be scared of initial Spring Cloud Gateway timeouts. You can track services availability using Eureka dashboard
available by default at http://localhost:8761.

*NOTE: Under MacOSX or Windows, make sure that the Docker VM has enough memory to run the microservices. The default settings
are usually not enough and make the `docker-compose up` painfully slow.*


## Starting services locally with docker-compose and Java
If you experience issues with running the system via docker-compose you can try running the `./scripts/run_all.sh` script that will start the infrastructure 
services via `docker compose` and all the Java based applications via standard `nohup java -jar ...` command.
The logs will be available under `${ROOT}/target/nameoftheapp.log`.
The script also starts Elasticsearch, Logstash and Kibana, and runs the Java applications with the `elk` Spring profile
(`SPRING_PROFILES_INCLUDE=elk`, `LOGSTASH_HOST=localhost`) so they send their logs to Logstash.

By default the applications are started without the `chaos-monkey` profile. Pass the optional `--chaos-monkey` flag to enable it and interact with Spring Boot Chaos Monkey:
```bash
./scripts/run_all.sh --chaos-monkey
```
You can check out the [README](scripts/chaos/README.md) for more information about how to use the `./scripts/chaos/call_chaos.sh` helper script to enable assaults.

Use `./scripts/stop_all.sh` to stop all the Java applications and the docker-compose infrastructure containers started by `run_all.sh`.

## Internal gRPC communication

REST APIs stay available and are still used by the browser through `api-gateway`. Internal service-to-service calls can be switched to gRPC with `.env` (or Helm value `grpc.enabled`):

| Env variable | Default | Effect |
|---|---|---|
| `PETCLINIC_GRPC_ENABLED` | `false` | Switches internal clients to gRPC (servers start listening only when `true`) |
| `GRPC_CUSTOMERS_TARGET` | `static://customers-service:9095` | gRPC endpoint of `customers-service` used by `api-gateway` and `genai-service` |
| `GRPC_VISITS_TARGET` | `static://visits-service:9096` | gRPC endpoint of `visits-service` used by `api-gateway` |
| `GRPC_VETS_TARGET` | `static://vets-service:9097` | gRPC endpoint of `vets-service` used by `genai-service` |
| `GRPC_SERVER_PORT` | `9095`/`9096`/`9097` | Listen port of each gRPC server (`customers`/`visits`/`vets`) |

When gRPC is enabled, `api-gateway` loads owners and visits over gRPC, and `genai-service` lists/creates owners, adds pets and lists vets over gRPC. `vets-service` also exposes `CreateVet` over gRPC (the gRPC equivalent of `POST /vets` for registering a veterinarian with generated credentials). Public REST endpoints, `appointments-service`, `notifications-service` and Kafka/Redis flows are unchanged. The gRPC contracts live in `spring-petclinic-grpc-contracts` (`src/main/proto`).

Local run of the Java applications with gRPC (infrastructure in Docker):

```bash
PETCLINIC_GRPC_ENABLED=true \
GRPC_CUSTOMERS_TARGET=static://localhost:9095 \
GRPC_VISITS_TARGET=static://localhost:9096 \
GRPC_VETS_TARGET=static://localhost:9097 \
./scripts/run_all.sh
```

The docker-compose stack publishes gRPC ports `9095` (customers), `9096` (visits) and `9097` (vets); set `PETCLINIC_GRPC_ENABLED=true` in `.env` and restart the stack to enable gRPC.

The gRPC servers expose server reflection (`grpc.reflection.v1.ServerReflection`) by default, and an interactive **grpcui** Web UI is available for each of them (see [gRPC Web UI (grpcui)](#grpc-web-ui-grpcui)).

## Deploying on Kubernetes with Helm

The [`charts/petclinic`](charts/petclinic) directory contains a Helm chart that deploys PetClinic on Kubernetes,
using the published `springcommunity/spring-petclinic-*` images (`latest` by default, like `docker-compose.yml`).

Two modes are supported via `mode`:

- **`kubernetes-native` (default)**: Kubernetes replaces `config-server` and `discovery-server` (Eureka), which are not deployed. Configuration is provided by ConfigMaps generated by the chart and mounted under `/config/`, service discovery and load balancing rely on Kubernetes Services and CoreDNS, and pods self-register with `admin-server`.
- **`spring-cloud`**: deploys the full `docker-compose.yml` architecture with `config-server` (serving the local configuration repository of the chart, `files/config-repo/`, or the Git repository set in `configRepository.uri`) and `discovery-server` (Eureka).

Requirements: Kubernetes and Helm 3 or 4. No CRD, operator or RBAC is needed. The PostgreSQL deployed by the chart uses a PersistentVolumeClaim, so a default StorageClass is needed unless `postgresql.host` points to an existing server.

```bash
helm install petclinic ./charts/petclinic --namespace petclinic --create-namespace
kubectl port-forward -n petclinic svc/api-gateway 8080:8080   # then open http://localhost:8080
helm test petclinic -n petclinic                              # smoke test through the gateway
```

To deploy with Spring Cloud (`config-server` and Eureka):

```bash
helm install petclinic ./charts/petclinic --namespace petclinic --create-namespace --set mode=spring-cloud
```

The optional components of `docker-compose.yml` are disabled by default; PostgreSQL is enabled by default and can be replaced by MySQL with values:

| Value | Effect |
|---|---|
| `mode` | Deployment mode: `kubernetes-native` (default) or `spring-cloud` |
| `services.genaiService.enabled` | Deploys the GenAI chatbot (requires `genai.openaiApiKey` or `genai.existingSecret`) |
| `zipkin.enabled` | Deploys Zipkin (`tracing-server`) |
| `prometheus.enabled` | Deploys Prometheus, which scrapes every pod of the services |
| `grafana.enabled` | Deploys Grafana with the PetClinic dashboard (requires `prometheus.enabled`) |
| `elk.enabled` | Deploys Elasticsearch, Logstash and Kibana, and sends the JSON logs of the services to Logstash |
| `postgresql.enabled` | Uses PostgreSQL (default), deployed by the chart or external (`postgresql.host`) |
| `mysql.enabled` | Uses MySQL instead of PostgreSQL, deployed by the chart or external (`mysql.host`) |
| `redis.enabled` | Uses Redis (default), deployed by the chart or external (`redis.host`); required by appointments, notifications and realtime-gateway |
| `kafka.enabled` | Uses Kafka (default), deployed by the chart or external (`kafka.host`); required by notifications and realtime-gateway |
| `ingress.enabled` | Exposes `api-gateway` through an Ingress |
| `grpc.enabled` | Switches internal service calls to gRPC and exposes gRPC ports on the customers, visits and vets Services |

Example with MySQL and an Ingress:

```bash
helm install petclinic ./charts/petclinic -n petclinic --create-namespace \
  --set postgresql.enabled=false --set mysql.enabled=true --set-string mysql.password=petclinic,mysql.rootPassword=root \
  --set ingress.enabled=true --set ingress.host=petclinic.example.com
```

See the [chart README](charts/petclinic/README.md) for all the values, examples, limits and troubleshooting.

## Understanding the Spring Petclinic application

[See the presentation of the Spring Petclinic Framework version](http://fr.slideshare.net/AntoineRey/spring-framework-petclinic-sample-application)

[A blog post introducing the Spring Petclinic Microsevices](http://javaetmoi.com/2018/10/architecture-microservices-avec-spring-cloud/) (french language)

You can then access petclinic here: http://localhost:8080/

## Microservices Overview

This project consists of several microservices:
- **Customers Service**: Manages customer data (read for any authenticated role, changes for `ADMIN`).
- **Vets Service**: Handles administrator/vet login, the veterinarian directory and veterinarian registration by `ADMIN`.
- **Visits Service**: Manages pet visit records (requires an authenticated user).
- **Appointments Service**: Books appointments with distributed Redis slot holds and publishes appointment events.
- **Notifications Service**: Consumes Kafka business events, stores notifications and schedules reminders in Redis.
- **Realtime Gateway Service**: Consumes Kafka appointment events, fans them out through Redis Pub/Sub and pushes veterinarian schedule changes to the browser over an authenticated WebSocket.
- **GenAI Service**: Provides a chatbot interface to the application.
- **API Gateway**: Routes client requests to the appropriate services.
- **Config Server**: Centralized configuration management for all services.
- **Discovery Server**: Eureka-based service registry.

Each service has its own specific role and communicates via REST APIs, with optional gRPC for internal service-to-service calls (`PETCLINIC_GRPC_ENABLED`, disabled by default), except the live schedule updates of realtime-gateway-service over WebSocket (`/api/realtime/ws` through api-gateway); the schedule itself is still fetched from REST. Redis holds ephemeral shared state (appointment slot holds, schedule cache, notification dedupe, reminders, rate limits and the realtime schedule change fan-out). Kafka carries durable business events (`OwnerCreated`, `PetCreated`, `VisitCreated`, `AppointmentBooked`, `AppointmentCancelled`) from transactional outboxes to notifications-service and realtime-gateway-service with at-least-once delivery.


![Spring Petclinic Microservices screenshot](docs/application-screenshot.png)


**Architecture diagram of the Spring Petclinic Microservices**

![Spring Petclinic Microservices architecture](docs/microservices-architecture-diagram.jpg)

## API documentation (Swagger UI and Scalar)

Every business service publishes an OpenAPI 3 document with up-to-date endpoint descriptions, request/response schemas, validation rules and error responses (powered by springdoc-openapi 3.3.0). The same OpenAPI document is rendered by both **Swagger UI** (`/swagger-ui.html`) and **Scalar** (`/scalar`); the raw document is available at `/v3/api-docs` (JSON) and `/v3/api-docs.yaml` (YAML). All OpenAPI descriptions and gRPC proto comments are written in Russian.

API Gateway also serves a unified Russian-language documentation navigation page at http://localhost:8080/docs that links Swagger UI, Scalar, OpenAPI JSON/YAML and grpcui for every service.

The table below lists the default ports used by `docker-compose.yml` and the Helm chart:

| Service | Port | Swagger UI | Scalar | OpenAPI JSON |
|---|---|---|---|---|
| API Gateway | 8080 | http://localhost:8080/swagger-ui.html | http://localhost:8080/scalar | http://localhost:8080/v3/api-docs |
| Customers Service | 8081 | http://localhost:8081/swagger-ui.html | http://localhost:8081/scalar | http://localhost:8081/v3/api-docs |
| Visits Service | 8082 | http://localhost:8082/swagger-ui.html | http://localhost:8082/scalar | http://localhost:8082/v3/api-docs |
| Vets Service | 8083 | http://localhost:8083/swagger-ui.html | http://localhost:8083/scalar | http://localhost:8083/v3/api-docs |
| GenAI Service | 8084 | http://localhost:8084/swagger-ui.html | http://localhost:8084/scalar | http://localhost:8084/v3/api-docs |
| Appointments Service | 8085 | http://localhost:8085/swagger-ui.html | http://localhost:8085/scalar | http://localhost:8085/v3/api-docs |
| Notifications Service | 8086 | http://localhost:8086/swagger-ui.html | http://localhost:8086/scalar | http://localhost:8086/v3/api-docs |
| Realtime Gateway Service | 8087 | http://localhost:8087/swagger-ui.html | http://localhost:8087/scalar | http://localhost:8087/v3/api-docs |

When services are started locally without Docker they use a random port (see the Eureka Dashboard); all documentation paths are the same.

Notes:
- Public traffic goes through the API Gateway, which strips the `/api/<service>` prefix before forwarding: `/api/customer/**` → customers-service, `/api/vet/**` → vets-service, `/api/visit/**` → visits-service, `/api/appointment/**` → appointments-service, `/api/notification/**` → notifications-service, `/api/genai/**` → genai-service and `/api/realtime/**` → realtime-gateway-service. The service-level OpenAPI documents describe paths as they are served by each service (without the gateway prefix).
- The API Gateway document describes gateway-specific endpoints (`/api/gateway/owners/{ownerId}`, `/fallback`) and the routing/fallback rules; each backend service's document contains the full endpoint schemas.
- Every OpenAPI document declares the `bearerAuth` HTTP bearer security scheme (except the public `POST /auth/login` in vets-service, which has no security requirement). In Swagger UI and Scalar click **Authorize** and paste the token into `bearerAuth`; authorization is persisted (`springdoc.swagger-ui.persist-authorization` and `scalar.persist-auth`).
- Realtime Gateway Service has no REST endpoints: its OpenAPI document describes the WebSocket protocol at `/ws` (proxied as `/api/realtime/ws`), including authentication, client commands, subscription limits, push messages and error codes.
- Config Server, Discovery Server and Admin Server are infrastructure services without business APIs and do not serve Swagger/Scalar.

### Authentication and roles

PetClinic supports two roles, `ADMIN` and `VET`, with stateless HMAC-SHA256 bearer tokens shared by all services. Demo accounts (also shown on the login page):

| Username | Password | Role | `vetId` |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | `null` |
| `jamescarter` | `vet123` | `VET` | `1` |

Log in through the API Gateway (`POST /api/vet/auth/login`, the only public `/api/**` route; directly in vets-service it is `POST /auth/login`). Username matching is case-insensitive and trims surrounding whitespace:

```bash
curl -s -X POST http://localhost:8080/api/vet/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}'
```

The response contains `token`, `username`, `role`, `vetId` (only for `VET`), `firstName` and `lastName`. Pass the token in the `Authorization: Bearer <token>` header. Tokens are valid for `PETCLINIC_TOKEN_TTL_MINUTES` minutes (480 by default) and are signed with `PETCLINIC_JWT_SECRET`, which must be the same in every service. `GET /api/vet/auth/me` returns the current user decoded from the token.

Public paths without a token are `POST /api/vet/auth/login` and the operational/documentation paths (`/actuator/**`, `/v3/api-docs/**`, `/swagger-ui/**`, `/scalar/**`, `/docs`, `/error`), plus the gateway's static frontend and the internal `/fallback`. The gateway checks the token for all other `/api/**` requests and forwards the `Authorization` header downstream. A missing, invalid or expired token returns `401 Unauthorized` with `{"error":"unauthorized","message":"Authentication required."}`; insufficient permissions return `403 Forbidden`.

Role and ownership rules:

| Service (gateway prefix) | Read (`GET`/`HEAD`) | Write (`POST`/`PUT`/`DELETE`) |
|---|---|---|
| Vets Service (`/api/vet`) | Any authenticated user: `/auth/me`, `/vets`, `/specialties` | `POST /vets` — `ADMIN` only: register a veterinarian |
| Customers Service (`/api/customer`) | Any authenticated user | `ADMIN` only; `VET` gets `403` |
| Visits Service (`/api/visit`) | Any authenticated user | Any authenticated user (no per-vet restriction) |
| Appointments Service (`/api/appointment`) | Any authenticated user: schedule and appointment | `ADMIN` — any schedule; `VET` — only their own schedule and appointments (`vetId` from the token), otherwise `403` |
| Notifications Service (`/api/notification`) | `/unread-count` | `VET` sees and marks as read only notifications of their own scope; `ADMIN` uses the shared feed. The scope is derived from the token and cannot be changed with request parameters |
| GenAI Service (`/api/genai`) | — | Any authenticated user through the API Gateway; the service has no auth filter of its own, so call it only through the gateway |
| Realtime Gateway (`/api/realtime`) | — | WebSocket `/api/realtime/ws` requires a token: in browsers pass `?token=<token>` (the gateway converts it into `Authorization`), direct connections may also use `Authorization: Bearer <token>`. Any authenticated user may subscribe to any veterinarian's schedule. Without a valid token the gateway returns `401` and the service rejects the handshake with `401` or closes non-authenticated sessions with `1008 POLICY_VIOLATION` |

Administrators can register a new veterinarian with `POST /vets` in vets-service (`POST /api/vet/vets` through the API Gateway), passing `firstName`, `lastName` and optional `specialtyIds` (unknown ids are ignored). The service generates a unique username from the transliterated first and last name (up to 60 characters, numeric suffix on collisions) and a random 6-character `[A-Za-z0-9]` password. Both are returned once in the response; the database stores only a PBKDF2 hash of the password.

### gRPC Web UI (grpcui)

The gRPC services are documented with a [grpcui](https://github.com/fullstorydev/grpcui) web UI, which works like Swagger UI: it lists services, methods, request/response messages and lets you invoke calls. Descriptions come from the comments in the `.proto` files in `spring-petclinic-grpc-contracts/src/main/proto`.

gRPC servers are started only when `PETCLINIC_GRPC_ENABLED=true`. With that flag set, start the stack with the `grpc-ui` Compose profile (the UI containers retry until the gRPC server is listening):

```bash
PETCLINIC_GRPC_ENABLED=true docker compose --profile grpc-ui up -d
```

| gRPC service | gRPC address in Compose | grpcui URL |
|---|---|---|
| `petclinic.customers.v1.CustomersService` | `customers-service:9095` (host `localhost:9095`) | http://localhost:8095 |
| `petclinic.visits.v1.VisitsService` | `visits-service:9096` (host `localhost:9096`) | http://localhost:8096 |
| `petclinic.vets.v1.VetsService` | `vets-service:9097` (host `localhost:9097`) | http://localhost:8097 |

Notes:
- The grpcui containers mount the `.proto` sources, so the UI includes comments from the contracts. Server reflection is also enabled, so tools such as `grpcurl` or grpcui without `-proto` can discover the same services.
- Without the `grpc-ui` profile the grpcui containers are not started; without `PETCLINIC_GRPC_ENABLED=true` they cannot connect to the gRPC servers.
- gRPC is used only for internal service-to-service calls; public REST APIs, Swagger UI and Scalar remain unchanged.
- gRPC endpoints have no authentication or role checks of their own: roles and bearer tokens are enforced on the REST/API Gateway boundary. Keep gRPC ports and grpcui on a trusted network and do not expose them publicly.

## Integrating the Spring AI Chatbot

Spring Petclinic integrates a Chatbot that allows you to interact with the application in a natural language. Here are some examples of what you could ask:

1. Please list the owners that come to the clinic.
2. Are there any vets that specialize in surgery?
3. Is there an owner named Betty?
4. Which owners have dogs?
5. Add a dog for Betty. Its name is Moopsie.
6. Create a new owner.

![Screenshot of the chat dialog](docs/spring-ai.png)

This `spring-petclinic-genai-service` microservice currently supports **OpenAI** (default) or **Azure's OpenAI** as the LLM provider.
In order to start the microservice, perform the following steps:

1. Decide which provider you want to use. The `spring-ai-starter-model-openai` dependency supports both **OpenAI** (default) and **Azure OpenAI / Microsoft Foundry**.
2. Create an OpenAI API key or an Azure OpenAI resource in your Azure Portal.
   Refer to the [OpenAI's quickstart](https://platform.openai.com/docs/quickstart) or [Azure's documentation](https://learn.microsoft.com/en-us/azure/ai-services/openai/) for further information on how to obtain these.
   If you don't have your own OpenAI API key, don't worry!
   You can temporarily use the `demo` key, which OpenAI provides free of charge for demonstration purposes.
   This `demo` key has a quota, is limited to the `gpt-4o-mini` model, and is intended solely for demonstration use.
   With your own OpenAI account, you can test the `gpt-4o` model by modifying the `model` (or `microsoft-deployment-name` for Azure OpenAI) property of the `application.yml` file.
3. Export your API key (and endpoint for Azure OpenAI) as environment variables:
    * either OpenAI:
    ```bash
    export OPENAI_API_KEY="your_api_key_here"
    ```
    * or Azure OpenAI (after uncommenting `base-url`, `microsoft-foundry` and `microsoft-deployment-name` in `application.yml`):
    ```bash
    export AZURE_OPENAI_ENDPOINT="https://your_resource.openai.azure.com"
    export OPENAI_API_KEY="your_api_key_here"
    ```

## In case you find a bug/suggested improvement for Spring Petclinic Microservices

Our issue tracker is available here: https://github.com/spring-petclinic/spring-petclinic-microservices/issues

## Database configuration

In its default configuration, Petclinic uses PostgreSQL for `customers-service`, `vets-service`,
`visits-service` and `appointments-service`: the `db/postgresql/{schema,data}.sql` scripts create and populate the tables at
startup. HSQLDB remains the database of the unit tests only: its driver is a test dependency and is
not in the images. The PostgreSQL JDBC driver and the MySQL Connector/J are already included in the
`pom.xml` files.

### Start a PostgreSQL database

You may start a PostgreSQL database with docker:

```
docker run -e POSTGRES_DB=petclinic -e POSTGRES_USER=petclinic -e POSTGRES_PASSWORD=petclinic -p 5432:5432 postgres:17
```
or download and install PostgreSQL, which can be found here: https://www.postgresql.org/download/

The services connect to `localhost:5432/petclinic` with the `petclinic` user and password by default.
Set `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD` to point
them to another server: the database is chosen from outside the images, with environment variables,
without rebuilding them. `docker-compose.yml` deploys a `postgres-server` service and gives these
variables to the three services; the Helm chart sets it with the `postgresql.*` values (`postgresql.host`
reaches an existing server).

By default, at startup, database schema will be created and data will be populated.
You may also manually create the PetClinic database and data by executing the `"db/postgresql/{schema,data}.sql"`
scripts of each microservice.

### Use the Spring 'mysql' profile instead

To use MySQL, add the `mysql` Spring profile to the active profiles (`--spring.profiles.active=mysql`
as program argument, or `SPRING_PROFILES_ACTIVE=docker,mysql,elk` in Docker; keep `elk` to send the logs
to Logstash) and point `MYSQL_HOST`,
`MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER` and `MYSQL_PASSWORD` to the server (`localhost:3306` with the
`root`/`petclinic` credentials by default). The `db/mysql/{schema,data}.sql` scripts then replace those
of PostgreSQL. With the Helm chart, set `mysql.enabled=true` and `postgresql.enabled=false`, or
`mysql.host` for an existing server.

You may start a MySql database with docker:

```
docker run -e MYSQL_ROOT_PASSWORD=petclinic -e MYSQL_DATABASE=petclinic -p 3306:3306 mysql:8.4.5
```
or download and install the MySQL database (e.g., MySQL Community Server 8.4.5 LTS), which can be found here: https://dev.mysql.com/downloads/

By default, at startup, database schema will be created and data will be populated.
You may also manually create the PetClinic database and data by executing the `"db/mysql/{schema,data}.sql"` scripts of each microservice.

## Custom metrics monitoring

Grafana and Prometheus are included in the `docker-compose.yml` configuration, and the public facing applications
have been instrumented with [MicroMeter](https://micrometer.io) to collect JVM and custom business metrics.

A JMeter load testing script is available to stress the application and generate metrics: [petclinic_test_plan.jmx](spring-petclinic-api-gateway/src/test/jmeter/petclinic_test_plan.jmx)

![Grafana metrics dashboard](docs/grafana-custom-metrics-dashboard.png)

### Using Prometheus

* Prometheus can be accessed from your local machine at http://localhost:9091

### Using Grafana with Prometheus

* An anonymous access and a Prometheus datasource are setup.
* A `Spring Petclinic Metrics` Dashboard is available at the URL http://localhost:3030/d/69JXeR0iw/spring-petclinic-metrics.
You will find the JSON configuration file here: [docker/grafana/dashboards/grafana-petclinic-dashboard.json]().
* You may create your own dashboard or import the [Micrometer/SpringBoot dashboard](https://grafana.com/dashboards/4701) via the Import Dashboard menu item.
The id for this dashboard is `4701`.

### Custom metrics
Spring Boot registers a lot number of core metrics: JVM, CPU, Tomcat, Logback... 
The Spring Boot auto-configuration enables the instrumentation of requests handled by Spring MVC.
All those three REST controllers `OwnerResource`, `PetResource` and `VisitResource` have been instrumented by the `@Timed` Micrometer annotation at class level.

* `customers-service` application has the following custom metrics enabled:
  * @Timed: `petclinic.owner`
  * @Timed: `petclinic.pet`
* `visits-service` application has the following custom metrics enabled:
  * @Timed: `petclinic.visit`
* `appointments-service` application has the following custom metrics enabled:
  * @Timed: `petclinic.appointment`
* `notifications-service` application has the following custom metrics enabled:
  * @Timed: `petclinic.notification`
* `realtime-gateway-service` application has the following custom metrics enabled:
  * Counters: `petclinic.realtime.events.consumed`, `petclinic.realtime.events.ignored`, `petclinic.realtime.messages.delivered`, `petclinic.realtime.errors`
  * Gauges: `petclinic.realtime.sessions`, `petclinic.realtime.subscriptions`

## Centralized logging with ELK

Elasticsearch, Logstash and Kibana are included in `docker-compose.yml`:

* Elasticsearch - http://localhost:9200
* Logstash - localhost:5000 (TCP input, JSON lines)
* Kibana - http://localhost:5601

Every service has a `logback-spring.xml` that keeps the console and file appenders and, when the
`elk` Spring profile is active, adds a `LogstashTcpSocketAppender` encoded with
[`logstash-logback-encoder`](https://github.com/logstash/logstash-logback-encoder). The destination
defaults to `logstash-server:5000` and can be changed with `LOGSTASH_HOST` and `LOGSTASH_PORT`.
Activities of the services are logged as well: for example customers create/update owners and pets,
visits save visits, vets return the list of vets, api-gateway fetches owner details and logs
circuit-breaker fallbacks, and genai-service logs chat requests and vector store initialization.

* With `docker-compose.yml`, the services run with `SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-docker,elk}`,
  so they send their logs to Logstash by default. Set `SPRING_PROFILES_ACTIVE=docker` to disable sending
  them, or include `elk` in your own value (for example `docker,mysql,elk`).
* With `./scripts/run_all.sh`, the infrastructure starts the ELK components too, and the Java applications
  run on the host with `SPRING_PROFILES_INCLUDE=elk` and `LOGSTASH_HOST=localhost`.
* With the Helm chart, set `elk.enabled=true`: the chart deploys the three components and appends `elk`
  to the active profiles of the services.

Logstash writes the events to the daily indices `petclinic-logs-YYYY.MM.dd` of Elasticsearch and adds a
`service` field from each service's `spring.application.name`.

To read the logs in Kibana, open http://localhost:5601 and create a data view (Stack Management ->
Data Views) with the index pattern `petclinic-logs-*` and the time field `@timestamp`. You can also
create it through the Kibana API once Kibana is ready:

```bash
curl -X POST http://localhost:5601/api/data_views/data_view \
  -H 'kbn-xsrf: true' -H 'Content-Type: application/json' \
  -d '{"data_view":{"title":"petclinic-logs-*","name":"PetClinic logs","timeFieldName":"@timestamp"}}'
```

## Looking for something in particular?

| Spring Cloud components         | Resources  |
|---------------------------------|------------|
| Configuration server            | [Config server properties](spring-petclinic-config-server/src/main/resources/application.yml) and [Configuration repository](charts/petclinic/files/config-repo/application.yml) |
| Service Discovery               | [Eureka server](spring-petclinic-discovery-server) and [Service discovery client](spring-petclinic-vets-service/src/main/java/org/springframework/samples/petclinic/vets/VetsServiceApplication.java) |
| API Gateway                     | [Spring Cloud Gateway starter](spring-petclinic-api-gateway/pom.xml) and [Routing configuration](/spring-petclinic-api-gateway/src/main/resources/application.yml) |
| Docker Compose                  | [Spring Boot with Docker guide](https://spring.io/guides/gs/spring-boot-docker/) and [docker-compose file](docker-compose.yml) |
| Circuit Breaker                 | [Resilience4j fallback method](spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/boundary/web/ApiGatewayController.java)  |
| Grafana / Prometheus Monitoring | [Micrometer implementation](https://micrometer.io/), [Spring Boot Actuator Production Ready Metrics] |
| Centralized logging / ELK | [Logstash pipeline](docker/logstash/pipeline/logstash.conf), [Logback configuration](spring-petclinic-customers-service/src/main/resources/logback-spring.xml) |
| Redis / Kafka | [appointments-service](spring-petclinic-appointments-service/src/main/java/org/springframework/samples/petclinic/appointments/service/SlotHoldStore.java), [notifications-service](spring-petclinic-notifications-service/src/main/java/org/springframework/samples/petclinic/notifications/service/NotificationService.java), [realtime-gateway-service](spring-petclinic-realtime-gateway-service/src/main/java/org/springframework/samples/petclinic/realtime/service/AppointmentEventConsumer.java) |
| WebSocket | [realtime-gateway-service](spring-petclinic-realtime-gateway-service/src/main/java/org/springframework/samples/petclinic/realtime/web/ScheduleWebSocketHandler.java), [browser client](spring-petclinic-api-gateway/src/main/resources/static/scripts/api/realtime.js) |

| Front-end module   | Files                                                                                                                                                                                                 |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Maven build        | [Maven dependencies for Vue, Vue Router, Bootstrap, DOMPurify, and Marked](spring-petclinic-api-gateway/pom.xml). Maven packages the frontend; no Node.js, NPM, or maven-frontend-plugin is required. |
| Vue JS             | [Standalone Vue modules](spring-petclinic-api-gateway/src/main/resources/static/scripts/main.js) use runtime templates and native browser imports in no-build mode.                                    |
| Vue Router         | [Client-side routes](spring-petclinic-api-gateway/src/main/resources/static/scripts/router.js) use browser history for all application screens.                                                        |
| Static entry point | [HTML host page](spring-petclinic-api-gateway/src/main/resources/static/index.html) mounts the Vue application and loads local WebJar assets.                                                         |

## Pushing to a Docker registry

Docker images for `linux/amd64` and `linux/arm64` platforms are published into DockerHub 
in the [springcommunity](https://hub.docker.com/u/springcommunity) organization.
They are automatically built and pushed by the [Publish Docker images](.github/workflows/docker-publish.yml) GitHub workflow
each time a GitHub release is published. Each image is tagged with the release version (`<version>`) and `latest`.
You can pull an image:
```bash
docker pull springcommunity/spring-petclinic-config-server:latest
```
You may prefer to build then push images to your own Docker registry.

To tag the images built locally with a specific version, set the `docker.image.tag` property (default: `latest`), 
for example `-Ddocker.image.tag=<version>`.

### Choose your Docker registry

You need to define your target Docker registry.
Make sure you're already logged in by running `docker login <endpoint>` or `docker login` if you're just targeting Docker hub.

Setup the `REPOSITORY_PREFIX` env variable to target your Docker registry.
If you're targeting Docker hub, simple provide your username, for example:
```bash
export REPOSITORY_PREFIX=springcommunity
```

For other Docker registries, provide the full URL to your repository, for example:
```bash
export REPOSITORY_PREFIX=harbor.myregistry.com/petclinic
```

To push Docker image for the `linux/amd64` and the `linux/arm64` platform to your own registry, please use the command line:
```bash
mvn clean install -Dmaven.test.skip -P buildDocker -Ddocker.image.prefix=${REPOSITORY_PREFIX} -Dcontainer.build.extraarg="--push" -Dcontainer.platform="linux/amd64,linux/arm64"
```

The `scripts/pushImages.sh` and `scripts/tagImages.sh` shell scripts could also be used once you build your image with the `buildDocker` maven profile.
The `scripts/tagImages.sh` requires to declare the `VERSION` env variable.

## Compiling the CSS

There is a `petclinic.css` in `spring-petclinic-api-gateway/src/main/resources/static/css`.
It was generated from the `petclinic.scss` source, combined with the [Bootstrap](https://getbootstrap.com/) library.
If you make changes to the `scss`, or upgrade Bootstrap, you will need to re-compile the CSS resources
using the Maven profile `css` of the `spring-petclinic-api-gateway`module.
```bash
cd spring-petclinic-api-gateway
mvn generate-resources -P css
```

## Interesting Spring Petclinic forks

The Spring Petclinic `main` branch in the main [spring-projects](https://github.com/spring-projects/spring-petclinic)
GitHub org is the "canonical" implementation, currently based on Spring Boot and Thymeleaf.

This [spring-petclinic-microservices](https://github.com/spring-petclinic/spring-petclinic-microservices/) project is one of the [several forks](https://spring-petclinic.github.io/docs/forks.html) 
hosted in a special GitHub org: [spring-petclinic](https://github.com/spring-petclinic).
If you have a special interest in a different technology stack
that could be used to implement the Pet Clinic then please join the community there.


## Contributing

The [issue tracker](https://github.com/spring-petclinic/spring-petclinic-microservices/issues) is the preferred channel for bug reports, features requests and submitting pull requests.

For pull requests, editor preferences are available in the [editor config](.editorconfig) for easy use in common text editors. Read more and download plugins at <http://editorconfig.org>.

[Spring Boot Actuator Production Ready Metrics]: https://docs.spring.io/spring-boot/docs/current/reference/html/production-ready-metrics.html

## Supported by

[![JetBrains logo](https://resources.jetbrains.com/storage/products/company/brand/logos/jetbrains.svg)](https://jb.gg/OpenSourceSupport)

# Distributed Image Processing System

A distributed microservices system for image capture, processing, storage, and classification using a quorum-based replication strategy.

## Quick Start

```bash
# Build and start all services
docker compose up --build -d
```

```bash
# View logs
docker compose logs -f
```

```bash
# Stop all services
docker compose down
```

## Table of Contents

- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Starting the System](#starting-the-system)
- [Service Access Points](#service-access-points)
- [Architecture Overview](#architecture-overview)
- [Service Communication Flow](#service-communication-flow)

## Prerequisites

- Docker and Docker Compose
- Maven 3.8+ (for building Java services)
- Java 21 (for local development)
- Python 3.10+ (for local development)

## Configuration

### Environment Variables

All configuration parameters are defined in a `.env` file in the project root. The following environment variables are used:

#### Infrastructure Services
- `ENVFILE_RABBITMQ_HOST`, `ENVFILE_RABBITMQ_PORT`, `ENVFILE_RABBITMQ_MANAGEMENT_PORT`
- `ENVFILE_RABBITMQ_USER`, `ENVFILE_RABBITMQ_PASSWORD`, `ENVFILE_RABBITMQ_VHOST`
- `ENVFILE_MOSQUITTO_HOST`, `ENVFILE_MOSQUITTO_PORT`
- `ENVFILE_MONGODB_HOST`, `ENVFILE_MONGODB_PORT`, `ENVFILE_MONGODB_USER`, `ENVFILE_MONGODB_PASSWORD`
- `ENVFILE_REDIS_HOST`, `ENVFILE_REDIS_PORT`, `ENVFILE_REDIS_PASSWORD`
- `ENVFILE_MINIO_HOST`, `ENVFILE_MINIO_S3_API_PORT`, `ENVFILE_MINIO_S3_CONSOLE_PORT`
- `ENVFILE_MINIO_USER`, `ENVFILE_MINIO_PASSWORD`, `ENVFILE_MINIO_MODEL_BUCKET`
- `ENVFILE_H2_HOST`, `ENVFILE_H2_PORT`, `ENVFILE_H2_WEB_PORT`

#### Service Hosts and Ports
- `ENVFILE_SENSOR_SERVICE_HOST`
- `ENVFILE_IMAGE_REGISTRY_SERVICE_HOST`, `ENVFILE_IMAGE_REGISTRY_SERVICE_PORT`
- `ENVFILE_METADATA_SERVICE_HOST`, `ENVFILE_METADATA_SERVICE_PORT`
- `ENVFILE_STORAGE_QUERY_SERVICE_HOST`, `ENVFILE_STORAGE_QUERY_SERVICE_PORT`
- `ENVFILE_DISCOVERY_SERVER_HOST`, `ENVFILE_DISCOVERY_SERVER_PORT`
- `ENVFILE_API_GATEWAY_HOST`, `ENVFILE_API_GATEWAY_PORT`
- `ENVFILE_FRONTEND_PORT`

#### RabbitMQ Queue Names
- `ENVFILE_RABBITMQ_QUEUE_NAME_INFERENCE_SERVICE_ASYNC_CLASSIFY`
- `ENVFILE_RABBITMQ_QUEUE_NAME_QUORUM_MANAGER_ASYNC_STORE_IMAGE`
- `ENVFILE_RABBITMQ_QUEUE_NAME_METADATA_SERVICE_ASYNC_UPDATE_LABEL`
- `ENVFILE_RABBITMQ_QUEUE_NAME_QUORUM_MANAGER_ASYNC_ADD_HASH`
- `ENVFILE_RABBITMQ_EXCHANGE_NAME`

### Configuration Files

- **`compose.yml`**: Docker Compose configuration for all services
- **`.env`**: Environment variables (create from template if needed)
- **Service-specific configs**:
  - `image-registry-service/src/main/resources/application.yml`
  - `metadata-service/src/main/resources/application.yml`
  - `storage-query-service/src/main/resources/application.yml`
  - `sensor-service/requirements.txt`
  - `inference-service/requirements.txt`

## Starting the System

### Start All Services

```bash
# Start all services in detached mode
docker compose up -d
```

```bash
# Or with build (if you made changes)
docker compose up --build -d
```

```bash
# View logs
docker compose logs -f
```

```bash
# View logs for specific service
docker compose logs -f image-registry-service
```

### Start Order

Services start in the following order based on dependencies:

1. **Infrastructure**: RabbitMQ, Mosquitto, MongoDB, Redis, MinIO, H2
2. **Discovery Server**: Eureka service discovery
3. **Quorum Manager Instances**: Two instances for replication
4. **Metadata Service**: Database service
5. **Image Registry Service**: MQTT listener and message router
6. **Inference Service**: Model uploader, then inference workers (3 replicas)
7. **Storage Query Service**: API service
8. **API Gateway**: Gateway service
9. **Frontend**: Web interface
10. **Sensor Service**: Image capture and publishing

### Stop the System

```bash
# Stop all services
docker compose down
```

```bash
# Stop and remove volumes
docker compose down -v
```

## Service Access Points

### Web Interfaces

- **Frontend**: `http://localhost:${ENVFILE_FRONTEND_PORT}`
- **RabbitMQ Management**: `http://localhost:${ENVFILE_RABBITMQ_MANAGEMENT_PORT}`
  - Username: `${ENVFILE_RABBITMQ_USER}`
  - Password: `${ENVFILE_RABBITMQ_PASSWORD}`
- **MinIO Console**: `http://localhost:${ENVFILE_MINIO_S3_CONSOLE_PORT}`
  - Username: `${ENVFILE_MINIO_USER}`
  - Password: `${ENVFILE_MINIO_PASSWORD}`
- **H2 Database Console**: `http://localhost:${ENVFILE_H2_WEB_PORT}`
- **Eureka Discovery**: `http://localhost:${ENVFILE_DISCOVERY_SERVER_PORT}`

### REST APIs

- **Image Registry Service**: `http://localhost:${ENVFILE_IMAGE_REGISTRY_SERVICE_PORT}`
- **Metadata Service**: `http://localhost:${ENVFILE_METADATA_SERVICE_PORT}`
  - API: `http://localhost:${ENVFILE_METADATA_SERVICE_PORT}/api/v1/metadata`
- **Storage Query Service**: `http://localhost:${ENVFILE_STORAGE_QUERY_SERVICE_PORT}`
- **API Gateway**: `http://localhost:${ENVFILE_API_GATEWAY_PORT}`
- **Quorum Manager Instance 1**: `http://localhost:8080`
- **Quorum Manager Instance 2**: `http://localhost:8086`

### Message Brokers

- **MQTT Broker (Mosquitto)**: `tcp://localhost:${ENVFILE_MOSQUITTO_PORT}`
- **RabbitMQ**: `amqp://localhost:${ENVFILE_RABBITMQ_PORT}`

### Databases

- **MongoDB**: `mongodb://${ENVFILE_MONGODB_USER}:${ENVFILE_MONGODB_PASSWORD}@localhost:${ENVFILE_MONGODB_PORT}`
- **Redis**: `redis://:${ENVFILE_REDIS_PASSWORD}@localhost:${ENVFILE_REDIS_PORT}`
- **H2 Database**: `jdbc:h2:tcp://localhost:${ENVFILE_H2_PORT}/quorumdb`

## Architecture Overview

![Architecture Overview](Architecture.png)

The system consists of the following microservices:

### Core Services

1. **Sensor Service** (Python/FastAPI)
   - Captures images from dataset
   - Compresses images based on bandwidth conditions
   - Publishes sensor events via MQTT

2. **Image Registry Service** (Java/Spring Boot)
   - Listens to MQTT for sensor events
   - Registers metadata synchronously with Metadata Service
   - Publishes images to RabbitMQ for async processing

3. **Metadata Service** (Java/Spring Boot)
   - Stores image metadata in MongoDB
   - Receives hash updates from Quorum Manager
   - Receives label updates from Inference Service
   - Provides REST API for metadata queries

4. **Inference Service** (Python)
   - Consumes images from RabbitMQ
   - Classifies images using CNN model
   - Publishes classification labels to Metadata Service

5. **Quorum Manager** (Java/Spring Boot, 2 instances)
   - Receives images from RabbitMQ
   - Replicates images to MinIO storage (quorum-based)
   - Computes SHA-256 hashes
   - Publishes hash updates to Metadata Service

6. **Storage Query Service** (Java/Spring Boot)
   - Aggregates data from Metadata Service and Quorum Manager
   - Provides unified REST API for frontend
   - Handles image retrieval with corruption detection

7. **API Gateway** (Java/Spring Cloud Gateway)
   - Routes requests to appropriate services
   - Provides single entry point for frontend

8. **Frontend** (Angular)
   - Web interface for viewing images and metadata
   - User and admin dashboards

### Infrastructure Services

- **RabbitMQ**: Message broker for async communication
- **Mosquitto**: MQTT broker for sensor events
- **MongoDB**: Metadata storage
- **Redis**: Cache for quorum manager
- **MinIO**: Object storage for images
- **H2**: Database for quorum manager metadata
- **Eureka**: Service discovery

## Service Communication Flow

### Communication Patterns

- **MQTT** (Pub/Sub):
  - Sensor Service → Image Registry Service: `sensor.captured` topic

- **HTTP/REST** (Synchronous):
  - Image Registry Service → Metadata Service: Register metadata
  - Frontend → Storage Query Service: Query images and metadata
  - Storage Query Service → Metadata Service: Get metadata
  - Storage Query Service → Quorum Manager: Get images

- **RabbitMQ** (Async Message Queues):
  - Image Registry Service → Inference Service: `registry.inference.classify` queue
  - Image Registry Service → Quorum Manager: `registry.quorum.store.image` queue
  - Inference Service → Metadata Service: `inference.metadata.update.label` queue
  - Quorum Manager → Metadata Service: `quorum.metadata.add.hash` queue

### Data Flow

1. **Image Capture**: Sensor Service captures and compresses images, publishes to MQTT
2. **Registration**: Image Registry Service receives MQTT event, registers metadata
3. **Async Processing**: Image forwarded to Inference Service and Quorum Manager via RabbitMQ
4. **Classification**: Inference Service classifies image, updates metadata
5. **Storage**: Quorum Manager replicates image to MinIO, computes hash
6. **Completion**: Hash published to Metadata Service, status set to READY
7. **Query**: Frontend queries Storage Query Service, which aggregates data from Metadata Service and Quorum Manager

## Troubleshooting

### Common Issues

1. **Services not starting**: Check dependencies in `compose.yml` and ensure infrastructure services are healthy
2. **MQTT connection issues**: Verify Mosquitto is running and accessible
3. **RabbitMQ connection issues**: Check RabbitMQ management console and queue configurations
4. **Database connection issues**: Verify MongoDB, Redis, and H2 are accessible with correct credentials

### View Logs

```bash
# All services
docker compose logs -f
```

```bash
# Specific service
docker compose logs -f image-registry-service
```

```bash
# Last 100 lines
docker compose logs --tail=100 image-registry-service
```

## Development

### Local Development

For local development without Docker:

```bash
# Start infrastructure services: RabbitMQ, Mosquitto, MongoDB, Redis, MinIO, H2
docker compose up -d rabbitmq mosquitto mongodb redis minio h2
```

```bash
# Run Java services individually
cd image-registry-service && mvn spring-boot:run
```

```bash
cd metadata-service && mvn spring-boot:run
```

```bash
cd storage-query-service && mvn spring-boot:run
```

```bash
# Run Python services individually
cd sensor-service && python -m uvicorn app:app --host 0.0.0.0 --port 8081
```

```bash
cd inference-service && python src/main.py
```

### Rebuilding Services

```bash
# Rebuild specific service
docker compose build <service-name>
```

```bash
# Rebuild and restart
docker compose up --build -d <service-name>
```

```bash
# Example: Rebuild and restart image-registry-service
docker compose up --build -d image-registry-service
```


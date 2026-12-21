# RagCore Backend

RagCore Backend is a Spring Boot 3.5 REST API for repository-based retrieval-augmented generation. It manages repository ingestion, JWT-authenticated chat history, Redis-backed daily quotas, and communication with a separate AI service and Kafka ingestion worker.

## Features

- OAuth2 JWT authentication
- Repository registration and ownership enforcement
- Asynchronous repository ingestion through Kafka
- Repository ingestion status updates
- Q&A requests through an internal AI service
- Chat message and source persistence
- Redis-based daily question limits
- CORS configuration for a frontend application
- MySQL persistence through MyBatis

## Technology Stack

- Java 21
- Spring Boot 3.5.12
- Spring Web
- Spring Security OAuth2 Resource Server
- MyBatis
- MySQL
- Redis
- Apache Kafka
- Maven Wrapper

## Architecture

```text
Client
  |
  | Bearer JWT
  v
RagCore Spring Boot API
  |-- MySQL: repositories and chat_messages
  |-- Redis: daily ask quotas
  |-- Kafka: repository ingestion requests/status
  `-- FastAPI AI service: /ask
```

Repository ingestion is asynchronous:

1. `POST /api/repos` creates a repository with status `INDEXING`.
2. Spring Boot publishes an event to `repo.ingest.requested`.
3. The external ingestion worker clones and indexes the repository.
4. The worker publishes a status event to `repo.ingest.status`.
5. Spring Boot updates MySQL with `READY`, `FAILED`, or another status returned by the worker.

## Prerequisites

Install or provide:

- Java 21
- MySQL
- Redis
- Kafka
- An OAuth2/JWT authorization server
- A compatible AI/ingestion worker service

No external packages need to be installed separately when using the Maven wrapper.

## External Services

### MySQL

The default connection targets `localhost:3307/core_db`.

Create the following tables before running the application:

```sql
CREATE DATABASE IF NOT EXISTS core_db;
USE core_db;

CREATE TABLE repositories (
    id VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    repo_url VARCHAR(300) NOT NULL,
    status VARCHAR(32) NOT NULL,
    files_indexed INT NOT NULL DEFAULT 0,
    chunks_indexed INT NOT NULL DEFAULT 0,
    error_message TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE chat_messages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    repo_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    question VARCHAR(1000) NOT NULL,
    answer TEXT NOT NULL,
    sources_json JSON NULL,
    cached BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chat_repo
        FOREIGN KEY (repo_id) REFERENCES repositories(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_repositories_user_id ON repositories(user_id);
CREATE INDEX idx_chat_repo_user ON chat_messages(repo_id, user_id);
```

The SQL above is provided as a setup reference. Confirm the exact data types and indexes against your production database conventions.

### Redis

Redis stores daily ask usage under keys such as:

```text
ratelimit:ask:<userId>:<UTC-date>
```

Keys expire after 24 hours.

### Kafka

The application uses these topics:

| Topic | Direction | Purpose |
|---|---|---|
| `repo.ingest.requested` | Spring Boot to worker | Publish repository indexing requests |
| `repo.ingest.status` | Worker to Spring Boot | Publish indexing status updates |

Ingest request payload:

```json
{
  "repo_id": "repo_a1b2c3d4e5f6",
  "repo_url": "https://github.com/example/repository"
}
```

Ingest status payload:

```json
{
  "repo_id": "repo_a1b2c3d4e5f6",
  "status": "READY",
  "files_indexed": 42,
  "chunks_indexed": 500,
  "error": null
}
```

Supported repository statuses are `INDEXING`, `READY`, and `FAILED`.

### AI Service

The backend sends Q&A requests to `POST <AI_SERVICE_URL>/ask` with:

```http
X-API-Key: <INTERNAL_API_KEY>
Content-Type: application/json
```

Request body:

```json
{
  "repo_id": "repo_a1b2c3d4e5f6",
  "question": "How does authentication work?"
}
```

The response should contain `answer` and may contain `sources`, `cached`, or `cache_hit`.

## Configuration

All settings have defaults in `src/main/resources/application.yaml` and can be overridden with environment variables.

| Environment variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP server port |
| `MYSQL_HOST` | `localhost` | MySQL host |
| `MYSQL_PORT` | `3307` | MySQL port |
| `MYSQL_USER` | `root` | MySQL username |
| `MYSQL_PASSWORD` | `rootpassword` | MySQL password |
| `AUTH_JWKS_URI` | `http://localhost:9000/oauth2/jwks` | JWT issuer JWK Set URI |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `FRONTEND_URL` | `http://localhost:5173` | Allowed CORS origin |
| `AI_SERVICE_URL` | `http://localhost:8000` | Internal AI service base URL |
| `INTERNAL_API_KEY` | `dev-secret-key` | API key sent to the AI service |

The default daily quota is 20 questions per user per UTC day. It can be changed in `application.yaml` with `app.rate-limit.daily-ask-limit`.

## JWT Requirements

Every endpoint except `GET /api/health` requires a valid bearer token.

The JWT must contain:

- `user_id`: numeric user ID used for repository ownership and quotas
- `full_name`: included by `GET /api/me`
- `roles`: included by `GET /api/me`
- `scope`: included by `GET /api/me`

Example authorization header:

```http
Authorization: Bearer <access-token>
```

## Run Locally

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
./mvnw spring-boot:run
```

The API starts at `http://localhost:8080` by default.

You can override configuration when starting the application:

```powershell
$env:MYSQL_HOST="localhost"
$env:MYSQL_PORT="3307"
$env:MYSQL_USER="root"
$env:MYSQL_PASSWORD="rootpassword"
$env:REDIS_HOST="localhost"
$env:REDIS_PORT="6379"
$env:KAFKA_BOOTSTRAP_SERVERS="localhost:9092"
$env:AUTH_JWKS_URI="http://localhost:9000/oauth2/jwks"
$env:AI_SERVICE_URL="http://localhost:8000"
$env:INTERNAL_API_KEY="dev-secret-key"
$env:FRONTEND_URL="http://localhost:5173"
.\mvnw.cmd spring-boot:run
```

## API Reference

All protected endpoints require `Authorization: Bearer <access-token>`.

### Health

```http
GET /api/health
```

No authentication is required.

Response:

```json
{
  "status": "ok",
  "service": "rag-core-backend"
}
```

### Current User

```http
GET /api/me
```

### Create a Repository

```http
POST /api/repos
Content-Type: application/json
```

Request:

```json
{
  "name": "My Repository",
  "repoUrl": "https://github.com/example/repository"
}
```

Accepted repository hosts:

- `github.com`
- `gitlab.com`
- `bitbucket.org`

The URL must use HTTPS and the repository must be publicly accessible.

Response status: `202 Accepted`

### List Repositories

```http
GET /api/repos
```

### Get a Repository

```http
GET /api/repos/{repoId}
```

The repository must belong to the authenticated user.

### Delete a Repository

```http
DELETE /api/repos/{repoId}
```

Response:

```json
{
  "status": "deleted",
  "repoId": "repo_a1b2c3d4e5f6"
}
```

### Ask a Question

```http
POST /api/repos/{repoId}/ask
Content-Type: application/json
```

Request:

```json
{
  "question": "How does authentication work?"
}
```

The repository must have status `READY`. Questions must contain between 2 and 1000 characters.

### Chat History

```http
GET /api/repos/{repoId}/messages
```

### Daily Quota

```http
GET /api/quota
```

Example response:

```json
{
  "userId": 123,
  "usedToday": 4,
  "dailyLimit": 20,
  "remaining": 16
}
```

## Error Responses

Validation errors return `400 Bad Request`:

```json
{
  "error": "Validation failed",
  "details": {
    "repoUrl": "Only public HTTPS GitHub, GitLab, or Bitbucket URLs are allowed"
  }
}
```

Application errors use the Spring exception format:

```json
{
  "status": 429,
  "error": "Daily question limit (20/day) exceeded. Please try again tomorrow."
}
```

Common status codes:

| Status | Meaning |
|---|---|
| `400` | Request validation failed |
| `401` | Missing or invalid JWT |
| `404` | Repository is missing or not owned by the user |
| `409` | Repository is not ready for Q&A |
| `429` | Daily question limit exceeded |
| `502` | AI service returned an error or is unreachable |

## Tests

Run the test suite:

```powershell
.\mvnw.cmd test
```

Build a deployable JAR:

```powershell
.\mvnw.cmd clean package
```

The generated JAR is created in `target/` and can be run with:

```powershell
java -jar target/ragcorebackend-0.0.1-SNAPSHOT.jar
```


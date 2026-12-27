# Product Management API

A RESTful API for managing products, built with **Spring Boot 4.2**. Users log in through **Keycloak**, documents are archived in **S3 storage**, and the app runs on **Kubernetes** with a **Helm** chart.

---

## Table of Contents

- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Getting Started](#getting-started)
- [Authentication](#authentication)
- [API Documentation (Swagger)](#api-documentation-swagger)
- [API Endpoints](#api-endpoints)
- [Archived Documents](#archived-documents)
- [Email Notifications](#email-notifications)
- [Monitoring](#monitoring)
- [Deploy to Kubernetes](#deploy-to-kubernetes)
- [Running Tests](#running-tests)
- [Environment Variables](#environment-variables)
- [Known Limits](#known-limits)

---

## Tech Stack

| Layer         | Technology                                              |
|---------------|---------------------------------------------------------|
| Language      | Java 17                                                 |
| Framework     | Spring Boot 4.2.0                                       |
| Security      | Keycloak 26.8.3, Spring Security OAuth2 Resource Server |
| Database      | PostgreSQL 16, Spring Data JPA / Hibernate              |
| File storage  | S3 API (AWS SDK v2), RustFS locally                     |
| PDF           | Apache PDFBox                                           |
| Email         | Spring Mail, Mailpit locally                            |
| Monitoring    | Spring Boot Actuator, Prometheus, Grafana               |
| Documentation | springdoc-openapi (Swagger UI)                          |
| Testing       | JUnit 5, Mockito, H2 (in-memory)                        |
| Deployment    | Docker, Docker Compose, Kubernetes, Helm                |

---

## Architecture

![p-product architecture: Kubernetes, Helm, Keycloak, PostgreSQL, S3 storage and the steps of adding a product](docs/architecture.png)

To edit the diagram, open [docs/architecture.drawio](docs/architecture.drawio) in [draw.io](https://app.diagrams.net).

### Code structure

```
src/main/java/com/eTrust/product
├── config/        # Security, S3, OpenAPI, JPA auditing, ModelMapper
├── controller/    # Product endpoints
├── document/      # PDF documents: creation, listing, verification
├── dto/           # Request and response objects
├── entity/        # JPA entities
├── event/         # "Product created" and "product deleted" events
├── exception/     # Global exception handler
├── mapper/        # Entity <-> DTO mapping
├── repository/    # Spring Data JPA repositories
├── service/       # Business logic and email
└── storage/       # S3 file storage

helm/p-product/    # Helm chart
docker/            # Keycloak realm, pgAdmin and PostgreSQL setup
monitoring/        # Prometheus settings and Grafana dashboard
postman/           # Postman collection
```

---

## Getting Started

**You need:** Java 17+, Maven 3.8+ and Docker.

### 1. Start the services

```bash
docker compose up -d
```

| Service        | Address                                | Local login                          |
|----------------|----------------------------------------|--------------------------------------|
| Keycloak       | http://localhost:8180                  | `admin` / `admin`                    |
| PostgreSQL     | `localhost:5432`, database `productdb` | `postgres` / `postgres123`           |
| RustFS console | http://localhost:9001/rustfs/console/  | `product-dev` / `product-dev-secret` |
| Mailpit        | http://localhost:8025                  | none                                 |
| pgAdmin        | http://localhost:5050                  | `admin@admin.com` / `admin123`       |
| Prometheus     | http://localhost:9090                  | none                                 |
| Grafana        | http://localhost:3000                  | `admin` / `admin`                    |

These logins are for local development only. Never use them on a real server.

### 2. Create a user in Keycloak

The `p-product` realm is imported automatically, but it has no users.

1. Open http://localhost:8180 and log in as `admin`.
2. Switch to the `p-product` realm, then choose **Users > Create new user**.
3. Fill in the username, **email, first name and last name**. Keycloak can refuse the login if they are missing, and notifications need the email.
4. In the **Credentials** tab, set a password and turn **Temporary** off.

### 3. Run the app

```bash
mvn spring-boot:run
```

The app starts on http://localhost:8088.

> **Warning:** outside Kubernetes, the app recreates its tables at each start and deletes them when it stops (`ddl-auto=create-drop`). Don't run it this way against a database you want to keep, including the one used by the Kubernetes deployment below.

---

## Authentication

Keycloak checks the password and issues a JWT. The API only validates the token.

**Get a token:**

```bash
curl -s http://localhost:8180/realms/p-product/protocol/openid-connect/token \
  -d grant_type=password \
  -d client_id=p-product-api \
  -d username=<username> \
  -d password=<password>
```

**Use the `access_token` from the response:**

```bash
curl http://localhost:8088/api/v1/products -H "Authorization: Bearer <access_token>"
```

Always get the token from `localhost:8180`: the app rejects tokens issued under another address.

**Public endpoints:** `/swagger-ui/**`, `/api-docs/**`, `/actuator/health/**` and `/actuator/prometheus`. Everything else needs a token.

The [Postman collection](postman/p-product-keycloak.postman_collection.json) contains these requests. Set its `username` and `password` variables to the user you created.

---

## API Documentation (Swagger)

| Resource         | URL                                         |
|------------------|---------------------------------------------|
| **Swagger UI**   | http://localhost:8088/swagger-ui/index.html |
| **OpenAPI JSON** | http://localhost:8088/api-docs              |

Click **Authorize** and paste a token to try the endpoints.

![Swagger UI](docs/swagger-ui.png)

---

## API Endpoints

| Method   | Endpoint                          | Description                                     |
|----------|-----------------------------------|-------------------------------------------------|
| `POST`   | `/api/v1/products`                | Create a product (JSON body)                    |
| `POST`   | `/api/v1/products/v2`             | Create a product with an image file (100 KB max) |
| `GET`    | `/api/v1/products`                | List products, with optional filters            |
| `GET`    | `/api/v1/products/{id}`           | Get a product                                   |
| `PUT`    | `/api/v1/products/{id}`           | Update a product                                |
| `DELETE` | `/api/v1/products/{id}`           | Delete a product                                |
| `GET`    | `/api/v1/products/{id}/documents` | List a product's documents, even after deletion |
| `GET`    | `/api/v1/documents/{id}/verify`   | Check that a document hasn't changed            |

**Filters** on `GET /api/v1/products`:

| Parameter         | Description                           |
|-------------------|---------------------------------------|
| `inventoryStatus` | `INSTOCK`, `LOWSTOCK` or `OUTOFSTOCK` |
| `category`        | Exact category name                   |

**Product request body:**

```json
{
  "code": "PROD001",
  "name": "iPhone 15 Pro",
  "description": "Latest Apple smartphone",
  "image": "data:image/png;base64,...",
  "category": "Electronics",
  "price": 999.99,
  "quantity": 10,
  "shellId": 1,
  "inventoryStatus": "INSTOCK",
  "rating": 4.5
}
```

The response contains the same fields, plus `id`, `internalReference`, `createdAt` and `updatedAt`.

---

## Archived Documents

| Event           | PDF created          | Contents                                                              |
|-----------------|----------------------|-----------------------------------------------------------------------|
| Product added   | Product sheet        | Product details, image, date and author                               |
| Product deleted | Deletion certificate | What was deleted, when and by whom, and the hash of the product sheet |

The PDF is stored in S3, and its **SHA-256 hash** in PostgreSQL. `verify` recalculates the hash to detect a modified or missing file. Both documents are kept after the product is deleted.

Download links are signed and expire after 24 hours.

**The two PDFs of a product that was added, then deleted:**

![Product sheet and deletion certificate](docs/archived-documents.png)

**The same files in the RustFS console:**

![RustFS console showing the two PDFs in the p-product bucket](docs/rustfs-console.png)

**The API still lists them after the deletion:**

![Swagger response listing the documents of a deleted product](docs/swagger-documents.png)

---

## Email Notifications

An email with the document link is sent when a product is created or deleted:

```
Service -> DB commit -> Event -> [Async] PDF -> S3 -> Email
```

It goes to the email address in the user's Keycloak token, and is skipped if there is none. If the PDF can't be created, the email is sent without the link.

Locally, **Mailpit** catches every email: read them at http://localhost:8025. To use a real mail server, set the `MAIL_*` variables below.

![Notification email in Mailpit, with the link to the product sheet](docs/mailpit-email.png)

---

## Monitoring

Prometheus reads the app's metrics every 15 seconds, and Grafana shows them in a ready-made dashboard: http://localhost:3000/d/p-product (`admin` / `admin`).

![Grafana dashboard: app status, products created and deleted, requests, response time, memory, CPU and database connections](docs/grafana-dashboard.png)

Prometheus looks for the app on port 8088 of your computer. In Kubernetes, that means **the `kubectl port-forward` below must be running**; otherwise the dashboard shows **DOWN** even if the app works. To check the connection, open http://localhost:9090/targets.

To change the dashboard, edit it in Grafana, export it as JSON and replace [monitoring/grafana/dashboards/p-product.json](monitoring/grafana/dashboards/p-product.json). Changes made only in Grafana can't be saved.

---

## Deploy to Kubernetes

The chart deploys the app only. PostgreSQL, Keycloak, Mailpit and RustFS keep running in Docker Compose, and the pod reaches them through `host.docker.internal`. This setup is made for the Kubernetes included in Docker Desktop.

**1. Build the image.** Use a new tag for each build, because Kubernetes reuses an image it already has:

```bash
docker build -t p-product:0.2.1 .
```

**2. Install or update the app:**

```bash
helm upgrade --install p-product helm/p-product \
  --set image.tag=0.2.1 \
  --set config.datasourceUrl=jdbc:postgresql://host.docker.internal:5432/productdb \
  --set secrets.datasourcePassword=postgres123 \
  --set config.keycloakIssuerUri=http://localhost:8180/realms/p-product \
  --set config.keycloakJwkSetUri=http://host.docker.internal:8180/realms/p-product/protocol/openid-connect/certs \
  --set config.mailHost=host.docker.internal \
  --set config.s3Endpoint=http://host.docker.internal:9000
```

**3. Open access to it:**

```bash
kubectl rollout status deploy/p-product
kubectl port-forward svc/p-product 8088:8088
```

**Useful commands:**

```bash
kubectl get pods -l app=p-product            # State of the pod
kubectl logs -f deploy/p-product             # Logs
kubectl rollout restart deploy/p-product     # Restart, needed after changing only settings
helm rollback p-product                      # Return to the previous version
```

What's done and what's next: [Kubernetes roadmap](docs/K8S_HELM_ROADMAP.md).

---

## Running Tests

```bash
mvn test                               # All tests
mvn test -Dtest='!*IntegrationTest'    # Unit tests only
mvn test -Dtest='*IntegrationTest'     # Integration tests only
```

| Test class               | Type        | Count | Covers                                  |
|--------------------------|-------------|-------|-----------------------------------------|
| `ProductIntegrationTest` | Integration | 12    | Products and their documents, end to end |
| `ProductControllerTest`  | Unit        | 10    | Endpoints and validation                |
| `ProductServiceImplTest` | Unit        | 14    | Business logic                          |
| `ProductRepositoryTest`  | Unit        | 9     | Database queries                        |
| `DocumentServiceTest`    | Unit        | 4     | PDF content and verification            |
| `EmailServiceImplTest`   | Unit        | 3     | Emails                                  |
| `S3StorageServiceTest`   | Unit        | 4     | S3 storage                              |

The tests use an H2 in-memory database and need no running services. One S3 test is skipped unless you point it to a real server:

```bash
S3_TEST_ENDPOINT=http://localhost:9000 mvn test -Dtest=S3StorageServiceTest
```

---

## Environment Variables

The defaults work for local development.

| Variable | Default | Description |
|----------|---------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/productdb` | Database address |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | `postgres123` | Database password |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | `http://localhost:8180/realms/p-product` | Expected token issuer |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` | *(found from the issuer)* | Address of Keycloak's keys, if the app can't reach the issuer |
| `MAIL_HOST`, `MAIL_PORT` | `localhost`, `1025` | Mail server |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | *(empty)* | Mail login |
| `MAIL_SMTP_AUTH`, `MAIL_STARTTLS` | `false` | Set to `true` for a real mail server |
| `S3_ENDPOINT` | `http://localhost:9000` | S3 server; empty for real AWS |
| `S3_PUBLIC_ENDPOINT` | same as `S3_ENDPOINT` | Address used in download links |
| `S3_REGION`, `S3_BUCKET` | `us-east-1`, `p-product` | Bucket location and name |
| `S3_ACCESS_KEY`, `S3_SECRET_KEY` | local development keys | Empty to use the AWS credentials chain |
| `S3_LINK_VALIDITY` | `24h` | How long download links work |

On real AWS, create the bucket first: the app only creates it on a local server.

---

## Known Limits

- Any logged-in user can delete products: the `ADMIN` and `USER` roles aren't enforced yet.
- `verify` detects a modified document, but nothing prevents the change (no S3 Object Lock yet).
- Emails have no sender address, so a real mail server may refuse them.
- Characters outside the Latin, Greek and Cyrillic alphabets, such as Arabic or emoji, appear as `?` in the PDFs.

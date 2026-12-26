# p-product — Cloud-Native Kubernetes, Helm & Keycloak Roadmap

> **Branch:** `feat/cloud-native-k8s-keycloak`  
> **Stack:** Spring Boot 4.2.0 · Java 17 · Keycloak 26.8.3 · PostgreSQL 16 · Docker Desktop Kubernetes (v1.34.3) · Helm v4.3.3

---

## 1. Project Overview & Architecture Idea

The goal of this project is to transform **`p-product`** into a production-ready, cloud-native microservice running on Kubernetes and secured with OAuth2/JWT via Keycloak.

```text
Client (curl / Postman)
        │
        ▼  Bearer JWT (RS256)
┌──────────────────────────────────────────────────────────┐
│ Docker Desktop Kubernetes (default namespace)            │
│                                                          │
│  Service: p-product (ClusterIP :8088)                    │
│        │                                                 │
│        ▼                                                 │
│  Deployment: p-product (image: p-product:local)          │
│   ├── ConfigMap: p-product-config                        │
│   ├── Liveness Probe:  /actuator/health/liveness         │
│   ├── Readiness Probe: /actuator/health/readiness        │
│   └── Port-forward (dev): localhost:8088 -> :8088        │
└───────────────┬──────────────────────┬───────────────────┘
                │ host.docker.internal │ host.docker.internal
                ▼                      ▼
       PostgreSQL 16 (:5432)     Keycloak (:8180)
       (db: productdb)           (realm: p-product)
```

### Core Design Principles

- **Externalized Configuration:** All environment-specific values (`SERVER_PORT`, `SPRING_DATASOURCE_URL`, `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI`, `MANAGEMENT_HEALTH_MAIL_ENABLED`) live in a `ConfigMap` generated from `values.yaml`.
- **Health & Resilience:** Spring Boot Actuator probes (`liveness` and `readiness`) let Kubernetes manage pod lifecycle and traffic routing automatically.
- **Zero-Trust Security:** Spring Security OAuth2 Resource Server validates every JWT issued by Keycloak before hitting business endpoints.
- **Reproducible Deployments:** Packaged as a Helm Chart (`helm/p-product/`) for single-command install, upgrade, and rollback.

---

## 2. Helm Chart Structure

```text
helm/p-product/
├── Chart.yaml                 # Chart metadata (v0.1.0, appVersion 1.0.0)
├── values.yaml                # Default configuration values
└── templates/
    ├── configmap.yaml         # App env vars (port, DB URL, Keycloak URI)
    ├── deployment.yaml        # Pod spec, envFrom, probes, CPU/RAM limits
    └── service.yaml           # ClusterIP service on port 8088
```

---

## 3. Progress Completed

- [x] Legacy code cleanup, all unit/integration tests passing (`41/41`).
- [x] Local Docker image built (`p-product:local`).
- [x] Helm v4.3.3 installed via `winget`.
- [x] Helm Chart created under `helm/p-product/` (`Chart.yaml`, `values.yaml`, `configmap.yaml`, `deployment.yaml`, `service.yaml`).
- [x] Chart validated locally with `helm lint helm/p-product` (`0 failed`) and `helm template`.
- [x] Deployed to Docker Desktop Kubernetes (`RELEASE: p-product`).
- [x] Resolved Docker-to-Host networking using `host.docker.internal:5432` (PostgreSQL) and `host.docker.internal:8180` (Keycloak).
- [x] Resolved PostgreSQL password authentication (`postgres123`).
- [x] Pod running and port-forward established (`127.0.0.1:8088 -> 8088`).

---

## 4. Quick Command Reference

```bash
# Validate chart locally
helm lint helm/p-product
helm template p-product helm/p-product

# Deploy / Upgrade release
helm upgrade p-product helm/p-product \
  --set config.datasourceUrl="jdbc:postgresql://host.docker.internal:5432/productdb" \
  --set config.keycloakIssuerUri="http://host.docker.internal:8180/realms/p-product" \
  --set secrets.datasourcePassword="postgres123"

# Restart pods after ConfigMap change
kubectl rollout restart deployment/p-product

# Observe status & logs
kubectl get pods,svc,configmap -l app=p-product
kubectl logs -f -l app=p-product

# Forward local port to cluster Service
kubectl port-forward svc/p-product 8088:8088

# Verify Actuator & Security (in a second terminal)
curl -s http://localhost:8088/actuator/health
curl -s http://localhost:8088/actuator/health/liveness
curl -s http://localhost:8088/actuator/health/readiness
curl -i http://localhost:8088/api/v1/products   # Expected: 401 Unauthorized
```

---

## 5. Next Steps Roadmap

### Immediate (Verify & Commit)

1. **Verify Actuator & Security** via the active port-forward (`UP` status on `health`, `liveness`, `readiness`, and `401` on `/api/v1/products`).
2. **Test End-to-End JWT Flow:** Obtain a Bearer token from Keycloak (`http://localhost:8180/realms/p-product/protocol/openid-connect/token`) and call `/api/v1/products` with `Authorization: Bearer <token>`.
3. **Commit Helm Chart:**

   ```bash
   git add helm/ docs/K8S_HELM_ROADMAP.md
   git commit -m "feat(k8s): add Helm chart for p-product with actuator probes and roadmap"
   ```

### Short-Term (Security & Production Hardening)

4. **Move Credentials to a Kubernetes `Secret`:** Create `templates/secret.yaml` and reference `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` via `secretKeyRef` instead of plain `env.value` in `deployment.yaml`.
5. **Auto-Roll Pods on ConfigMap Change:** Add a checksum annotation (`checksum/config`) in `templates/deployment.yaml` so `helm upgrade` automatically restarts pods when `configmap.yaml` changes.
6. **Multi-Environment Values Files:** Add `values-dev.yaml` and `values-prod.yaml` to separate local Docker Desktop settings from real cluster settings.

### Medium-Term (100% Cloud-Native Kubernetes)

7. **Deploy PostgreSQL & Keycloak in Kubernetes:** Replace `host.docker.internal` with in-cluster DNS (`postgres:5432` and `keycloak:8080`) using manifests or Helm subcharts.
8. **Observability Integration:** Connect `p-product` metrics (`/actuator/prometheus`) to Prometheus & Grafana running in the cluster.
9. **Add Ingress Controller (Optional):** Expose `p-product` and Keycloak cleanly via hostnames instead of `kubectl port-forward`.
10. **CI/CD Pipeline:** Automate `mvn test`, Docker build, `helm lint`, and `helm upgrade --install` in Jenkins or GitHub Actions.

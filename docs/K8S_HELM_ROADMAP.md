# p-product — Kubernetes, Helm & Keycloak Roadmap

**Goal:** run `p-product` as a production-ready microservice on Kubernetes, secured with OAuth2/JWT through Keycloak.

## What we have done

- [x] Replaced the custom JWT login with Keycloak (OAuth2 Resource Server); all 41 tests pass.
- [x] Built the local Docker image (`p-product:local`).
- [x] Created the Helm chart in `helm/p-product/` (ConfigMap, Deployment with liveness/readiness probes, Service).
- [x] Deployed to Docker Desktop Kubernetes, connected to PostgreSQL and Keycloak on the host through `host.docker.internal`.
- [x] Fixed the token issuer mismatch: the app expects tokens from `http://localhost:8180/realms/p-product` (`config.keycloakIssuerUri`) and fetches the signing keys through `host.docker.internal:8180` (`config.keycloakJwkSetUri`).
- [x] Stopped rolling upgrades from dropping the tables (`config.jpaDdlAuto: update` in the chart).
- [x] Verified in the cluster: health `200`, `/api/v1/products` returns `401` without a token and `200` with a valid Keycloak token.
- [x] Connected Prometheus to `/actuator/prometheus` and added a Grafana dashboard (both run in Docker Compose and need the port-forward).

## What we want to do next

### Short term: security and hardening

1. [ ] Create a permanent test user in the `p-product` realm (it has none).
2. [ ] Move the database credentials to a Kubernetes `Secret`.
3. [ ] Restart pods automatically when the ConfigMap changes (`checksum/config` annotation).
4. [ ] Add `values-dev.yaml` and `values-prod.yaml`.

### Medium term: fully in Kubernetes

5. [ ] Run PostgreSQL and Keycloak inside the cluster instead of on the host.
6. [ ] Expose the app and Keycloak through an Ingress (optional).
7. [ ] Automate tests, Docker build, `helm lint` and deployment with CI/CD (Jenkins or GitHub Actions).

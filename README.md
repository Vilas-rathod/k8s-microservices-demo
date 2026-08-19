# Kubernetes Microservices Demo — Phase 1

A deliberately small Spring Boot microservices system, built to teach exactly
one thing:

> **Spring Boot → Docker → Kubernetes → Deployment → Service → Postman**

Nothing else. No ConfigMaps, no probes, no HPA, no Ingress, no databases.
Those are Phases 2–5, and they get added to *this same project* later.

---

## The system

```
                    Postman
                       │
                       │  http://localhost:30080
                       ▼
        ┌──────────────────────────────┐
        │  api-gateway    (NodePort)   │   the only way in
        └──────────────┬───────────────┘
                       │  routes by path
       ┌───────────────┼───────────────┐
       ▼               ▼               ▼
  user-service    order-service   payment-service     (all ClusterIP —
     :8081            :8082           :8083            internal only)
       ▲               │  │              ▲
       └───────────────┘  └──────────────┘
         order-service calls the other two
         by their Kubernetes Service names

        ┌──────────────────────────────┐
        │  service-registry (NodePort) │   http://localhost:30761
        │  Eureka — every service       │   watch Pods register and
        │  registers itself here        │   disappear live
        └──────────────────────────────┘
```

| Service | Port | Exposed outside? | What it does |
|---|---|---|---|
| `api-gateway` | 8080 | **Yes** — NodePort `30080` | Routes `/api/**` to the right service |
| `service-registry` | 8761 | **Yes** — NodePort `30761` | Eureka dashboard |
| `user-service` | 8081 | No (ClusterIP) | Users, in memory |
| `order-service` | 8082 | No (ClusterIP) | Creates orders; calls user + payment |
| `payment-service` | 8083 | No (ClusterIP) | Approves/declines payments |

---

## Prerequisites

You already have Java 21, Maven and Docker. The one thing missing is a
**running Kubernetes cluster** — `kubectl get nodes` currently fails.

**Docker Desktop → Settings → Kubernetes → Enable Kubernetes → Apply & Restart.**
Give it a few minutes, then:

```bash
kubectl get nodes
```

You want to see one node with status `Ready`.

---

## Quick start

```bash
cd "D:\kunernates projects\k8s-microservices-demo"
```

**1. Build the five images** (first run downloads Maven dependencies — 5–10 min;
after that it is seconds thanks to the Docker cache):

```bash
.\scripts\build-images.ps1
```

**2. Deploy to Kubernetes:**

```bash
.\scripts\deploy.ps1
```

**3. Check it:**

```bash
kubectl get pods -n demo
```

All five Pods should read `1/1 Running`.

**4. Hit it from Postman.** Import `postman/k8s-phase1-demo.postman_collection.json`
and run **0. Smoke test → Which user-service Pod answered?**

You should get back the Pod name that served the request:

```json
{ "service": "user-service", "pod": "user-service-7d9f8c6b54-x2kqp" }
```

That Pod name is the whole lesson in one field — you sent a request to
`localhost:30080` and a container inside a cluster answered it.

**5. Tear it all down:**

```bash
.\scripts\clean.ps1
```

---

## Endpoints (all through the gateway)

| Method | Path | Notes |
|---|---|---|
| `GET` | `/api/users/whoami` | Which Pod answered |
| `GET` | `/api/users` | List users |
| `GET` | `/api/users/{id}` | One user, 404 if missing |
| `POST` | `/api/users` | `{"name":"...","email":"..."}` |
| `GET` | `/api/orders/whoami` | Which Pod answered |
| `POST` | `/api/orders` | `{"userId":1,"product":"...","amount":4500}` |
| `GET` | `/api/orders` | List orders |
| `GET` | `/api/payments/whoami` | Which Pod answered |
| `POST` | `/api/payments` | `{"orderId":1,"amount":1200}` |
| `GET` | `/api/payments` | List payments |

Payments over **5000** are declined, so an order above that comes back
`PAYMENT_FAILED`. That is the only business rule in the project.

---

## Running without Kubernetes

Every service has a `local` profile that swaps Kubernetes DNS names for
`localhost`. Useful for debugging before you containerise:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Start `service-registry` first, then the rest in any order.

---

## What is deliberately missing

This is not an oversight — each gap is the next thing you will learn.

| Missing | Why | Phase |
|---|---|---|
| ConfigMap / Secret / env vars | Config is hardcoded in `application.yml` | 2 |
| Actuator, liveness & readiness probes | Kubernetes cannot yet tell if a Pod is healthy | 3 |
| `resources:` requests and limits, HPA | `replicas: 1` everywhere, no autoscaling | 4 |
| Ingress | Access is via raw NodePorts | 5 |
| Databases, Kafka, email service | State lives in memory and dies with the Pod | 5 |

**`PHASE-1-GUIDE.md` is the walkthrough** — read that next. It has the
experiments that actually make the concepts stick (kill a Pod and watch it come
back, scale up and watch the Service load balance, break DNS and see what
happens).

---

## One honest note on the service registry

Eureka and Kubernetes Services solve **the same problem**: "how do I find a
healthy instance of `user-service` without knowing its IP?"

In this project the gateway routes via **Kubernetes Service names**
(`http://user-service:8081`), not via Eureka. Eureka is running so you can open
the dashboard and see the registry concept working — but on Kubernetes it is
usually redundant, and many teams drop it. Phase 5 is where you compare the two
properly; the gateway config has the `lb://USER-SERVICE` alternative written in
as a comment.

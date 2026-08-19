# Phase 1 Walkthrough

Work through this in order. Do not skip the experiments at the end — they are
where the concepts stop being words and start being things you have seen.

---

## The mental model

```
Docker      = "package and run my application"
Kubernetes  = "manage many running containers reliably"
```

And the object chain:

```
Docker Image   a frozen, runnable copy of your app
     ↓
Pod            one running instance of it, with its own IP
     ↓
Deployment     "always keep N Pods alive; replace any that die"
     ↓
Service        a stable name + IP in front of those Pods
     ↓
Ingress        (Phase 5 — not in this project yet)
```

The single most important idea in Phase 1:

> **Pods are disposable. Services are not.**
>
> A Pod's IP changes every time it restarts. Nothing should ever hold a Pod IP.
> Everything talks to a Service *name*, which never changes.

---

## Step 0 — Get a cluster running

```bash
kubectl get nodes
```

If that errors, open **Docker Desktop → Settings → Kubernetes → Enable
Kubernetes → Apply & Restart**, wait a few minutes, and try again. You need one
node showing `Ready` before anything else in this guide works.

---

## Step 1 — Spring Boot

Five ordinary Spring Boot apps. Nothing Kubernetes-specific in the Java code
except one detail, in `UserController`:

```java
InetAddress.getLocalHost().getHostName()
```

Kubernetes sets a Pod's hostname to the **Pod name**, so every response tells
you which Pod produced it. That one field makes load balancing, restarts and
scaling visible instead of theoretical.

Run them on your laptop first, so you know the apps work before containers
enter the picture:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Start `service-registry` first, then the others. Then `GET
http://localhost:8080/api/users/whoami` — the `pod` field will be your Windows
machine name. Same code, different environment.

---

## Step 2 — Docker

Each service has a two-stage `Dockerfile`:

- **Stage 1** runs Maven inside a container and produces `app.jar`. You do not
  need Maven installed for this to work.
- **Stage 2** copies just the jar onto a slim JRE image. The Maven image and
  your source code do not ship.

Build them all:

```bash
.\scripts\build-images.ps1
```

Prove one works before involving Kubernetes at all:

```bash
docker run --rm -p 8081:8081 demo/user-service:1.0.0
```

Then `GET http://localhost:8081/api/users/whoami`. The `pod` field is now the
container ID — you are talking to a container. Stop it with `Ctrl+C`.

> **Why no `docker push`?** The images live in your local Docker daemon, and
> Docker Desktop's Kubernetes uses that same daemon. That is why every manifest
> sets `imagePullPolicy: IfNotPresent` — without it, Kubernetes would try to
> pull `demo/user-service` from Docker Hub and fail with `ErrImagePull`.

---

## Step 3 — The three Kubernetes objects

Open `k8s/01-service-registry.yaml`. It is commented line by line and every
other manifest is the same shape.

**Namespace** (`00-namespace.yaml`) — a folder. Everything here lives in `demo`,
so `kubectl delete namespace demo` removes the entire project cleanly.

**Deployment** — the desired state. You are not saying "start a container", you
are saying "**one** of these should always be running". If it dies, the
Deployment controller starts another. You will test this in Experiment 1.

The wiring that trips everyone up at first:

```yaml
spec:
  selector:
    matchLabels:
      app: user-service     #  --+  these two
  template:                 #    |  must match
    metadata:               #    |  or the Deployment
      labels:               #    |  owns no Pods
        app: user-service   #  --+
```

**Service** — a stable front door. It finds Pods the same way: by **label**, not
by name or IP.

```yaml
spec:
  selector:
    app: user-service   # any Pod with this label receives traffic
  ports:
    - port: 8081        # the Service's port
      targetPort: 8081  # the container's port
```

Two types are used here:

- `ClusterIP` (default) — reachable only from inside the cluster.
  `user-service`, `order-service`, `payment-service`.
- `NodePort` — also opens a port on your machine. `api-gateway` (30080) and
  `service-registry` (30761).

That split is the security model in miniature: three services simply have no
door to the outside world.

---

## Step 4 — Deploy

```bash
.\scripts\deploy.ps1
```

Or, to feel what the script does:

```bash
kubectl apply -f k8s/
```

```bash
kubectl get pods -n demo -w
```

Watch the Pods go `Pending` → `ContainerCreating` → `Running`. Press `Ctrl+C`
when all five read `1/1 Running`.

---

## Step 5 — See the Service actually working

```bash
kubectl get svc,endpoints -n demo
```

**Endpoints are the part worth staring at.** A Service is just a name; the
Endpoints object lists the Pod IPs currently behind it. Kubernetes keeps that
list up to date as Pods come and go — that is the machinery that makes
`http://user-service:8081` never break.

Prove DNS is real from inside the cluster:

```bash
kubectl run tmp --rm -it --image=curlimages/curl -n demo --restart=Never -- curl -s http://user-service:8081/api/users/whoami
```

There is no `user-service` entry in your Windows hosts file. That name only
means something *inside* the cluster.

---

## Step 6 — Postman

Import `postman/k8s-phase1-demo.postman_collection.json`. The collection
variable `gatewayUrl` is already `http://localhost:30080`.

Run the folders in order. The one to pay attention to is
**2. Orders → Create order - approved**:

```
Postman
  --> NodePort 30080
    --> api-gateway Pod
      --> order-service Service   --> order-service Pod
        --> user-service Service    --> user-service Pod
        --> payment-service Service --> payment-service Pod
```

One HTTP request, three Pods, zero IP addresses anywhere in the config.

Also open **http://localhost:30761** — the Eureka dashboard — and confirm all
four apps are registered.

---

## The experiments

### 1. Kill a Pod and watch it come back

```bash
kubectl get pods -n demo
```

```bash
kubectl delete pod -n demo -l app=user-service
```

```bash
kubectl get pods -n demo
```

A new Pod, new name, new IP — created within seconds because the Deployment
said `replicas: 1` and reality disagreed. **You never had to do anything.**

Now call `GET /api/users` through Postman again: the users you created are gone,
back to the original three. In-memory state dies with the Pod. That is why real
services use a database, and why Phase 5 adds one.

### 2. Watch a Service load balance

Scaling is officially Phase 4, but do it once now to see *why* Services exist:

```bash
kubectl scale deployment user-service -n demo --replicas=3
```

Then hit `GET {{gatewayUrl}}/api/users/whoami` in Postman six or seven times.
The `pod` field changes between three different names. You did not configure a
load balancer — the Service is one.

Check the Endpoints again and you will see three IPs now:

```bash
kubectl get endpoints user-service -n demo
```

Scale back down:

```bash
kubectl scale deployment user-service -n demo --replicas=1
```

### 3. Break it on purpose

```bash
kubectl delete service user-service -n demo
```

Now `POST /api/orders` returns a `502` with a clear message: order-service can
no longer resolve `user-service`. The Pod is still running perfectly — it is the
*name* that vanished.

Put it back:

```bash
kubectl apply -f k8s/02-user-service.yaml
```

### 4. Confirm the internal services really are private

```bash
curl http://localhost:8081/api/users
```

Connection refused. `user-service` is `ClusterIP`, so there is no route to it
from your machine. The only way in is the gateway on `30080`.

### 5. Read the logs

```bash
.\scripts\logs.ps1 order-service
```

Then create an order in Postman and watch it happen live.

---

## Command cheat sheet

```bash
kubectl get pods -n demo
```

```bash
kubectl get pods -n demo -o wide
```

```bash
kubectl get deployments,svc,endpoints -n demo
```

```bash
kubectl describe pod <pod-name> -n demo
```

```bash
kubectl logs -f -n demo -l app=user-service
```

```bash
kubectl exec -it <pod-name> -n demo -- sh
```

```bash
kubectl rollout restart deployment user-service -n demo
```

```bash
kubectl delete namespace demo
```

---

## When something goes wrong

| Symptom | Cause | Fix |
|---|---|---|
| `ErrImagePull` / `ImagePullBackOff` | Image not built, or name mismatch | Check `docker images`, then rebuild |
| `CrashLoopBackOff` | App is throwing on startup | `kubectl logs <pod> -n demo` |
| `Pending` forever | Not enough CPU/memory | Raise Docker Desktop's resource limits |
| Postman: connection refused on 30080 | Gateway Pod not ready yet | `kubectl get pods -n demo` |
| `502` from `/api/orders` | A downstream Service or Pod is gone | `kubectl get endpoints -n demo` |
| Eureka dashboard empty | Registry started after the others | Give it 30s; clients retry |
| Changed the code, nothing changed | Kubernetes still runs the old image | Rebuild, then `kubectl rollout restart deployment <name> -n demo` |

That last row catches everyone. `imagePullPolicy: IfNotPresent` means a rebuilt
image with the same tag is **not** picked up automatically. Phase 3 (rolling
updates) is where you learn the proper answer: change the tag.

---

## You are done with Phase 1 when you can

- [ ] Explain what a Deployment does that a bare Pod does not
- [ ] Explain why `order-service` calls `http://user-service:8081` and never an IP
- [ ] Say what `selector` and `matchLabels` connect, in both objects
- [ ] Say why three services are `ClusterIP` and two are `NodePort`
- [ ] Delete a Pod and predict what happens before running the command
- [ ] Point at where config is hardcoded, and name what fixes it → **Phase 2**

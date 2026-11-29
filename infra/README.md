# Deploying day-ops to the homelab cluster

Status: manifests render (`kubectl kustomize infra/overlays/homelab`). They have not been applied to a cluster, and the
Docker images have not been built yet, so expect to adjust things on the first real deploy.

## 1. Build and publish the images

From the `day-ops/` folder:

```powershell
docker build -f day-ops-app/Dockerfile -t dayops-backend:0.1.0 .
docker build -t dayops-ui:0.1.0 ui-web
```

Then make them available to the cluster: push to a registry you run (and change `images:` in
`overlays/homelab/kustomization.yaml` to `registry.home.lan/dayops-backend`, etc.), or load them into the nodes
(for kind: `kind load docker-image dayops-backend:0.1.0 dayops-ui:0.1.0`).

## 2. Create the secret (once, by hand; it is never committed)

The backend refuses to start without it.

```powershell
kubectl create namespace day-ops
# any random string of 32+ characters
$secret = -join ((48..57)+(65..90)+(97..122) | Get-Random -Count 48 | ForEach-Object {[char]$_})
kubectl -n day-ops create secret generic dayops-secrets --from-literal=jwt-secret=$secret
```

## 3. Deploy

```powershell
# set your host name in overlays/homelab/ingress.yaml first (default: dayops.home.lan)
kubectl apply -k infra/overlays/homelab
kubectl -n day-ops rollout status deploy/dayops-backend
```

## Things to know

- **Run exactly one backend replica.** The MVP stores data in memory, so a second replica would hold different data and
  a restart loses everything. Raise `replicas` only after the relational persistence module exists.
- **Change behaviour in `base/configmap.yaml`** (feature toggles, AI settings, timeline thresholds), apply, and restart
  the backend. No rebuild needed.
- `DAYOPS_SEED_ENABLED` loads the demo family (alex / sam / mia with known passwords). Keep it `false` on anything
  other people can reach.
- The Ingress assumes an ingress controller is installed. If you have none, use
  `kubectl -n day-ops port-forward svc/dayops-ui 8081:80` and open http://localhost:8081.

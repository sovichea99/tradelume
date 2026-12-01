# DevOps plan

Dockerfile → Jenkins → Docker Hub → GitOps (Argo CD) → k3s on AWS, with Terraform.
Progress is in `TASKS.md` (D1 to D7).

## Flow
```
git push → GitHub: tradelume
             │ webhook
             ▼
           Jenkins: test → build images → scan → smoke test → push to Docker Hub (main only)
             │ commits the new image tag
             ▼
           GitHub: tradelume-gitops ← Argo CD watches it and updates k3s
             ▼
           k3s: Cloudflare Tunnel (HTTPS) → Traefik → frontend, backend → PostgreSQL
```
Jenkins has no access to the cluster. Reverting the GitOps commit rolls the app back, but not a database migration.

## Repositories
| Repository | Contains |
|---|---|
| `tradelume` | App, Dockerfiles, Jenkinsfile |
| `tradelume-gitops` | Kubernetes files (Kustomize). Jenkins changes image tags only |
| `tradelume-infra` | Terraform |

## Images
- Docker Hub: `senji99/tradelume-backend` and `senji99/tradelume-ui` (public), tagged with the commit. Never `latest`.
- `linux/amd64`: the server is x86. The Mac is ARM, so always build with `--platform linux/amd64`. Until Jenkins exists, images are built on the Mac and the tag is changed by hand in the GitOps repository.
- Multi-stage builds, not run as root, no secrets inside.
- The frontend must not depend on one environment: `BACKEND_URL` and `NEXT_PUBLIC_WS_URL` are fixed when it is built. Leave `NEXT_PUBLIC_WS_URL` empty, so that the browser uses the origin of the page. Traefik sends `/api` and `/ws` to the backend, and the rest to the frontend.

## Jenkins pipeline
1. Test: backend tests; frontend lint, typecheck and build
2. Build both images
3. Scan with Trivy; stop on serious problems or secrets
4. Smoke test with a throwaway database
5. Push (main only)
6. Commit the tags to `tradelume-gitops`

The tests need Docker, which amounts to root on that server, so Jenkins runs on its own server.

## Cluster
| Part | Choice |
|---|---|
| Web entry | Traefik, included in k3s |
| HTTPS | Cloudflare Tunnel (`cloudflared`), host `tradelume.sovichea-dev.site`. No open web ports, no cert-manager |
| Backend | Exactly 1 replica, strategy Recreate: one price feed, rate limits in memory |
| Frontend | 1 replica |
| PostgreSQL | 1 replica with its own volume |
| Uploads | Own volume |
| Secrets | Sealed Secrets |
| Backups | Nightly database and uploads to S3, with a tested restore |

Rate limits use the client address. Behind the tunnel every visitor has the same address, so set `CLIENT_IP_HEADER=CF-Connecting-IP`. Cloudflare sets that header itself. Ports 80 and 443 must stay closed, or anyone could send it.
A migration must also work with the previous app version.

## AWS (ap-southeast-1)
- One x86 server for k3s (about 8 GB, made by hand on 2026-12-01, no web ports open), one for Jenkins (stopped when idle). The free plan has no `t4g.medium`.
- Public subnet with a strict firewall; no NAT gateway, load balancer, EKS or RDS.
- Login with SSM Session Manager, no open SSH (for now SSH from the owner's address only). One small IAM role per server.
- Terraform state in a private S3 bucket with `use_lockfile`. It can contain secrets, so never in Git.
- Terraform makes the servers, network, DNS, backup storage and budget alerts, and installs k3s and Argo CD once. The app belongs to Argo CD.
- The owner runs `terraform apply` after reading the plan. Keys are never pasted into a chat or committed.

The AWS account runs on free credits. Check the prices of the chosen sizes, and stop servers when idle.

## Installed on k3s
| What | Chart |
|---|---|
| Argo CD v3.6.3 | `argo/argo-cd` 10.20.2, without dex and notifications. Reached by SSH tunnel only |
| cloudflared 2026.11.2 | `cloudflare/cloudflare-tunnel-remote` 0.1.2. Replace it with a Deployment and a Sealed Secret for GitOps |

## Before AWS
- MFA for root, and no daily work as root
- Budget alerts at $10 and $30
- Temporary login (IAM Identity Center) for Terraform

## Before going online
- Registration is closed in the image (`REGISTRATION_OPEN=false`). Open it only while the owner signs up. Tiingo's free plan is for the owner only; anything public runs on `PRICE_PROVIDER=fake`.
- The code is in a private GitHub repository.
- GitHub Actions are turned off once Jenkins works.

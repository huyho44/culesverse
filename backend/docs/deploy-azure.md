# Deploying the backend to Azure Container Apps

Production runs the backend's Docker image (`backend/Dockerfile`) on **Azure Container Apps**; the database is
**Neon**, as before on Render. Nothing in `src/` is specific to the host: the image reads its settings from
environment variables and applies pending migrations when it starts (`CMD` in `Dockerfile`).

Live: `https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/health`

Why Azure (change log T-05): one replica always runs, so the API never sleeps (no first request over the app's
8 s timeout) and the scheduled sync and news import really run. Render free slept after 15 minutes idle.

Part A is how production was set up (Azure portal). Part B does the same with the Azure CLI.

---

## 1. What exists

| Azure resource | Name | Purpose |
|---|---|---|
| Resource group | `culesverse-rg` | Holds everything; deleting it deletes all of it |
| Container registry (Basic) | `culesverse` → `culesverse.azurecr.io` | Stores the image `culesverse-api:<git short commit>` |
| Container Apps environment | `culesverse-env` (Consumption only) | Network and log workspace shared by the app |
| Container App | `culesverse-api` | Runs the image, gives the HTTPS address |
| Log Analytics workspace | created with the environment | Keeps the container logs |

All in region **East Asia**. Azure for Students subscriptions only allow a few regions
(`RequestDisallowedByAzure` otherwise): Policy → Assignments → *Allowed resource deployment regions* →
Parameters lists them. Pick the allowed one closest to the Neon region, because each API request makes
several database queries.

Cost (check the Azure pricing pages): the registry is about 5 USD/month; one 0.25 vCPU / 0.5 GiB replica
running all month is a few USD after the monthly free grant (idle time is billed at a lower rate). The
subscription has a 15 USD/month budget alert (Cost Management → Budgets).

## 2. Requirements

- Azure for Students subscription (school e-mail, no credit card).
- Docker Desktop running, to build and push the image.
- Node.js, to generate the JWT secret.
- The Neon **direct** (not pooled) connection string with `sslmode=require`, and the API-Football key.

---

## Part A – Azure portal

### A1. Registry and image

1. **Container registries → + Create**: resource group `culesverse-rg` (new), registry name (lowercase
   letters/digits, unique across Azure), an allowed region, pricing plan **Basic**.
2. In the registry, **Settings → Access keys**: tick **Admin user**. It shows the login server, user name
   and two passwords. Docker on the developer machine and the Container App use this account.
3. From the repository root (PowerShell), type the password when Docker asks for it:

   ```powershell
   docker login culesverse.azurecr.io -u culesverse
   $IMAGE = "culesverse.azurecr.io/culesverse-api:$(git rev-parse --short HEAD)"
   docker build -t $IMAGE ./backend
   docker push $IMAGE
   ```

   The tag is the Git commit, so every deployed version can be traced back to its code. The image is built
   locally because the portal cannot build a Dockerfile, and registry build tasks are often blocked on
   student subscriptions.
4. Check: registry → **Services → Repositories** → `culesverse-api` shows the tag.

### A2. Container App

**Container Apps → + Create → Container App**

| Tab | Field | Value |
|---|---|---|
| Basics | Resource group / name / region | `culesverse-rg` / `culesverse-api` / East Asia |
| Basics | Container Apps environment | Create new: `culesverse-env`, **Consumption only**, zone redundancy off, logs to a new Log Analytics workspace |
| Container | Use quickstart image | off |
| Container | Image source / registry / image / tag | Azure Container Registry / `culesverse.azurecr.io` / `culesverse-api` / the pushed tag |
| Container | Authentication type | Secret (the registry admin user) |
| Container | CPU / memory | 0.25 / 0.5 Gi |
| Container | Environment variables (manual entry) | `NODE_ENV=production`, `PORT=3000`, `FOOTBALL_SEASON=2026`, `SYNC_ENABLED=false`, `NEWS_IMPORT_ENABLED=false`, `HIGHLIGHT_IMPORT_ENABLED=false` |
| Ingress | Ingress / traffic / type | Enabled / accepting traffic from anywhere / HTTP |
| Ingress | Insecure connections | **not allowed** (HTTP is redirected to HTTPS, NFR-05) |
| Ingress | Target port | 3000 (`EXPOSE 3000`) |

The first revision stops at start-up with `Invalid environment variables`: `DATABASE_URL` and
`JWT_ACCESS_SECRET` are not set yet, and `src/config/env.validation.ts` refuses to start without them.

### A3. Secrets, variables, scale

1. App → **Settings → Secrets → + Add** (type *Container Apps Secret*):

   | Secret | Value |
   |---|---|
   | `database-url` | Neon direct connection string |
   | `jwt-access-secret` | `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` (64 hex characters) |
   | `football-api-key` | API-Football key |

   A new JWT secret signs nobody out: access tokens live 15 minutes and refresh tokens are stored in the
   database.
2. App → **Application → Containers → Edit and deploy**:
   - container `culesverse-api` → Environment variables, source **Reference a secret**:
     `DATABASE_URL` → `database-url`, `JWT_ACCESS_SECRET` → `jwt-access-secret`,
     `FOOTBALL_API_KEY` → `football-api-key`. The portal shows only the secret's name, never its value
     (rubric 2.6).
   - **Scale**: min replicas **1** (never sleeps, `@Cron` jobs run), max replicas **1** (each replica would
     run the scheduled sync and news import again, spending the provider quota twice).
   - **Create**: this makes a new revision.
3. **Application → Revisions and replicas**: the new revision is *Running*. **Monitoring → Log stream**:
   `No pending migrations to apply.` followed by the Nest start-up lines.

### A4. Checks

```powershell
$API = "https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io"
```

| # | Check | Expected |
|---|---|---|
| 1 | `curl.exe -i "$API/api/v1/health"` | `200`, `{"status":"ok",...}` |
| 2 | `curl.exe -i "http://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/health"` | `301` to `https://` |
| 3 | `curl.exe -i "$API/api/docs"` | `404` (Swagger off in production) |
| 4 | `curl.exe -s "$API/api/v1/news"` | the production news (same Neon database) |
| 5 | Health again after 20 minutes without requests | answers at once (no cold start) |
| 6 | Sign in as the admin in the release app | `200`, the app works |

### A5. Moving the scheduled jobs from Render

Both servers use the same database, so only one may run the scheduled jobs:

1. Render → Environment: `SYNC_ENABLED=false`, `NEWS_IMPORT_ENABLED=false`.
2. Azure → Containers → Edit and deploy → the same two variables `true` → Create.
3. Log stream: the `sync-details` job logs every minute.

The Android release build 1.3 points at Azure (`releaseBaseUrl` in `android/app/build.gradle.kts`). Render
keeps serving 1.2 until 1.3 is released, then it is suspended.

### A6. Deploy a new version

1. Build and push a new tag (A1 step 3).
2. App → **Application → Containers → Edit and deploy** → container → image tag = the new tag → Save → **Create**.
   Pending migrations run when the new revision starts.

Change a variable or a secret the same way (Edit and deploy, or Settings → Secrets followed by a restart in
Revisions and replicas).

### A7. Cost control and clean-up

- Pause without deleting: Scale min replicas **0** (the app then sleeps when idle, like Render).
- After the course: delete the resource group `culesverse-rg` (the Neon database is not affected).

---

## Part B – Azure CLI (same result)

Install with `winget install --exact --id Microsoft.AzureCLI`, open a new PowerShell window, then from the
repository root:

```powershell
az login
az extension add --name containerapp --upgrade
az provider register --namespace Microsoft.App --wait
az provider register --namespace Microsoft.OperationalInsights --wait
az provider register --namespace Microsoft.ContainerRegistry --wait

$RG = "culesverse-rg"; $LOC = "eastasia"; $ENV = "culesverse-env"; $APP = "culesverse-api"
$ACR = "<registry name>"
$DB_URL       = "<Neon direct connection string>"
$JWT_SECRET   = node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
$FOOTBALL_KEY = "<API-Football key>"

az group create --name $RG --location $LOC
az acr create --resource-group $RG --name $ACR --sku Basic --location $LOC

$IMAGE = "$ACR.azurecr.io/culesverse-api:$(git rev-parse --short HEAD)"
az acr login --name $ACR
docker build -t $IMAGE ./backend
docker push $IMAGE

az containerapp env create --name $ENV --resource-group $RG --location $LOC

az containerapp create `
  --name $APP --resource-group $RG --environment $ENV `
  --image $IMAGE `
  --registry-server "$ACR.azurecr.io" --registry-identity system `
  --ingress external --target-port 3000 `
  --cpu 0.25 --memory 0.5Gi `
  --min-replicas 1 --max-replicas 1 `
  --secrets "database-url=$DB_URL" "jwt-access-secret=$JWT_SECRET" "football-api-key=$FOOTBALL_KEY" `
  --env-vars NODE_ENV=production PORT=3000 FOOTBALL_SEASON=2026 `
             SYNC_ENABLED=true NEWS_IMPORT_ENABLED=true HIGHLIGHT_IMPORT_ENABLED=true `
             DATABASE_URL=secretref:database-url `
             JWT_ACCESS_SECRET=secretref:jwt-access-secret `
             FOOTBALL_API_KEY=secretref:football-api-key
```

- `--registry-identity system` gives the app a managed identity with pull rights on the registry instead of
  the admin password.
- `az` is a `.cmd` script on Windows, so `cmd.exe` breaks values containing `&`, `^`, `%`, `|`, `<`, `>`:
  remove `&channel_binding=require` from the Neon string, or enter such a secret in the portal.

New version: build and push a new tag, then
`az containerapp update --name $APP --resource-group $RG --image $IMAGE`.
Logs: `az containerapp logs show --name $APP --resource-group $RG --follow`.

---

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `RequestDisallowedByAzure` | The region is not allowed for the subscription; pick one from the policy's allowed list (section 1) |
| Revision fails, logs show `Invalid environment variables` | A secret or variable is missing or wrong (A3) |
| Image pull `unauthorized` | Registry admin user off, or wrong registry credentials in the app |
| `P1001 Can't reach database server` | Wrong `DATABASE_URL`, or the pooled string / missing `sslmode=require`; use the Neon direct string |
| Provider requests doubled | Render and Azure both have `SYNC_ENABLED=true`, or max replicas > 1 (A5, A3) |

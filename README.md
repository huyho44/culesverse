# CulesVerse

FC Barcelona fan app – HCMUT, Mobile Application Development, class CC02, group 13.

| Folder | Content |
|---|---|
| [backend/](backend/) | REST API (NestJS, PostgreSQL, Prisma). Setup, tests and Docker: see [backend/README.md](backend/README.md) |
| [android/](android/) | Android app (Kotlin, Jetpack Compose). Setup: see [android/README.md](android/README.md) |

Deployed API (Azure Container Apps): **https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/health**.
The Android release build uses it;
the signed APK is attached to the GitHub Releases of this repository.

Quick start of the backend:

```powershell
cd backend
docker compose up -d
Copy-Item .env.example .env   # then fill in JWT_ACCESS_SECRET and SEED_ADMIN_PASSWORD
npm ci
npx prisma migrate deploy
npx prisma generate
npx prisma db seed
npm run start:dev             # http://localhost:3000/api/docs
```

AI tools were used during development; see the declaration in [backend/README.md](backend/README.md#7-use-of-ai-tools-course-rule).

# Shreshth Agro ERP — Multi-Tenant Wheat Flour Mill ERP & CRM

Production-grade multi-tenant SaaS & offline-first Windows Desktop ERP for wheat flour milling, packaging, GST invoicing, accounting, MIS analytics, and CRM.

## Tech Stack
- **Backend**: Java 25 LTS, Spring Boot 4.1.3 (Hibernate 7, Jackson 3), PostgreSQL 17 + Flyway (`V1`–`V8`), Maven Wrapper `./mvnw`, Testcontainers `2.0.5`
- **Frontend**: React 19, TypeScript 5.8, Vite 6.4, Tailwind CSS v4, TanStack Query v5, React Router v7, `react-hook-form` + `zod`, Vitest 3

## Local Development
1. Start PostgreSQL 17:
   ```bash
   docker compose --env-file .env.example up -d postgres
   ```
2. Run Backend:
   ```bash
   cd backend && JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home ./mvnw spring-boot:run
   ```
3. Run Frontend:
   ```bash
   cd frontend && npm install && npm run dev
   ```
4. Demo Login (`APP_SEED_ENABLED=true`):
   - Tenant: `SHRESHTH` (or `AARAV`)
   - Username: `admin`
   - Password: `Password@123`

## Verification Commands
- **Backend**:
  ```bash
  rm -rf backend/target && cd backend && JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home ./mvnw verify
  ```
- **Frontend**:
  ```bash
  cd frontend && npm test && npm run build
  ```

## Windows Desktop Installer (`jpackage`)
Run on Windows (with JDK 25 + WiX Toolset installed, and optional portable PostgreSQL x64 binaries in `pgsql\`):
```powershell
.\scripts\build-windows-installer.ps1 -Version "1.0.0"
```
- **Offline-First Persistence**: Stores PostgreSQL data in `%APPDATA%\ShreshthAgroERP\pgdata` across restarts.
- **Cloud Sync**: Set `app.platform.cloud-sync-url` (e.g. Neon, Supabase, or GCP VM PostgreSQL) to sync when online without blocking offline usage.

## SaaS Deployment
```bash
docker compose -f docker-compose.prod.yml up -d --build
```

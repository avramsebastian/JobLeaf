# 🌱 JobLeaf

**A full-stack job board where job seekers find and apply for jobs, employers manage their openings and applicants, and admins run the platform.**

| | |
|---|---|
| 🌐 **Live site** | https://job-leaf.vercel.app |
| ⚙️ **API health** | https://jobleaf-backend.onrender.com/actuator/health |
| 🧱 **Stack** | Spring Boot 6 · Java 25 · PostgreSQL · React 19 · Vite · Tailwind CSS |
| 🔐 **Security headers** | **A+** on [securityheaders.com](https://securityheaders.com) |
| 🔎 **SEO** | Lighthouse SEO **100** |

> The backend runs on Render's free plan and sleeps after ~15 minutes without traffic: the first request after that can take 30–60 seconds while it wakes up.

---

## Table of contents

1. [Features](#-features)
2. [Architecture](#-architecture)
3. [Tech stack](#-tech-stack)
4. [Security](#-security)
5. [Challenges solved](#-challenges-solved)
6. [Project structure](#-project-structure)
7. [Running locally](#-running-locally)
8. [Configuration](#-configuration)
9. [Testing & quality](#-testing--quality)
10. [Deployment](#-deployment)
11. [Observability](#-observability)

---

## ✨ Features

### Everyone
- Browse **1000 jobs** from **30 companies**, with search and filters (category, location, experience, work type, salary, remote)
- Company pages with details, open positions, culture and benefits
- **Featured companies carousel** (auto-play, arrows, dots, keyboard and swipe) and entrance animations
- Contact form, protected by rate limiting
- Fully **responsive**: phone, tablet and desktop

### Job seekers
- Register / log in, protected by **Cloudflare Turnstile** CAPTCHA
- **Profile** with job title, location, experience, bio, portfolio, **profile picture** and **resume (PDF)**
- **Apply** to jobs with an optional cover letter; **withdraw** an application (re-applying reopens it)
- **Save** jobs for later; see application deadlines and "Applications Closed" when they pass
- **Premium** upgrade (10 €, one-time) through **Stripe Checkout**: a golden check next to the name, visible to employers too
- **Delete account** with all personal data (GDPR "right to be forgotten")

### Employers
- Post jobs for their company and change their status (draft → active → closed)
- See applicants with profile, picture and resume; move applications through
  `PENDING → REVIEWED → SHORTLISTED → INTERVIEWED → OFFERED / REJECTED`
- Keep **private notes** on each applicant (never shown to the job seeker)

### Admins
- Create, edit and delete companies
- Find users by email, promote them to employer and assign them a company
- Read and close contact messages (paginated, sortable)

---

## 🏛 Architecture

### Backend: hexagonal architecture (Ports & Adapters)

The business logic does not depend on the web, the database or any outside service: they plug into it through interfaces.

```
                 ┌──────────────────────── infrastructure ─────────────────────────┐
 HTTP request ──►│ Controller (implements the generated OpenAPI interface)          │
                 │      │                                                           │
                 │      ▼                       ┌────────── application ──────────┐ │
                 │  UseCase (port in) ─────────►│ Service (one per use case)      │ │
                 │                              └───────────────┬─────────────────┘ │
                 │                                              ▼                   │
                 │  Adapter ◄──────────────────────── Port out (interface)          │
                 │   ├─ JPA repositories ─────► PostgreSQL                          │
                 │   ├─ StripePaymentAdapter ─► Stripe                              │
                 │   ├─ TurnstileCaptchaVerifier ─► Cloudflare                      │
                 │   └─ ProfileFileSanitizerAdapter                                 │
                 └──────────────────────────────────────────────────────────────────┘
```

| Maven module | Contains |
|---|---|
| `model` | Domain classes and their rules (`Job`, `JobApplication`, `JobLeafUser`, `ProfileFile`…), domain exceptions, **ports** (interfaces) |
| `application` | **Services**, one per use case (`ApplyForJobService`, `ConfirmPremiumPaymentService`…) |
| `apis` | The **OpenAPI 3** contract (`openapi.yaml`). Controller interfaces and DTOs are generated from it (API-first) |
| `infrastructure` | **Adapters**: REST controllers, JPA entities and repositories, security, Stripe, Turnstile, file sanitizing, caching, the Spring Boot app |

Design patterns used: **Repository, Adapter, Ports & Adapters, DTO, Mapper, Dependency Injection, Strategy (CSRF / CORS / rate-limit configuration), Builder, Proxy (transactions and caching)**.

### Production

```
Browser ──HTTPS──► Vercel  (job-leaf.vercel.app)
                   ├─ React app (static files)
                   └─ /jobleaf/*  ──proxy──► Render (Docker, Frankfurt): Spring Boot API
                                              ├─► Supabase PostgreSQL
                                              ├─► Stripe (test mode)
                                              ├─► Cloudflare Turnstile
                                              └─► Grafana Cloud (logs + traces)
```

Vercel forwards `/jobleaf/*` to the backend, so for the browser the site and the API share **one domain**. This keeps the
HttpOnly login cookie and the CSRF cookie working without weakening them (no `SameSite=None`, no cross-site cookies).

### Frontend

React single-page app: `pages` (one per route), `components` (reusable UI), `context` (global state: auth, jobs, companies, theme),
`services` (one function per API call), `config` (endpoints and the axios client with interceptors).

---

## 🧰 Tech stack

| Area | Technologies |
|---|---|
| **Backend** | Java 25, Spring Boot 4.1 (Web MVC, Security, Data JPA, Validation, Cache, Actuator), Hibernate + **Envers** (audit history), **Liquibase** (migrations), **jjwt** (JWT), **Caffeine** (cache), **Bucket4j** (rate limiting), Java ImageIO (image re-encoding) and byte-level PDF inspection (file sanitizing), Lombok, OpenAPI Generator |
| **Database** | PostgreSQL 16 (Supabase in production) |
| **Frontend** | React 19, Vite 7, React Router 7, Tailwind CSS 4, axios, js-cookie |
| **Integrations** | Stripe Checkout, Cloudflare Turnstile |
| **Observability** | Micrometer, OpenTelemetry, Grafana, Loki (logs), Tempo (traces), Prometheus (metrics) |
| **Quality** | JUnit 5, Mockito, AssertJ, Spring MockMvc, JaCoCo, SonarQube, ESLint |
| **Delivery** | Docker, Docker Compose, GitHub Actions, Vercel, Render |

---

## 🔐 Security

| Threat / requirement | Protection | Where |
|---|---|---|
| **Authentication** | Email + password (**BCrypt**), short-lived **JWT** (1 h) in an `HttpOnly`, `Secure`, `SameSite=Lax` cookie. Same error and same response time for unknown email and wrong password | `JobLeafEmailPwdAuthenticationProvider`, `JwtTokenIssuerAdapter`, `AccessTokenCookies`, `JwtTokenValidatorFilter` |
| **Authorization** | Every endpoint allowed per role (`JOB_SEEKER`, `EMPLOYER`, `ADMIN`), everything else `denyAll()`. Services re-check the role in the database and ownership of the data (an employer only sees their own company: other companies answer 404) | `PathsConfig`, `JobLeafSecurityConfig`, services |
| **CSRF** | Double-submit cookie: `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header on every state-changing request | `JobLeafSecurityConfig`, `httpClient.js` |
| **XSS** | React escapes all output, strict **Content-Security-Policy**, HttpOnly login cookie, links limited to `http(s)://` | `vercel.json`, `vite.config.js`, `safeUrl.js` |
| **SQL injection** | JPA / JPQL with bound parameters only, Criteria API for dynamic filters, sort fields from an `enum` | `*JpaRepository`, `ContactSort` |
| **File size** | 10 MB per file, checked in the browser, by Spring (413) and in the domain | `application.properties`, `ProfileFile` |
| **File types** | Allowed extensions (`png`, `jpg`, `jpeg`, `pdf`) **and** content checked by magic bytes; both must match | `ProfileFileKind`, `ProfileFileType` |
| **Hidden content (steganography)** | **Content Disarm & Reconstruction**: images are re-drawn as a new JPEG (metadata and appended data dropped, image bombs over 40 MP refused); PDFs with JavaScript, launch actions, embedded files or data after `%%EOF` are refused | `ProfileFileSanitizerAdapter` |
| **Brute force & spam** | Per-IP **rate limiting** (login 5/min, register 3/10 min, contact 3/min) → `429` with `Retry-After` | `RateLimitFilter`, `RateLimitRule` |
| **Bots** | **Cloudflare Turnstile** on login and register, verified server-side, fail-closed | `CaptchaFilter`, `TurnstileCaptchaVerifier` |
| **Security headers** | CSP, HSTS, X-Frame-Options, X-Content-Type-Options, Referrer-Policy, Permissions-Policy → **A+** | `vercel.json`, `JobLeafSecurityConfig`, `.htaccess` |
| **Web server rules** | `.htaccess` for Apache hosts: blocks hidden/config/backup files and folder listings, forces HTTPS, sends the headers (tested with the local Apache image) | `frontend/public/.htaccess`, `frontend/apache/Dockerfile` |
| **Payments** | Card data never touches JobLeaf (Stripe-hosted page); Premium is granted only after the backend verifies the payment **with Stripe** (paid, same user, right amount) | `StripePaymentAdapter`, `CheckoutResult` |
| **Secrets** | Only in environment variables (never in Git); missing settings stop the app at startup | `application.properties`, `.env.example` |
| **Privacy** | Account deletion removes the user, profile, files, applications **and their audit history**; logs contain ids only | `DeleteMyAccountService`, `UserRepositoryAdapter` |

---

## 🧩 Challenges solved

The problems met along the way and how they were solved. Each one taught something about building a real application.

### Security

| Problem | Solution |
|---|---|
| Storing the JWT in `localStorage` would let any XSS steal the session | JWT in an **HttpOnly** cookie that JavaScript cannot read |
| Right after logging in, the first request failed with **403**: Spring rotated the CSRF token on login | `NullAuthenticatedSessionStrategy` on the CSRF configuration and the plain (unmasked) token handler, so the cookie the frontend reads stays valid |
| Logins answered faster for unknown emails, revealing which accounts exist | A dummy BCrypt comparison for unknown emails (a random value, regenerated at every start), and one error message for both cases |
| "Delete my account" left personal data in the **Envers** audit tables | The deletion also removes the user's rows from `users_aud`, `profiles_aud` and `job_applications_aud`, in one transaction |
| A paid Premium could be faked by editing the success URL | The browser only sends the Stripe session id; the backend asks **Stripe** whether it is paid, by this user, for exactly 10 EUR |
| Uploaded files could carry hidden payloads | Magic-byte detection plus Content Disarm & Reconstruction (re-encoded images, PDF inspection) |
| Errors were hard to trace back from a user report | Every error response (`ProblemDetail`) carries the **`traceId`**, the same id as in the logs and in Tempo |
| SonarQube flagged an unused `orElseThrow`, a possible NPE, record `equals` on a `byte[]` and a hard-coded password | Refactored each one; the three "password" hotspots were reviewed as false positives (a field name and a masked `***`) |

### Data & performance

| Problem | Solution |
|---|---|
| Lists stored inside single columns (`"Sydney,London"`, JSON arrays) broke the normal forms | A Liquibase migration moved them to `company_locations`, `job_requirements` and `job_benefits`, keeping the order (verified on real data before running it) |
| The public company list (30 companies, 1000 jobs) was the heaviest and most requested call | **Caffeine** cache (10 min, `sync = true`, transaction-aware) with eviction on every company or job change: ~400 ms → ~10 ms |
| Loading related collections caused N+1 queries | `@BatchSize`, `join fetch` in the queries, and a JPQL projection that reads profiles **without** the file bytes |
| Every profile read would have loaded megabytes of files | Files have their own endpoints and are loaded only when shown (blob URLs in the browser) |
| All mock jobs had deadlines in the past, so nobody could apply | A data migration shifted the mock jobs' dates forward by the same offset |
| Two people applying at once could break the applicant counter | Atomic JPQL `UPDATE … SET applications_count = applications_count + 1` |

### Production & hosting

| Problem | Solution |
|---|---|
| Frontend and backend on different domains break HttpOnly and CSRF cookies | **Vercel proxy** (`/jobleaf/*` → Render): one domain for the browser |
| Configuration silently fell back to `localhost` values | Every environment setting is a **required** variable without a default; locally they come from `backend/docker/.env` (imported by Spring) |
| Supabase's direct connection is IPv6-only, Render is IPv4 | Supabase **Session pooler** connection |
| The first deploy failed: `schema "jobleaf" does not exist` (locally Docker had created it) | Schema created once in Supabase; Liquibase builds everything else |
| Rate limiting would have counted every user as the proxy's IP | `server.forward-headers-strategy=native` with trusted proxies, so each visitor's real IP is used |
| Turnstile failed with error `110200` | The production hostname registered on the widget; local development keeps Cloudflare's test keys |
| The build-time CSP blocked profile pictures (`blob:` URLs) | `img-src 'self' data: blob: https:`, aligned in `vite.config.js`, `vercel.json` and `.htaccess` |
| Pull request previews failed: variables were set for Production only | The `VITE_*` variables enabled for the Preview environment too |
| A Maven `clean` deleted classes under a running app (`NoClassDefFoundError`) | Builds without `clean` while the app runs; restart after a rebuild |

### Frontend

| Problem | Solution |
|---|---|
| React `StrictMode` sent every request twice in development | `AbortController` cleanups and guards in effects |
| A closed browser tab during a download was logged as a server error | Client disconnects are recognized and handled quietly |
| On phones, company logos shrank to nothing and the company page was wider than the screen | `shrink-0`, layouts that stack on small screens, wrapping rows, a 2 × 2 tab grid |
| The golden Premium badge showed only a white check in the mobile menu | Each SVG gradient gets a unique id (`useId`): a shared id pointed to the hidden desktop badge |
| The mobile menu had no account pages | Role-based links added to the mobile menu |
| The profile menu stayed open on outside clicks | Outside-click and `Escape` handling with a cleanup |
| 26 ESLint errors (unused code, hooks rules, Fast Refresh) | Cleaned up; context hooks moved to their own files; `npm run lint` added to the pipeline |

---

## 📁 Project structure

```
JobLeaf/
├── .github/workflows/pipeline.yml   CI: backend build + tests, frontend lint + build
├── backend/
│   ├── model/                       domain + ports
│   ├── application/                 services (use cases)
│   ├── apis/openapi/openapi.yaml    API contract (API-first)
│   ├── infrastructure/              Spring Boot app: controllers, JPA, security, adapters
│   │   └── src/main/resources/
│   │       ├── application.properties
│   │       └── db/changelog/        Liquibase migrations
│   ├── docker/
│   │   ├── docker-compose.yml       PostgreSQL, SonarQube, Grafana, Loki, Tempo, Prometheus
│   │   └── .env.example             every environment variable
│   └── Dockerfile                   production image
└── frontend/
    ├── src/
    │   ├── pages/  components/  context/  contexts/  services/  config/  utils/
    │   ├── index.css                Tailwind setup, theme, base styles
    │   └── App.css                  animations
    ├── seo/                         robots.txt and sitemap.xml templates
    ├── public/.htaccess             Apache rules
    ├── apache/Dockerfile            local Apache to test .htaccess
    ├── vercel.json                  proxy, routes, security headers
    └── vite.config.js               required variables, CSP, SEO files
```

---

## 🚀 Running locally

### Prerequisites
- **Java 25**, **Node.js 24**, **Docker Desktop**

### 1. Environment
```bash
cp backend/docker/.env.example backend/docker/.env
```
Fill in your own values (database password, a random `JWT_SECRET_KEY` of at least 32 characters, a Stripe **test** key).
The Cloudflare **test** keys in the example work locally as they are.

### 2. Database and monitoring
```bash
cd backend/docker
docker compose up -d
```
PostgreSQL on `5432`, Grafana on `3000`, SonarQube on `9000`.

### 3. Backend
```bash
cd backend
./mvnw install
java -jar infrastructure/target/job-leaf.jar
```
Or run `JobLeafApplication` from the IDE. Liquibase creates the tables and the mock data on the first start.
API on `http://localhost:8080/jobleaf`, health on `http://localhost:8080/actuator/health`.

### 4. Frontend
```bash
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173**. The development values are in `frontend/.env.development`.

### Stop
```bash
docker compose down        # keeps the data; add -v only to delete it
```

---

## ⚙️ Configuration

Every value that differs between environments comes from an environment variable, **without defaults**: a missing one stops
the backend (or the frontend build) and names it. The full list with examples is in [`backend/docker/.env.example`](backend/docker/.env.example).

### Backend (Render in production)

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET_KEY`, `JWT_EXPIRATION`, `JWT_COOKIE_SECURE` | Login tokens |
| `CORS_ALLOWED_ORIGINS`, `FRONTEND_URL` | Allowed browser origin, Stripe return address |
| `FORWARD_HEADERS_STRATEGY`, `TRUSTED_PROXIES` | Real client IP behind proxies |
| `RATE_LIMIT_ENABLED`, `CAPTCHA_ENABLED`, `TURNSTILE_SECRET_KEY` | Abuse protection |
| `STRIPE_SECRET_KEY` | Payments (test mode) |
| `HEALTH_SHOW_DETAILS` | `/actuator/health` details (`never` in production) |
| `OTEL_*`, `TRACING_SAMPLING_PROBABILITY` | Logs and traces export (Grafana) |
| `PORT` | Set by Render |

### Frontend (Vercel in production)

| Variable | Purpose |
|---|---|
| `VITE_API_BASE_URL` | API address (`/jobleaf` in production, through the proxy) |
| `VITE_SITE_URL` | Site address for canonical link, `robots.txt`, `sitemap.xml` |
| `VITE_TURNSTILE_SITE_KEY` | Public key of the CAPTCHA widget |

---

## 🧪 Testing & quality

- **409 automated tests**: domain rules, services (Mockito), web layer through the real security chain (MockMvc: 401/403, CSRF, validation, error format), persistence adapters, caching, Stripe and Cloudflare against mocked servers, file sanitizing
- **JaCoCo** coverage reports, analyzed in **SonarQube** (bugs and vulnerabilities fixed, hotspots reviewed)
- **ESLint** with React hooks rules: zero errors
- **GitHub Actions** on every push and pull request: `mvnw clean verify`, `npm run lint`, `npm run build`

```bash
cd backend && ./mvnw verify      # backend tests + coverage
cd frontend && npm run lint      # frontend lint
```

---

## 📦 Deployment

| Part | Host | How |
|---|---|---|
| Frontend | **Vercel** | builds `frontend/` (Vite); proxy, routes and security headers from `vercel.json` |
| Backend | **Render** | Docker image from `backend/Dockerfile`, health check `/actuator/health` |
| Database | **Supabase** | PostgreSQL; schema and data created by Liquibase |
| Logs & traces | **Grafana Cloud** | OpenTelemetry (OTLP) from the backend |

**Git flow:** feature branches → pull request into `production` → GitHub Actions runs the pipeline → after merge, Vercel and Render
deploy automatically. Pull requests also get a Vercel preview.

---

## 📊 Observability

- **Request log** for every call: user id, method, path, status and duration, with sensitive query parameters masked
  (`RequestLoggingFilter`); business events (applied, withdrew, bought Premium, deleted account) logged with ids only
- **Logs → Loki** and **traces → Tempo** through OpenTelemetry; every log line and every error response carries the `traceId`
- **Metrics** (requests, JVM, database pool, cache hit rate) at `/actuator/prometheus`, scraped by Prometheus locally
- `/actuator/info` shows only the project name, version, description and contact

In Grafana: **Explore → Loki** → `{service_name="jobleaf"}`.

---

## 👤 Author

**Avram Sebastian** · [github.com/avramsebastian](https://github.com/avramsebastian)

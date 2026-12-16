# PromptForge AI

An AI Prompt Optimization Studio that helps developers create, version, compare, evaluate, and analyze prompts for software development tasks.

## Tech Stack

- **Backend**: Java 21, Spring Boot 3.4, Maven, Spring Data JPA, Flyway, MySQL 8.4
- **Frontend**: React 18, JavaScript, Vite, Tailwind CSS v4
- **LLM Integration**: Modular `LlmClient` abstraction with built-in `MockLlmClient` and `OpenAiCompatibleLlmClient` (supports OpenAI, Gemini OpenAI-compatible, Groq, OpenRouter, or local Ollama)

## Implemented Features

- **Prompt Library & Versioning** (`/`): Prompt CRUD, search/category/archive filters, immutable `v1, v2, ...` templates, active version switching, and single-prompt playground with live pre-flight token estimates.
- **Prompt A/B Comparison** (`/compare`): Select two prompts/versions independently, run against shared task input and variables (with partial-failure preservation), view side-by-side outputs/tokens/cost/latency, and inspect saved comparison history.
- **Evaluation Engine** (`/evaluations` & `/compare`): Weighted 4-criterion rubric (`35%` Correctness, `25%` Completeness, `20%` Adherence, `20%` Clarity, `1–5` per criterion -> `0–100` score computed in Java) with explicit tie handling, using `AI_LLM_JUDGE` when a live LLM provider is active or clearly labeled `DETERMINISTIC_RULE_BASED` scoring otherwise.
- **Analytics** (`/analytics`): Persisted telemetry KPIs (executions, comparisons, average evaluation score, separated `ACTUAL` vs. `ESTIMATED` tokens, estimated USD cost), prompt comparison performance, and historical comparisons.

## Local Quick Start

Spring Boot does **not** automatically load a `.env` file from the repository root. Export the required environment variables in your shell session (or IDE run configuration) before starting the backend.

1. **Start MySQL 8.4**
   Ensure MySQL is running on `127.0.0.1:3306`. Flyway automatically creates the `promptforge` database (`createDatabaseIfNotExist=true`), applies schema migrations, and seeds starter prompts on first boot.

2. **Set Environment Variables & Run Backend (PowerShell)**
   ```powershell
   cd backend

   # Required for MySQL dev profile
   $env:DB_USERNAME = "root"
   $env:DB_PASSWORD = "<YOUR_MYSQL_PASSWORD>"

   # Optional: customize DB_URL if not using localhost:3306/promptforge
   # $env:DB_URL = "jdbc:mysql://127.0.0.1:3306/promptforge?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"

   # LLM provider: "mock" (default, no API key needed) or "openai-compatible"
   $env:LLM_PROVIDER = "mock"
   # When using a live OpenAI-compatible provider:
   # $env:LLM_PROVIDER = "openai-compatible"
   # $env:LLM_BASE_URL = "https://api.openai.com/v1"
   # $env:LLM_API_KEY = "<YOUR_API_KEY>"
   # $env:LLM_DEFAULT_MODEL = "gpt-4o-mini"

   .\mvnw.cmd spring-boot:run
   ```
   Verify the backend is ready by checking `http://localhost:8080/actuator/health` (`{"status":"UP"}`).
   *(See [`.env.example`](.env.example) for the complete list of supported environment variables. On Windows behind a local root CA, pass `"-Djavax.net.ssl.trustStoreType=Windows-ROOT"` if Maven Wrapper needs to download dependencies.)*

3. **Run Frontend (Vite)**
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Leave `VITE_API_BASE_URL` unset during local `vite dev` so Vite proxies `/api/*` and `/actuator/*` directly to `http://localhost:8080` without CORS friction (or set `VITE_API_BASE_URL=http://localhost:8080` with `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173`). Open `http://localhost:5173`.

## Running Tests & Production Build

- **Backend** (H2 in `MODE=MySQL` + Flyway + local HTTP stub for `openai-compatible` integration):
  ```powershell
  cd backend
  .\mvnw.cmd test
  ```
- **Frontend** (Vitest + Vite production build):
  ```powershell
  cd frontend
  npm test
  npm run build
  ```

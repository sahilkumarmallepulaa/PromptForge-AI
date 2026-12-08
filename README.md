# PromptForge AI

An AI Prompt Optimization Studio that helps developers create, version, compare, evaluate, and analyze prompts for software development tasks.

## Tech Stack

- **Backend**: Java 21, Spring Boot 3.4, Maven, Spring Data JPA, Flyway, MySQL 8.4
- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS v4
- **LLM Integration**: Modular `LlmClient` abstraction with built-in `MockLlmClient` and `OpenAiCompatibleLlmClient` (supports OpenAI, Gemini OpenAI-compatible, Groq, OpenRouter, or local Ollama)

## Day 1 MVP Scope (Implemented)

- **Modular Monolithic Backend** (`backend/`):
  - Prompt Library CRUD (`/api/v1/prompts`)
  - Immutable Prompt Versioning (`v1, v2, ...` + active version switching)
  - Single Prompt Execution (`/api/v1/prompts/{id}/versions/{versionId}/run`)
  - Strict separation of `ACTUAL` (provider-reported) vs. `ESTIMATED` (local pre-call/fallback) token usage and USD cost estimation
  - Flyway migrations (`V1__init_schema.sql`, `V2__seed_sample_prompts.sql`)
  - Centralized `GlobalExceptionHandler`
- **React + Vite Dashboard** (`frontend/`):
  - Sidebar navigation & provider status indicator
  - Prompt Library with search, category filter, and archived toggle
  - Native accessible `<dialog>` modals for Create/Edit and Delete confirmation
  - Version History & immutable iteration builder
  - Prompt Playground with dynamic `{{variable}}` detection, live pre-flight token estimates, execution output viewer, and `ACTUAL` vs. `ESTIMATED` token badges

## Local Quick Start

1. **Configure Environment**
   ```bash
   cp .env.example .env
   ```
   By default, `LLM_PROVIDER=mock` runs locally without requiring an external API key. To use a live model, set `LLM_PROVIDER=openai-compatible`, `LLM_BASE_URL`, `LLM_API_KEY`, and `LLM_DEFAULT_MODEL`.

2. **Start MySQL 8.4**
   Ensure MySQL is running on `127.0.0.1:3306` and update `DB_USERNAME` / `DB_PASSWORD` in `.env` (or environment variables). Flyway automatically creates the schema and seeds 3 developer starter prompts on first boot.

3. **Run Backend (Spring Boot)**
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
   *(If Maven Wrapper needs to download dependencies on Windows behind a Windows Root CA, pass `"-Djavax.net.ssl.trustStoreType=Windows-ROOT"`.)*

4. **Run Frontend (Vite)**
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Open `http://localhost:5173`. Vite proxies `/api/*` requests to `http://localhost:8080`.

## Running Tests

- **Backend** (runs against in-memory H2 in `MODE=MySQL` with Flyway migrations):
  ```powershell
  cd backend
  .\mvnw.cmd test
  ```
- **Frontend**:
  ```powershell
  cd frontend
  npm test
  npm run build
  ```

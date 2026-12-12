# AI Mentor, Daily Learning Tasks & Adaptive Knowledge Assessment Guide

## Overview

This enhancement connects three adaptive learning systems across `learning-service`, `gateway-service`, MySQL (`ai_learning_db`), and the Angular frontend:

1. **Daily Learning Tasks (`/api/v1/daily-tasks/**`)**
   - Converts each user's personalized learning plan into manageable daily activities scaled by `dailyAvailability` (`15 minutes`, `30 minutes`, `1 hour`, `2 hours`, `More than 2 hours`) and `preferredSchedule` (`Daily`, `Weekdays`, `Weekends`, `Flexible`).
   - Preserves module prerequisite ordering, adds module revision & assessment checkpoints, tracks `PENDING` -> `IN_PROGRESS` -> `PAUSED` -> `COMPLETED` -> `RESCHEDULED` state without auto-completing tasks on open, calculates daily streaks, and supports automatic rescheduling of unfinished overdue tasks.

2. **Adaptive Knowledge Assessment (`/api/v1/assessments/**`)**
   - Supports `MCQ_SINGLE`, `MCQ_MULTI`, `TRUE_FALSE`, `FILL_BLANK`, `SHORT_ANSWER`, `PRACTICAL`, and `SCENARIO` question types.
   - Answer keys and explanations are stripped from `GET /api/v1/assessments/{id}/questions` prior to submission.
   - Configurable adaptive performance bands (`app.assessment.thresholds.*` in `learning-service/src/main/resources/application.yml`):
     - `strong-min` (default `85%`): Recommends advancing to the next module.
     - `good-min` (default `70%`): Recommends brief revision and progression.
     - `partial-min` (default `50%`): Schedules targeted revision tasks and extra practice.
     - Below `partial-min`: Recommends revisiting lessons and practicing with AI Mentor while keeping retries unlocked.
   - Admins can generate AI draft questions grounded in module content (`POST /api/v1/assessments/{id}/generate-questions`) which remain `DRAFT_AI` (`active = false`) until explicitly approved (`PUT /api/v1/assessments/questions/{questionId}/publish`).

3. **Provider-Independent AI Mentor (`/api/v1/mentor/**`)**
   - Backend-only integration via `HttpLlmProviderClient` supporting OpenAI, Google Gemini, Anthropic Claude, and local Ollama instances.
   - Enforces per-user JWT ownership, prompt-injection delimiter isolation around module content, rate limiting (`AI_RATE_LIMIT_PER_MINUTE`), token usage + USD cost tracking, and conversation history search/delete/feedback.
   - When no external AI provider is configured, `/api/v1/mentor/chat` returns a clear setup guide (`providerConfigured: false`) instead of fabricated answers.

---

## AI Provider Configuration

Set backend environment variables on `learning-service` (never place API keys in Angular environment files):

| Variable | Description | Default |
|---|---|---|
| `AI_PROVIDER` | `openai`, `gemini`, `anthropic`, `ollama`, `auto`, or `none` | `none` |
| `OPENAI_API_KEY` | OpenAI secret key | *(empty)* |
| `OPENAI_MODEL` | OpenAI chat model | `gpt-4o-mini` |
| `GEMINI_API_KEY` | Google Gemini API key | *(empty)* |
| `GEMINI_MODEL` | Gemini model | `gemini-2.0-flash` |
| `ANTHROPIC_API_KEY` | Anthropic Claude API key | *(empty)* |
| `ANTHROPIC_MODEL` | Claude model | `claude-3-5-haiku-latest` |
| `OLLAMA_BASE_URL` | Local Ollama server URL (e.g. `http://localhost:11434`) | *(empty)* |
| `OLLAMA_MODEL` | Local Ollama model name | `llama3.2` |
| `AI_MAX_CONTEXT_MESSAGES` | Conversation turns kept in prompt context | `12` |
| `AI_MAX_OUTPUT_TOKENS` | Max response tokens | `900` |
| `AI_RATE_LIMIT_PER_MINUTE` | Per-user requests/minute cap | `20` |
| `ASSESSMENT_STRONG_MIN` | Threshold for Strong recommendation band | `85` |
| `ASSESSMENT_GOOD_MIN` | Threshold for Good / passing band | `70` |
| `ASSESSMENT_PARTIAL_MIN` | Threshold for Partial understanding band | `50` |

---

## Database Migration

- Full schema: [database/schema.sql](../database/schema.sql)
- Incremental delta for existing databases: [database/mentor_tasks_assessments_delta.sql](../database/mentor_tasks_assessments_delta.sql)

Added tables in `ai_learning_db`:
- `daily_learning_tasks`
- `assessments`
- `assessment_questions`
- `assessment_attempts`
- `assessment_responses`
- `learning_recommendations`
- `mentor_conversations`
- `mentor_messages`
- `mentor_feedback`

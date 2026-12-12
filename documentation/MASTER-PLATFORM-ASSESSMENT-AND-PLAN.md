# Phase 0: Existing Application Analysis & Learner Knowledge Model Architecture Plan

## 1. Existing Feature Inventory (Verified Against Codebase)

| Capability | Current Status | Existing Implementation | Required Enhancement |
|---|---|---|---|
| **AI Mentor** | **Working** | `MentorComponent`, `ChatbotComponent`, `MentorService`, `MentorController` (`/api/v1/mentor/chat`), `HttpLlmProviderClient` (`OpenAI`, `Gemini`, `Anthropic`, `Ollama`), Socratic/Guided/Practice/Direct modes, 5 Teaching Modes, EN/HI/MR support, Voice STT/TTS, Visual image analysis. | Integrate prerequisite checking & live topic knowledge states from the **Learner Knowledge Model**; ensure simple vs. complex tiered model routing & response caching. |
| **Context Awareness** | **Working (Partial on Topic Dependencies)** | `MentorService` injects `LearningPlan`, active `LearningModule`, completed modules, `LearnerMemory`, `MisconceptionRecord`, and top-3 `RagChunk` citations. | Dynamically retrieve relevant **Learner Knowledge Model** nodes, prerequisite mastery gaps, and last-evaluated confidence scores with strict token budget limits instead of flat lists. |
| **RAG** | **Working** | `RagKnowledgeService` ingests modules, Markdown, PDF, DOCX, PPTX, code files; chunks with headings & overlap; hybrid embedding + lexical cosine retrieval; admin approval gate; section citations. | Explicitly classify and return three-tier attribution (`Approved Course Content`, `General LLM Knowledge`, `Unverified Notice`) plus retrieval quality relevance summary and strict document access checks. |
| **Learner Memory** | **Working (Needs Clear-All Control)** | `CompanionMemoryService` + `LearnerMemory` CRUD (`/api/v1/companion/memories/**`) with edit/delete and UI in `LearningContextPanelComponent`. | Add `DELETE /api/v1/companion/memories` ("Clear Learning Memory") + confirmation control and link topic state updates cleanly without storing sensitive PII. |
| **Learner Knowledge Model** | **Missing (Critical Foundation)** | Progress was tracked only per module (`LearningProgress`) and loose text strings (`LearnerMemory`, `AssessmentAttempt.topicBreakdownJson`). No structured topic dependency DAG, no 7-state model, no evidence ledger. | Build **Learner Knowledge Model** (`LearnerTopicKnowledge` entity, 7 exact states `NOT_STARTED`..`NEEDS_REVISION`, confidence estimates `0-100%` with previous score, evidence log, prerequisite topic dependencies, and Knowledge Map UI). |
| **Teaching Modes** | **Working** | `BEGINNER`, `DETAILED`, `PRACTICAL`, `INTERVIEW`, `EXPERT` modes + `DIRECT`, `SOCRATIC`, `GUIDED`, `PRACTICE` interaction flows. | Combine selected mode + Knowledge Model topic state so explanations adapt automatically to prerequisite gaps. |
| **Assessments** | **Working** | `AssessmentService`, `AssessmentSeeder`, `AssessmentsComponent` with 7 question types, configurable `85/70/50` bands, weak-topic `DailyLearningTask` scheduling, and `DRAFT_AI` admin approval. | Feed per-topic assessment results directly into `LearnerTopicKnowledge` evidence & confidence calculation; block premature advancement recommendations when foundational topic dependencies are unmet. |
| **Daily Learning** | **Working** | `DailyTaskSchedulerService`, `DailyLearningTask`, `DailyLearningComponent`, overdue auto-reschedule, streak sync. | Ensure opening a task (`startTask`) sets `INTRODUCED`/`LEARNING` at most without inflating confidence; only verified completion (`EXERCISE`, `MINI_PROJECT`, `QUIZ`) contributes weighted evidence. |
| **Code Playground & Voice/Visual** | **Working** | `CodePlaygroundService` (Java, Python, JS, TS, SQL; static checks, output comparison, external isolated `CODE_SANDBOX_URL` adapter), `VisualLearningPanelComponent`, Web Speech STT/TTS. | Connect verified code exercise output matches (`comparisonMatched == true`) and Socratic/interview evaluations into `LearnerTopicKnowledge` evidence! |
| **Analytics & Admin** | **Working (Needs Cost Tiering)** | `ProjectAndInterviewService.getLearningInsights`, `ProgressPageComponent`, `CompanionAdminService`, `AdminPanelComponent` `AI Companion Governance` tab. | Add Knowledge Map dashboard (overall coverage, state distribution, improvement over time, dependency graph) + tiered model routing (`simple` vs `complex`), response caching, and daily per-user token quota checks. |

---

## 2. Database Impact Analysis (Strictly Additive)

1. **New Table `learner_topic_knowledge`** (`ai_learning_db`):
   - Columns: `id`, `user_id`, `domain_name`, `topic_key` (`UNIQUE (user_id, topic_key)`), `topic_title`, `knowledge_state` (`NOT_STARTED`, `INTRODUCED`, `LEARNING`, `PARTIALLY_UNDERSTOOD`, `UNDERSTOOD`, `MASTERED`, `NEEDS_REVISION`), `confidence_score`, `previous_confidence_score`, `prerequisites_json`, `evidence_summary_json`, `assessment_history_json`, `last_evaluated_at`, `updated_at`.
   - Indexed by `(user_id, knowledge_state)`.
2. **Preserve Existing Tables**: Zero destructive `DROP` or breaking `ALTER` statements against existing tables (`users`, `learning_modules`, `learning_plans`, `learning_progress`, `daily_learning_tasks`, `assessments`, `mentor_*`, `rag_*`, `revision_items`, `guided_projects`, `interview_sessions`).

---

## 3. Target Architecture & Dependency Map

```
Assessments (Topic Scores) ────────┐
Verified Code Exercises & Projects ┼──▶ LearnerKnowledgeService ──▶ Topic DAG + Confidence Score
Spaced Repetition (SM-2) & Socratic┘         │                            │
                                             ▼                            ▼
                              Prerequisite Dependency Check      Knowledge Map UI + Next Best Action
                                             │
                                             ▼
                  MentorService + RagKnowledgeService + DailyTaskSchedulerService
                                             │
                                             ▼
                  Tiered HttpLlmProviderClient (Simple vs Complex Model, Cache, Daily Quota)
```

### API Contracts Added (Under Existing `/api/v1/companion/**` Gateway Route)
- `GET /api/v1/companion/knowledge-model` — Returns full domain-grouped Knowledge Map, topic states, dependencies, confidence estimates, and next recommended action.
- `POST /api/v1/companion/knowledge-model/evidence` — Records verified evidence (Socratic check, practical coding exercise, self-initiated review) cleanly while rejecting unverified chat-only claims from inflating mastery.
- `DELETE /api/v1/companion/memories` — Clear all personal learning memories for the authenticated user (`4.4` requirement).

# AI Learning Platform – Registration, Enrollment & Personalized Learning Plan API Guide

## 1. End-to-End Registration & Onboarding Flow

1. **Create Account** (`POST /api/v1/auth/register` or `/api/v1/auth/signup`):
   - Validates `firstName`, `lastName`, valid & unique `email`, strong `password` (`PasswordPolicy`), matching `confirmPassword`, and at least one active `interestIds` entry.
   - Assigns `ROLE_USER` and dispatches a 6-digit email verification code.
2. **Verify Email** (`POST /api/v1/auth/verify-email`):
   - Confirms the 6-digit OTP and marks `emailVerified = true`.
3. **Sign In** (`POST /api/v1/auth/login`):
   - Authenticates by **email or username** and returns a JWT token + user roles.
4. **Onboarding Wizard** (`POST /api/v1/learning-profile`):
   - Collects Learning Experience (`Absolute Beginner`, `Beginner`, `Intermediate`, `Advanced`), multiple Learning Objectives, optional Technical Background, Daily Availability, Preferred Schedule, and updated Interests.
5. **Personalized Learning Plan & 6-Phase Roadmap** (`POST /api/v1/learning-plans/generate` & `POST /api/v1/learning/roadmap/generate`):
   - Generates a sequential 6-phase curriculum starting from zero knowledge for Absolute Beginners.
6. **Learning Dashboard & Module Progress** (`GET /api/v1/learning-modules`, `POST /api/v1/learning-progress`):
   - Tracks module completion, XP, streaks, and Free vs. Paid module availability.

---

## 2. REST API Endpoints

### Auth, Interests & Learning Profile (`auth-service` via Gateway `:8080`)
- `POST /api/v1/auth/register` / `POST /api/v1/auth/signup` — Register new user with interests & password policy
- `POST /api/v1/auth/login` — Login by email or username
- `POST /api/v1/auth/verify-email` / `POST /api/v1/auth/resend-verification` — Email verification OTP
- `POST /api/v1/auth/forgot-password`, `/verify-reset-code`, `/reset-password` — Email-verified password recovery
- `GET /api/v1/interests` — Public list of active interest categories
- `GET /api/v1/interests/all` (`ROLE_ADMIN`) — Admin list of all interest categories
- `POST /api/v1/interests`, `PUT /api/v1/interests/{id}` (`ROLE_ADMIN`) — Create, edit, activate/deactivate interests
- `GET /api/v1/users/interests`, `PUT /api/v1/users/interests` — View or update user's selected interests anytime
- `POST /api/v1/learning-profile`, `GET /api/v1/learning-profile/me`, `PUT /api/v1/learning-profile/me` — Manage learning profile

### Learning Plans, Modules & Progress (`learning-service` via Gateway `:8080`)
- `POST /api/v1/learning-plans/generate` — Generate personalized learning plan
- `GET /api/v1/learning-plans/me?userId={id}` — Get user's active learning plan & recommended modules
- `GET /api/v1/learning-plans/{id}` — Fetch plan by ID
- `GET /api/v1/learning-modules?userId={id}&accessType={ALL|FREE|PAID|PREMIUM|COMING_SOON}` — Browse curriculum catalog
- `GET /api/v1/learning-modules/{id}?userId={id}` — Get full module content (returns `402 Payment Required` if locked)
- `GET /api/v1/learning-modules/recommended?userId={id}` — Get level & interest-recommended modules
- `POST /api/v1/learning-progress`, `PUT /api/v1/learning-progress/{id}`, `GET /api/v1/learning-progress/me?userId={id}` — Track module progress

---

## 3. Payment Gateway Integration Points (Paid & Premium Modules)

`LearningModule` classifies tracks as `FREE`, `PAID`, `PREMIUM`, or `COMING_SOON`.
- `FREE` modules are immediately accessible to authenticated learners.
- `PAID` and `PREMIUM` modules are protected by `LearningPlanService.hasModuleAccess(userId, module)` and return `HTTP 402 Payment Required` with `paymentRequired: true` if no `ModuleEnrollment` record exists.
- **Required external integration**:
  1. Integrate a payment provider (e.g., **Stripe Checkout** or **Razorpay**) to handle checkout sessions.
  2. Add a verified webhook endpoint (e.g., `POST /api/v1/learning-modules/webhooks/payment`) that validates the provider's webhook signature and inserts a `ModuleEnrollment` record (`userId`, `moduleId` or `accessTier = "ALL"`, `paymentReference`).
  3. Configure SMTP credentials (`SPRING_MAIL_HOST=email-smtp.<region>.amazonaws.com`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `APP_MAIL_ENABLED=true`) in production for email verification delivery.

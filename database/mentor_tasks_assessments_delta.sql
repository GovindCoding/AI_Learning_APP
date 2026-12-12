-- Incremental migration for AI Mentor, Daily Learning Tasks, and Adaptive Knowledge Assessment
USE ai_learning_db;

CREATE TABLE IF NOT EXISTS daily_learning_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NOT NULL,
    lesson_id VARCHAR(120),
    title VARCHAR(180) NOT NULL,
    description TEXT,
    learning_objective TEXT,
    task_type VARCHAR(40) NOT NULL,
    difficulty_level VARCHAR(30) NOT NULL DEFAULT 'ABSOLUTE_BEGINNER',
    estimated_duration_minutes INT NOT NULL DEFAULT 15,
    prerequisites TEXT,
    learning_resources TEXT,
    completion_criteria VARCHAR(255),
    scheduled_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    sequence_order INT NOT NULL DEFAULT 1,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_daily_tasks_user_date (user_id, scheduled_date),
    INDEX idx_daily_tasks_user_status (user_id, status),
    FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS assessments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    assessment_type VARCHAR(40) NOT NULL DEFAULT 'MODULE_QUIZ',
    passing_percentage INT NOT NULL DEFAULT 70,
    time_limit_minutes INT NOT NULL DEFAULT 15,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessments_module (module_id),
    FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS assessment_questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT NOT NULL,
    question TEXT NOT NULL,
    question_type VARCHAR(30) NOT NULL,
    options_json TEXT,
    correct_answer TEXT NOT NULL,
    rubric TEXT,
    explanation TEXT,
    difficulty_level VARCHAR(30) NOT NULL DEFAULT 'BEGINNER',
    topic VARCHAR(120) NOT NULL,
    marks INT NOT NULL DEFAULT 1,
    ai_generated BOOLEAN NOT NULL DEFAULT FALSE,
    review_status VARCHAR(30) NOT NULL DEFAULT 'APPROVED',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    INDEX idx_questions_assessment (assessment_id),
    FOREIGN KEY (assessment_id) REFERENCES assessments(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS assessment_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    score DOUBLE NOT NULL,
    total_questions INT NOT NULL,
    correct_answers INT NOT NULL,
    time_taken_seconds INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL,
    band VARCHAR(30) NOT NULL,
    topic_breakdown_json TEXT,
    recommendation_summary TEXT,
    attempted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_attempts_user (user_id),
    INDEX idx_attempts_assessment (assessment_id),
    FOREIGN KEY (assessment_id) REFERENCES assessments(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS assessment_responses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    submitted_answer TEXT,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    obtained_marks DOUBLE NOT NULL DEFAULT 0.0,
    feedback TEXT,
    INDEX idx_responses_attempt (attempt_id),
    FOREIGN KEY (attempt_id) REFERENCES assessment_attempts(id) ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES assessment_questions(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS learning_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NULL,
    topic VARCHAR(120) NOT NULL,
    recommendation_type VARCHAR(40) NOT NULL,
    reason TEXT NOT NULL,
    suggested_action VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_recommendations_user (user_id, status),
    FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS mentor_conversations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NULL,
    title VARCHAR(180) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_mentor_conv_user (user_id, updated_at)
);

CREATE TABLE IF NOT EXISTS mentor_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    message TEXT NOT NULL,
    provider_used VARCHAR(40),
    model_used VARCHAR(80),
    prompt_tokens INT DEFAULT 0,
    completion_tokens INT DEFAULT 0,
    total_tokens INT DEFAULT 0,
    estimated_cost_usd DOUBLE DEFAULT 0.0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mentor_msg_conv (conversation_id),
    FOREIGN KEY (conversation_id) REFERENCES mentor_conversations(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS mentor_feedback (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    helpful BOOLEAN NOT NULL,
    comment VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mentor_feedback_msg (message_id),
    FOREIGN KEY (message_id) REFERENCES mentor_messages(id) ON DELETE CASCADE
);

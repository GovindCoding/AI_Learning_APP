-- MySQL Database Schema for AI Learning Tracker Web Application
-- Username: root | Password: admin1234

-- ==========================================
-- 1. AUTHENTICATION & PROFILE DATABASE (ai_auth_db)
-- ==========================================
CREATE DATABASE IF NOT EXISTS ai_auth_db;
USE ai_auth_db;

CREATE TABLE IF NOT EXISTS roles (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(20) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    first_name VARCHAR(50),
    last_name VARCHAR(50),
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(120) NOT NULL,
    level INT DEFAULT 1,
    xp INT DEFAULT 0,
    streak INT DEFAULT 0,
    current_streak INT DEFAULT 0,
    max_streak INT DEFAULT 0,
    onboarding_done BOOLEAN DEFAULT FALSE,
    enabled BOOLEAN DEFAULT TRUE,
    email_verified BOOLEAN DEFAULT TRUE,
    skill_level VARCHAR(20),
    background VARCHAR(30),
    learning_goal VARCHAR(30),
    hours_per_day DOUBLE DEFAULT 1.0,
    learning_style VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_id INT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS badges (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    icon_name VARCHAR(50) NOT NULL,
    xp_requirement INT NOT NULL
);

CREATE TABLE IF NOT EXISTS user_badges (
    user_id BIGINT NOT NULL,
    badge_id INT NOT NULL,
    unlocked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, badge_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (badge_id) REFERENCES badges(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    email VARCHAR(100) NOT NULL,
    code_hash VARCHAR(128) NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_password_reset_email (email)
);

CREATE TABLE IF NOT EXISTS email_verification_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    email VARCHAR(100) NOT NULL,
    code_hash VARCHAR(128) NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_email_verify_email (email)
);

CREATE TABLE IF NOT EXISTS interest_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    description VARCHAR(500),
    category_type VARCHAR(60) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_interest_active_type (active, category_type)
);

CREATE TABLE IF NOT EXISTS user_interests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    interest_category_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_interest (user_id, interest_category_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (interest_category_id) REFERENCES interest_categories(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS learning_profiles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    current_level VARCHAR(40) NOT NULL,
    learning_objectives TEXT NOT NULL,
    programming_experience VARCHAR(40),
    programming_languages VARCHAR(255),
    development_experience VARCHAR(60),
    preferred_learning_style VARCHAR(40),
    daily_availability VARCHAR(40) NOT NULL,
    preferred_schedule VARCHAR(40) NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ==========================================
-- 2. LEARNING & ROADMAP DATABASE (ai_learning_db)
-- ==========================================
CREATE DATABASE IF NOT EXISTS ai_learning_db;
USE ai_learning_db;

CREATE TABLE IF NOT EXISTS roadmaps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    skill_level VARCHAR(20) NOT NULL,
    background VARCHAR(30) NOT NULL,
    goal VARCHAR(30) NOT NULL,
    target_hours_per_day DOUBLE DEFAULT 1.0,
    learning_style VARCHAR(20) NOT NULL,
    estimated_completion_weeks INT DEFAULT 12,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS learning_nodes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    roadmap_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    duration_hours DOUBLE NOT NULL,
    status VARCHAR(20) DEFAULT 'NOT_STARTED', -- NOT_STARTED, IN_PROGRESS, COMPLETED
    quiz_score INT DEFAULT NULL,
    completed_at TIMESTAMP NULL,
    sequence_order INT NOT NULL,
    parent_node_id BIGINT DEFAULT NULL,
    FOREIGN KEY (roadmap_id) REFERENCES roadmaps(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS daily_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    log_date DATE NOT NULL,
    hours_learned DOUBLE DEFAULT 0.0,
    nodes_completed INT DEFAULT 0,
    xp_gained INT DEFAULT 0,
    notes TEXT,
    UNIQUE KEY unique_user_date (user_id, log_date)
);

CREATE TABLE IF NOT EXISTS quizzes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    node_id BIGINT NOT NULL,
    question TEXT NOT NULL,
    option_a VARCHAR(255) NOT NULL,
    option_b VARCHAR(255) NOT NULL,
    option_c VARCHAR(255) NOT NULL,
    option_d VARCHAR(255) NOT NULL,
    correct_option CHAR(1) NOT NULL -- A, B, C, or D
);

CREATE TABLE IF NOT EXISTS learning_modules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    phase_number INT NOT NULL,
    phase_name VARCHAR(120) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(80) NOT NULL,
    subtopics TEXT,
    difficulty_level VARCHAR(30) NOT NULL,
    access_type VARCHAR(20) NOT NULL DEFAULT 'FREE',
    estimated_duration VARCHAR(50) NOT NULL,
    duration_hours DOUBLE NOT NULL,
    prerequisites TEXT,
    learning_objectives TEXT,
    reading_material TEXT,
    markdown_content TEXT,
    practical_exercises TEXT,
    hands_on_assignments TEXT,
    mini_project TEXT,
    assessment_summary TEXT,
    sequence_order INT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    INDEX idx_module_phase_seq (phase_number, sequence_order),
    INDEX idx_module_access_type (access_type)
);

CREATE TABLE IF NOT EXISTS learning_plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    current_level VARCHAR(40),
    daily_availability VARCHAR(40),
    preferred_schedule VARCHAR(40),
    selected_interests TEXT,
    start_date DATE NOT NULL,
    target_completion_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_learning_plan_user (user_id)
);

CREATE TABLE IF NOT EXISTS learning_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    progress_percentage INT NOT NULL DEFAULT 0,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    last_accessed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_module_progress (user_id, module_id),
    FOREIGN KEY (module_id) REFERENCES learning_modules(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS module_enrollments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NULL,
    access_tier VARCHAR(30) NOT NULL,
    payment_reference VARCHAR(120),
    granted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_enrollment_user (user_id)
);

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
    feedback_category VARCHAR(40) NOT NULL DEFAULT 'HELPFUL',
    reviewed_by_admin BOOLEAN NOT NULL DEFAULT FALSE,
    comment VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mentor_feedback_msg (message_id),
    FOREIGN KEY (message_id) REFERENCES mentor_messages(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS companion_preferences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    interaction_mode VARCHAR(30) NOT NULL DEFAULT 'DIRECT',
    teaching_mode VARCHAR(30) NOT NULL DEFAULT 'BEGINNER',
    preferred_language VARCHAR(10) NOT NULL DEFAULT 'EN',
    default_coding_language VARCHAR(20) NOT NULL DEFAULT 'Python',
    revision_reminders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    voice_auto_speak BOOLEAN NOT NULL DEFAULT FALSE,
    playback_speed DOUBLE NOT NULL DEFAULT 1.0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS learner_memories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    memory_type VARCHAR(40) NOT NULL,
    topic VARCHAR(120) NOT NULL,
    content TEXT NOT NULL,
    confidence_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    source VARCHAR(40) NOT NULL DEFAULT 'MENTOR',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_learner_memories_user (user_id, memory_type)
);

CREATE TABLE IF NOT EXISTS rag_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    collection_name VARCHAR(80) NOT NULL DEFAULT 'CORE_CURRICULUM',
    module_id BIGINT NULL,
    metadata_tags VARCHAR(255),
    content_hash VARCHAR(64),
    approved BOOLEAN NOT NULL DEFAULT TRUE,
    uploaded_by BIGINT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_rag_docs_collection (collection_name, approved)
);

CREATE TABLE IF NOT EXISTS rag_chunks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    section_title VARCHAR(180),
    content TEXT NOT NULL,
    embedding_json TEXT,
    keywords VARCHAR(255),
    INDEX idx_rag_chunks_doc (document_id),
    FOREIGN KEY (document_id) REFERENCES rag_documents(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS misconception_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    topic VARCHAR(120) NOT NULL,
    misconception_pattern VARCHAR(180) NOT NULL,
    clarification TEXT NOT NULL,
    contrasting_example TEXT,
    recommended_module_id BIGINT NULL,
    occurrence_count INT NOT NULL DEFAULT 1,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_misconceptions_user (user_id, resolved)
);

CREATE TABLE IF NOT EXISTS revision_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    module_id BIGINT NULL,
    topic VARCHAR(120) NOT NULL,
    question_front TEXT NOT NULL,
    answer_back TEXT NOT NULL,
    ease_factor DOUBLE NOT NULL DEFAULT 2.5,
    interval_days INT NOT NULL DEFAULT 1,
    repetitions INT NOT NULL DEFAULT 0,
    next_review_date DATE NOT NULL,
    last_quality_score INT DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    INDEX idx_revision_user_date (user_id, next_review_date, active)
);

CREATE TABLE IF NOT EXISTS guided_projects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    slug VARCHAR(80) NOT NULL UNIQUE,
    title VARCHAR(180) NOT NULL,
    difficulty VARCHAR(30) NOT NULL,
    tech_stack VARCHAR(255) NOT NULL,
    objectives TEXT NOT NULL,
    prerequisites TEXT,
    architecture_summary TEXT NOT NULL,
    milestones_json TEXT NOT NULL,
    testing_instructions TEXT,
    evaluation_criteria TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS project_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    project_id BIGINT NOT NULL,
    current_milestone_index INT NOT NULL DEFAULT 0,
    completed_milestones_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    notes TEXT,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_project (user_id, project_id),
    FOREIGN KEY (project_id) REFERENCES guided_projects(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS interview_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    track VARCHAR(60) NOT NULL,
    difficulty VARCHAR(30) NOT NULL DEFAULT 'BEGINNER',
    current_question_index INT NOT NULL DEFAULT 0,
    questions_json TEXT NOT NULL,
    answers_json TEXT,
    readiness_score DOUBLE DEFAULT 0.0,
    status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_interview_user (user_id)
);

CREATE TABLE IF NOT EXISTS prompt_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    template_key VARCHAR(80) NOT NULL UNIQUE,
    title VARCHAR(150) NOT NULL,
    system_prompt TEXT NOT NULL,
    description VARCHAR(255),
    approved BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by BIGINT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS companion_feature_toggles (
    feature_key VARCHAR(80) PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(255),
    updated_by BIGINT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS companion_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    action VARCHAR(80) NOT NULL,
    resource_type VARCHAR(60) NOT NULL,
    resource_id VARCHAR(80),
    details TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_companion_audit_user (user_id, created_at)
);

CREATE TABLE IF NOT EXISTS learner_topic_knowledge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    domain_name VARCHAR(80) NOT NULL,
    topic_key VARCHAR(80) NOT NULL,
    topic_title VARCHAR(150) NOT NULL,
    knowledge_state VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    confidence_score DOUBLE NOT NULL DEFAULT 0.0,
    previous_confidence_score DOUBLE NOT NULL DEFAULT 0.0,
    prerequisites_json TEXT,
    evidence_summary_json TEXT,
    assessment_history_json TEXT,
    last_evaluated_at TIMESTAMP NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_topic_knowledge (user_id, topic_key),
    INDEX idx_learner_knowledge_state (user_id, knowledge_state)
);

-- ==========================================
-- 3. TOOLS & NEWS DATABASE (ai_tools_news_db)
-- ==========================================
CREATE DATABASE IF NOT EXISTS ai_tools_news_db;
USE ai_tools_news_db;

CREATE TABLE IF NOT EXISTS ai_tools (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL,
    description TEXT NOT NULL,
    website_link VARCHAR(255) NOT NULL,
    chatbot_link VARCHAR(255),
    playground_link VARCHAR(255),
    api_docs_link VARCHAR(255),
    pricing VARCHAR(20) DEFAULT 'FREE', -- FREE, PAID, FREEMIUM, OPEN_SOURCE
    features TEXT, -- JSON-formatted or comma-separated lists
    tags VARCHAR(255),
    popularity_score DOUBLE DEFAULT 0.0,
    community_rating DOUBLE DEFAULT 0.0,
    github_link VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS news_articles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    summary TEXT NOT NULL,
    ai_summary TEXT,
    source VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    published_date TIMESTAMP NOT NULL,
    article_link VARCHAR(255) NOT NULL,
    tags VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bookmarks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_type VARCHAR(10) NOT NULL, -- TOOL or NEWS
    item_id BIGINT NOT NULL,
    saved_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY unique_user_bookmark (user_id, item_type, item_id)
);

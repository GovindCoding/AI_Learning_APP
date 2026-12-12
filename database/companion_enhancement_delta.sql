-- Incremental migration for Intelligent AI Learning Companion Enhancements (Phases A-D)
USE ai_learning_db;

ALTER TABLE mentor_feedback
    ADD COLUMN feedback_category VARCHAR(40) NOT NULL DEFAULT 'HELPFUL',
    ADD COLUMN reviewed_by_admin BOOLEAN NOT NULL DEFAULT FALSE;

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

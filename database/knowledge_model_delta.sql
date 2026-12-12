-- Additive migration for Learner Knowledge Model
USE ai_learning_db;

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

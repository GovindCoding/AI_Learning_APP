-- Incremental Migration: User Enrollment, Interests, Learning Profiles, Modules & Progress

USE ai_auth_db;

ALTER TABLE users ADD COLUMN IF NOT EXISTS first_name VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS last_name VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS enabled BOOLEAN DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified BOOLEAN DEFAULT TRUE;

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

USE ai_learning_db;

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

-- Cyber Attack Intelligence Delta Migration for ai_tools_news_db
USE ai_tools_news_db;

CREATE TABLE IF NOT EXISTS cyber_incidents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    headline TEXT NOT NULL,
    summary TEXT NOT NULL,
    published_at TIMESTAMP NOT NULL,
    source VARCHAR(100) NOT NULL,
    source_url TEXT NOT NULL,
    threat_category VARCHAR(100) NOT NULL,
    affected_organization VARCHAR(255),
    affected_industry VARCHAR(255),
    affected_technology VARCHAR(255),
    severity VARCHAR(30) NOT NULL,
    ai_related BOOLEAN NOT NULL DEFAULT FALSE,
    ai_attack_type VARCHAR(255),
    threat_status VARCHAR(40) NOT NULL DEFAULT 'CONFIRMED_INCIDENT',
    cve_ids VARCHAR(255),
    cvss_score DOUBLE,
    attack_type VARCHAR(255),
    attack_vector VARCHAR(255),
    affected_systems TEXT,
    iocs TEXT,
    mitre_techniques TEXT,
    defensive_actions TEXT,
    attribution_status VARCHAR(255),
    tags TEXT,
    duplicate_hash VARCHAR(255) UNIQUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

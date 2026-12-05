-- MeetingAction Alpha schema. Contract: api/openapi.yaml v0.1.0.
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(40) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(60) NOT NULL,
    role VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS meeting (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(120) NOT NULL,
    meeting_time DATE NOT NULL,
    duration_min INT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    raw_text MEDIUMTEXT NOT NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_meeting_owner_date (created_by, status, meeting_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS meeting_member (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    name VARCHAR(40) NOT NULL,
    alias VARCHAR(40) NULL,
    user_id BIGINT NULL,
    PRIMARY KEY (id),
    KEY idx_member_meeting (meeting_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS transcript_segment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    ref_code VARCHAR(16) NOT NULL,
    speaker VARCHAR(40) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    start_ms BIGINT NOT NULL DEFAULT 0,
    seq INT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_transcript_ref (meeting_id, ref_code),
    KEY idx_transcript_meeting (meeting_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS minutes_section (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    type VARCHAR(16) NOT NULL,
    title VARCHAR(40) NOT NULL,
    seq INT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_minutes_type (meeting_id, type),
    KEY idx_minutes_meeting (meeting_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS minutes_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    section_id BIGINT NOT NULL,
    seq INT NOT NULL,
    content VARCHAR(500) NOT NULL,
    refs_json JSON NOT NULL,
    confidence DOUBLE NOT NULL DEFAULT 0.8,
    PRIMARY KEY (id),
    KEY idx_minutes_item_section (section_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS action_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    task VARCHAR(500) NOT NULL,
    owner_member_id BIGINT NULL,
    owner_name VARCHAR(40) NULL,
    owner_user_id BIGINT NULL,
    deadline DATE NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    source_ref VARCHAR(16) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    confirmed_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    KEY idx_action_meeting_status (meeting_id, status, deadline)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS clarify_question (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    action_item_id BIGINT NOT NULL,
    field VARCHAR(32) NOT NULL,
    prompt VARCHAR(500) NOT NULL,
    options_json JSON NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    answer VARCHAR(500) NULL,
    applied_to TEXT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    answered_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    KEY idx_question_meeting_status (meeting_id, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    read_flag TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_notification_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS agent_run (
    id BIGINT NOT NULL AUTO_INCREMENT,
    meeting_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    stage VARCHAR(16) NOT NULL,
    model VARCHAR(40) NOT NULL,
    input_tokens INT NOT NULL DEFAULT 0,
    output_tokens INT NOT NULL DEFAULT 0,
    error_code VARCHAR(40) NULL,
    started_at DATETIME(3) NOT NULL,
    finished_at DATETIME(3) NULL,
    latency_ms BIGINT NULL,
    PRIMARY KEY (id),
    KEY idx_agent_run_meeting (meeting_id, started_at),
    KEY idx_agent_run_status (status, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE prompts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    description TEXT NULL,
    category VARCHAR(50) NOT NULL,
    tags VARCHAR(255) NULL,
    active_version_id BIGINT NULL,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_prompts_category ON prompts (category);
CREATE INDEX idx_prompts_archived ON prompts (is_archived);

CREATE TABLE prompt_versions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    prompt_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    system_prompt TEXT NULL,
    user_template TEXT NOT NULL,
    model_name VARCHAR(80) NOT NULL,
    temperature DECIMAL(3,2) NOT NULL DEFAULT 0.30,
    max_tokens INT NOT NULL DEFAULT 1500,
    change_note VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prompt_versions_prompt
        FOREIGN KEY (prompt_id) REFERENCES prompts (id) ON DELETE CASCADE,
    CONSTRAINT uk_prompt_versions_num
        UNIQUE (prompt_id, version_number)
);

CREATE INDEX idx_prompt_versions_prompt_id ON prompt_versions (prompt_id);

CREATE TABLE llm_executions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    prompt_version_id BIGINT NULL,
    purpose VARCHAR(40) NOT NULL,
    provider VARCHAR(40) NOT NULL,
    model_name VARCHAR(80) NOT NULL,
    rendered_system_prompt TEXT NULL,
    rendered_user_prompt MEDIUMTEXT NOT NULL,
    response_text MEDIUMTEXT NULL,
    estimated_input_tokens INT NOT NULL DEFAULT 0,
    estimated_output_tokens INT NOT NULL DEFAULT 0,
    actual_input_tokens INT NULL,
    actual_output_tokens INT NULL,
    token_source VARCHAR(20) NOT NULL,
    effective_input_tokens INT NOT NULL DEFAULT 0,
    effective_output_tokens INT NOT NULL DEFAULT 0,
    estimated_cost_usd DECIMAL(12,6) NOT NULL DEFAULT 0.000000,
    latency_ms INT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_executions_prompt_version
        FOREIGN KEY (prompt_version_id) REFERENCES prompt_versions (id) ON DELETE SET NULL
);

CREATE INDEX idx_executions_prompt_version ON llm_executions (prompt_version_id);
CREATE INDEX idx_executions_created_at ON llm_executions (created_at);
CREATE INDEX idx_executions_model ON llm_executions (model_name);
CREATE INDEX idx_executions_purpose ON llm_executions (purpose);

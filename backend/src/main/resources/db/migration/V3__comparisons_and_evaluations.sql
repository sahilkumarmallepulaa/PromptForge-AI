CREATE TABLE prompt_comparisons (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    task_input MEDIUMTEXT NULL,
    variables_json TEXT NULL,
    version_a_id BIGINT NULL,
    version_b_id BIGINT NULL,
    prompt_a_title VARCHAR(150) NOT NULL,
    version_a_number INT NOT NULL,
    prompt_b_title VARCHAR(150) NOT NULL,
    version_b_number INT NOT NULL,
    execution_a_id BIGINT NOT NULL,
    execution_b_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    winner_side VARCHAR(10) NULL,
    winner_reason VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_comp_version_a
        FOREIGN KEY (version_a_id) REFERENCES prompt_versions (id) ON DELETE SET NULL,
    CONSTRAINT fk_comp_version_b
        FOREIGN KEY (version_b_id) REFERENCES prompt_versions (id) ON DELETE SET NULL,
    CONSTRAINT fk_comp_exec_a
        FOREIGN KEY (execution_a_id) REFERENCES llm_executions (id) ON DELETE CASCADE,
    CONSTRAINT fk_comp_exec_b
        FOREIGN KEY (execution_b_id) REFERENCES llm_executions (id) ON DELETE CASCADE
);

CREATE INDEX idx_comp_created_at ON prompt_comparisons (created_at);
CREATE INDEX idx_comp_version_a ON prompt_comparisons (version_a_id);
CREATE INDEX idx_comp_version_b ON prompt_comparisons (version_b_id);

CREATE TABLE prompt_evaluations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    comparison_id BIGINT NULL,
    target_execution_id BIGINT NOT NULL,
    judge_execution_id BIGINT NULL,
    evaluation_mode VARCHAR(40) NOT NULL,
    rubric_name VARCHAR(60) NOT NULL DEFAULT 'SOFTWARE_DEV_STANDARD',
    correctness_score INT NOT NULL,
    completeness_score INT NOT NULL,
    adherence_score INT NOT NULL,
    clarity_score INT NOT NULL,
    overall_score DECIMAL(5,2) NOT NULL,
    strengths TEXT NULL,
    weaknesses TEXT NULL,
    improvement_suggestions TEXT NULL,
    evaluator_model VARCHAR(80) NOT NULL,
    raw_judge_payload MEDIUMTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_eval_comparison
        FOREIGN KEY (comparison_id) REFERENCES prompt_comparisons (id) ON DELETE CASCADE,
    CONSTRAINT fk_eval_target_exec
        FOREIGN KEY (target_execution_id) REFERENCES llm_executions (id) ON DELETE CASCADE,
    CONSTRAINT fk_eval_judge_exec
        FOREIGN KEY (judge_execution_id) REFERENCES llm_executions (id) ON DELETE SET NULL
);

CREATE INDEX idx_eval_comparison ON prompt_evaluations (comparison_id);
CREATE INDEX idx_eval_target_exec ON prompt_evaluations (target_execution_id);
CREATE INDEX idx_eval_mode ON prompt_evaluations (evaluation_mode);

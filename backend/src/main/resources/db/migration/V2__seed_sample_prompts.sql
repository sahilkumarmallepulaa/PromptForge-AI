INSERT INTO prompts (title, description, category, tags, is_archived)
VALUES
    ('Spring Boot Code Reviewer', 'Reviews Java/Spring services for correctness, null-safety, transaction boundaries, and maintainability.', 'CODE_REVIEW', 'java,spring-boot,clean-code', FALSE),
    ('JUnit 5 + Mockito Test Author', 'Generates focused unit tests covering happy paths, boundary conditions, and exception handling.', 'TESTING', 'java,junit5,mockito', FALSE),
    ('MySQL Query & Index Optimizer', 'Analyzes SQL queries and proposes composite indexes and query rewrites for MySQL 8.', 'REFACTORING', 'mysql,sql,performance', FALSE);

INSERT INTO prompt_versions (prompt_id, version_number, system_prompt, user_template, model_name, temperature, max_tokens, change_note)
VALUES
    ((SELECT id FROM prompts WHERE title = 'Spring Boot Code Reviewer'), 1,
     'You are a staff Java and Spring Boot reviewer. Be concise, concrete, and cite exact lines or methods.',
     'Review the following {{language}} code for bugs, security issues, and maintainability improvements:\n\n{{code}}',
     'gpt-4o-mini', 0.20, 1500, 'Initial baseline review prompt'),
    ((SELECT id FROM prompts WHERE title = 'JUnit 5 + Mockito Test Author'), 1,
     'You are a senior Java test engineer using JUnit 5, AssertJ, and Mockito. Write deterministic tests with clear Arrange-Act-Assert structure.',
     'Write comprehensive JUnit 5 unit tests for the following class or method. Include edge cases and failure paths:\n\n{{code}}',
     'gpt-4o-mini', 0.25, 1800, 'Initial test generation template'),
    ((SELECT id FROM prompts WHERE title = 'MySQL Query & Index Optimizer'), 1,
     'You are a MySQL 8 database performance engineer. Explain execution bottlenecks and recommend minimal, high-impact indexes.',
     'Optimize this MySQL query and suggest appropriate indexes given the context:\n\n{{task}}',
     'gpt-4o-mini', 0.20, 1400, 'Initial SQL optimization prompt');

UPDATE prompts p
SET active_version_id = (
    SELECT v.id FROM prompt_versions v WHERE v.prompt_id = p.id AND v.version_number = 1
);

CREATE TABLE IF NOT EXISTS workspace_attempts (
    attempt_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id),
    scenario TEXT NOT NULL,
    archived_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);
CREATE INDEX IF NOT EXISTS workspace_attempts_project ON workspace_attempts(project_id,attempt_id);
CREATE TABLE IF NOT EXISTS workspace_attempt_responses (
    attempt_id INTEGER NOT NULL REFERENCES workspace_attempts(attempt_id),
    stage INTEGER NOT NULL,
    record_id INTEGER NOT NULL,
    response TEXT NOT NULL,
    feedback TEXT NOT NULL,
    submitted_at TEXT NOT NULL,
    record_snapshot TEXT NOT NULL,
    PRIMARY KEY(attempt_id,stage)
);

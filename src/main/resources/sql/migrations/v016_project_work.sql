CREATE TABLE IF NOT EXISTS project_work (
    project_id INTEGER PRIMARY KEY REFERENCES grc_projects(project_id) ON DELETE CASCADE,
    objectives TEXT NOT NULL DEFAULT '',
    notes TEXT NOT NULL DEFAULT '',
    findings TEXT NOT NULL DEFAULT '',
    evidence TEXT NOT NULL DEFAULT '',
    recommendations TEXT NOT NULL DEFAULT '',
    outcome TEXT NOT NULL DEFAULT '',
    skills TEXT NOT NULL DEFAULT '',
    completed_at TEXT,
    updated_at TEXT NOT NULL,
    in_portfolio INTEGER NOT NULL DEFAULT 0 CHECK (in_portfolio IN (0, 1)),
    assignment_key TEXT NOT NULL DEFAULT '',
    assignment_answers TEXT NOT NULL DEFAULT '',
    submitted_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_projects_owner ON grc_projects(owner_account_id, project_id);

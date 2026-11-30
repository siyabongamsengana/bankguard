CREATE TABLE IF NOT EXISTS workspace_records (
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id) ON DELETE CASCADE,
    record_id INTEGER NOT NULL CHECK(record_id > 0),
    kind TEXT NOT NULL CHECK(kind IN ('scope','risk','control','assessment','evidence','finding','remediation','decision')),
    reference TEXT NOT NULL COLLATE NOCASE,
    title TEXT NOT NULL,
    narrative TEXT NOT NULL,
    owner TEXT NOT NULL DEFAULT '',
    requirement TEXT NOT NULL DEFAULT '',
    due_on TEXT,
    status TEXT NOT NULL,
    severity TEXT CHECK(severity IN ('Low','Medium','High','Critical')),
    likelihood INTEGER CHECK(likelihood BETWEEN 1 AND 5),
    impact INTEGER CHECK(impact BETWEEN 1 AND 5),
    residual_likelihood INTEGER CHECK(residual_likelihood BETWEEN 1 AND 5),
    residual_impact INTEGER CHECK(residual_impact BETWEEN 1 AND 5),
    revision INTEGER NOT NULL DEFAULT 1,
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    CHECK((likelihood IS NULL) = (impact IS NULL)),
    CHECK((residual_likelihood IS NULL) = (residual_impact IS NULL)),
    PRIMARY KEY(project_id, record_id),
    UNIQUE(project_id, reference)
);
CREATE INDEX IF NOT EXISTS workspace_register ON workspace_records(project_id, kind, record_id);
CREATE TABLE IF NOT EXISTS workspace_links (
    project_id INTEGER NOT NULL,
    record_id INTEGER NOT NULL,
    related_id INTEGER NOT NULL,
    PRIMARY KEY(project_id, record_id, related_id),
    CHECK(record_id <> related_id),
    FOREIGN KEY(project_id, record_id) REFERENCES workspace_records(project_id, record_id),
    FOREIGN KEY(project_id, related_id) REFERENCES workspace_records(project_id, record_id)
);
CREATE INDEX IF NOT EXISTS workspace_links_reverse ON workspace_links(project_id, related_id, record_id);
CREATE TABLE IF NOT EXISTS workspace_history (
    event_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL,
    record_id INTEGER NOT NULL,
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    revision INTEGER NOT NULL,
    snapshot TEXT NOT NULL,
    recorded_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    FOREIGN KEY(project_id, record_id) REFERENCES workspace_records(project_id, record_id)
);
CREATE INDEX IF NOT EXISTS workspace_history_project ON workspace_history(project_id, event_id);
CREATE TABLE IF NOT EXISTS workspace_responses (
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id),
    scenario TEXT NOT NULL,
    stage INTEGER NOT NULL CHECK(stage >= 0),
    record_id INTEGER NOT NULL,
    response TEXT NOT NULL,
    feedback TEXT NOT NULL,
    submitted_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    PRIMARY KEY(project_id, scenario, stage),
    FOREIGN KEY(project_id, record_id) REFERENCES workspace_records(project_id, record_id)
);
CREATE TABLE IF NOT EXISTS workspace_record_details (
    project_id INTEGER NOT NULL,
    record_id INTEGER NOT NULL,
    field TEXT NOT NULL,
    value TEXT NOT NULL,
    PRIMARY KEY(project_id, record_id, field),
    FOREIGN KEY(project_id, record_id) REFERENCES workspace_records(project_id, record_id)
);

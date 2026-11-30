CREATE TABLE IF NOT EXISTS workspace_lifecycle (
    event_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id),
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    archived INTEGER NOT NULL CHECK(archived IN (0,1)),
    reason TEXT NOT NULL,
    changed_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);
CREATE INDEX IF NOT EXISTS workspace_lifecycle_project ON workspace_lifecycle(project_id,event_id);
CREATE VIEW IF NOT EXISTS workspace_archived_projects AS
    SELECT lifecycle.project_id FROM workspace_lifecycle lifecycle
    WHERE lifecycle.archived=1 AND lifecycle.event_id=(
        SELECT max(previous.event_id) FROM workspace_lifecycle previous
        WHERE previous.project_id=lifecycle.project_id
    );

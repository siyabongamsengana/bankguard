CREATE TABLE IF NOT EXISTS workspace_action_events (
    event_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL,
    action_id INTEGER NOT NULL,
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    assignee_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    event_type TEXT NOT NULL CHECK(event_type IN ('Assigned','Progress','Escalated')),
    note TEXT NOT NULL,
    recorded_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    FOREIGN KEY(project_id,action_id) REFERENCES workspace_records(project_id,record_id)
);
CREATE INDEX IF NOT EXISTS workspace_action_history ON workspace_action_events(project_id,action_id,event_id);
CREATE INDEX IF NOT EXISTS workspace_action_inbox ON workspace_action_events(assignee_id,event_id);
CREATE VIEW IF NOT EXISTS workspace_current_assignments AS
    SELECT a.* FROM workspace_action_events a WHERE a.event_type='Assigned' AND a.event_id=(
        SELECT max(previous.event_id) FROM workspace_action_events previous
        WHERE previous.project_id=a.project_id AND previous.action_id=a.action_id AND previous.event_type='Assigned'
    );

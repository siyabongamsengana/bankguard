CREATE TABLE IF NOT EXISTS workspace_risk_requests (
    request_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL,
    risk_id INTEGER NOT NULL,
    revision INTEGER NOT NULL,
    requester_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    approver_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    package TEXT NOT NULL,
    justification TEXT NOT NULL,
    requested_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    FOREIGN KEY(project_id,risk_id) REFERENCES workspace_records(project_id,record_id),
    CHECK(requester_id<>approver_id)
);
CREATE INDEX IF NOT EXISTS workspace_risk_request_project ON workspace_risk_requests(project_id,request_id);
CREATE INDEX IF NOT EXISTS workspace_risk_request_approver ON workspace_risk_requests(approver_id,request_id);
CREATE TABLE IF NOT EXISTS workspace_risk_decisions (
    request_id INTEGER PRIMARY KEY REFERENCES workspace_risk_requests(request_id),
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    outcome TEXT NOT NULL CHECK(outcome IN ('Accepted','Declined','Withdrawn')),
    rationale TEXT NOT NULL,
    conditions TEXT NOT NULL DEFAULT '',
    review_on TEXT,
    decided_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE TABLE IF NOT EXISTS workspace_reviews (
    review_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL,
    finding_id INTEGER NOT NULL,
    requester_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    reviewer_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    package TEXT NOT NULL,
    snapshot TEXT NOT NULL,
    requested_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    FOREIGN KEY (project_id, finding_id) REFERENCES workspace_records(project_id, record_id),
    CHECK (requester_id <> reviewer_id)
);
CREATE INDEX IF NOT EXISTS workspace_reviews_owner ON workspace_reviews(project_id,review_id);
CREATE INDEX IF NOT EXISTS workspace_reviews_reviewer ON workspace_reviews(reviewer_id,review_id);
CREATE TABLE IF NOT EXISTS workspace_review_decisions (
    review_id INTEGER PRIMARY KEY REFERENCES workspace_reviews(review_id),
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    outcome TEXT NOT NULL CHECK(outcome IN ('Verified','Rejected','Withdrawn')),
    reasoning TEXT NOT NULL,
    decided_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

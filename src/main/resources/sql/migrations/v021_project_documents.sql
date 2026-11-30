CREATE TABLE IF NOT EXISTS workspace_files (
    file_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL,
    evidence_id INTEGER NOT NULL,
    author_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    original_name TEXT NOT NULL,
    media_type TEXT NOT NULL CHECK(media_type IN ('application/pdf','image/png','image/jpeg','text/plain')),
    sha256 TEXT NOT NULL CHECK(length(sha256)=64),
    content BLOB NOT NULL CHECK(length(content) BETWEEN 1 AND 4194304),
    expires_on TEXT,
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
    FOREIGN KEY(project_id,evidence_id) REFERENCES workspace_records(project_id,record_id)
);
CREATE INDEX IF NOT EXISTS workspace_files_evidence ON workspace_files(project_id,evidence_id,file_id);
CREATE TABLE IF NOT EXISTS workspace_file_reviews (
    review_id INTEGER PRIMARY KEY,
    file_id INTEGER NOT NULL REFERENCES workspace_files(file_id),
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    verdict TEXT NOT NULL CHECK(verdict IN ('Accepted','Rejected')),
    reason TEXT NOT NULL,
    reviewed_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);
CREATE INDEX IF NOT EXISTS workspace_file_reviews_file ON workspace_file_reviews(file_id,review_id);
CREATE TABLE IF NOT EXISTS workspace_report_snapshots (
    snapshot_id INTEGER PRIMARY KEY,
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id),
    actor_id INTEGER NOT NULL REFERENCES auth_accounts(account_id),
    sha256 TEXT NOT NULL CHECK(length(sha256)=64),
    content BLOB NOT NULL CHECK(length(content) BETWEEN 1 AND 16777216),
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);
CREATE INDEX IF NOT EXISTS workspace_snapshots_project ON workspace_report_snapshots(project_id,snapshot_id);

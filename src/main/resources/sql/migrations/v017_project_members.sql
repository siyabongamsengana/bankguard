CREATE TABLE IF NOT EXISTS project_members (
    project_id INTEGER NOT NULL REFERENCES grc_projects(project_id) ON DELETE CASCADE,
    account_id INTEGER NOT NULL REFERENCES auth_accounts(account_id) ON DELETE CASCADE,
    PRIMARY KEY (project_id, account_id)
);
CREATE INDEX IF NOT EXISTS idx_project_members_account ON project_members(account_id);

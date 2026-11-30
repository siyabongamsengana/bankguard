CREATE TABLE IF NOT EXISTS workspace_domains (
    project_id INTEGER NOT NULL,
    record_id INTEGER NOT NULL,
    domain TEXT NOT NULL CHECK(domain IN ('vendor','ai','objective','stakeholder','requirement','change','uat')),
    PRIMARY KEY(project_id,record_id),
    FOREIGN KEY(project_id,record_id) REFERENCES workspace_records(project_id,record_id)
);
CREATE INDEX IF NOT EXISTS workspace_domain_register ON workspace_domains(project_id,domain,record_id);

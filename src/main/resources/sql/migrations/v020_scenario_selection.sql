CREATE TABLE IF NOT EXISTS workspace_scenario_selection (
    project_id INTEGER PRIMARY KEY REFERENCES grc_projects(project_id),
    scenario TEXT NOT NULL
);

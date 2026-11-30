ALTER TABLE grc_projects ADD COLUMN owner_account_id INTEGER REFERENCES auth_accounts(account_id) ON DELETE RESTRICT;

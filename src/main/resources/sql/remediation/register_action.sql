
-- ============================================================
-- BANKGUARD v1.2 - SAFE REMEDIATION REGISTRATION
-- ============================================================

-- I only register remediation actions when the finding
-- has not been closed or successfully verified.

INSERT INTO grc_remediation_actions (
    finding_id,
    action_description,
    assigned_to,
    due_date
)
SELECT ?, ?, ?, ?
WHERE EXISTS (
    SELECT 1
    FROM grc_findings
    WHERE finding_id = ?
    AND status <> 'Closed'
)
AND NOT EXISTS (
    SELECT 1
    FROM grc_remediation_verifications
    WHERE finding_id = ?
    AND decision = 'Verified'
);


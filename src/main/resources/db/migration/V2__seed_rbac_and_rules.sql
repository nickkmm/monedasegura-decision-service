-- Seed: RBAC catalog (model.md §4), system users and the initial rules (model.md §5).
-- Never edit this file once merged: later changes go in the next V<n>.

INSERT INTO permission (code, description) VALUES
    ('CASE_READ', 'View the case queue and case detail'),
    ('CASE_RESOLVE', 'Take a case and label it'),
    ('RULE_READ', 'View rules and their versions'),
    ('RULE_WRITE', 'Create and edit DRAFT versions, move them to SHADOW, run backtests'),
    ('RULE_APPROVE', 'Promote a version to ACTIVE (never one''s own) or reject it back to DRAFT'),
    ('MODEL_READ', 'View model versions and metrics'),
    ('MODEL_TRAIN', 'Launch retraining and activate a version'),
    ('SIMULATOR_RUN', 'Fire synthetic transactions'),
    ('DASHBOARD_READ', 'View metrics and latency'),
    ('USER_ADMIN', 'Manage users and roles');

INSERT INTO role (code, name) VALUES
    ('ANALYST', 'Analyst'),
    ('RISK_LEAD', 'Risk lead'),
    ('DATA_SCIENTIST', 'Data scientist'),
    ('AUDITOR', 'Auditor'),
    ('ADMIN', 'Administrator');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM (VALUES
    ('ANALYST', 'CASE_READ'),
    ('ANALYST', 'CASE_RESOLVE'),
    ('ANALYST', 'RULE_READ'),
    ('ANALYST', 'MODEL_READ'),
    ('ANALYST', 'DASHBOARD_READ'),
    ('RISK_LEAD', 'CASE_READ'),
    ('RISK_LEAD', 'CASE_RESOLVE'),
    ('RISK_LEAD', 'RULE_READ'),
    ('RISK_LEAD', 'MODEL_READ'),
    ('RISK_LEAD', 'DASHBOARD_READ'),
    ('RISK_LEAD', 'RULE_WRITE'),
    ('RISK_LEAD', 'RULE_APPROVE'),
    ('DATA_SCIENTIST', 'MODEL_READ'),
    ('DATA_SCIENTIST', 'MODEL_TRAIN'),
    ('DATA_SCIENTIST', 'RULE_READ'),
    ('DATA_SCIENTIST', 'CASE_READ'),
    ('DATA_SCIENTIST', 'DASHBOARD_READ'),
    ('AUDITOR', 'CASE_READ'),
    ('AUDITOR', 'RULE_READ'),
    ('AUDITOR', 'MODEL_READ'),
    ('AUDITOR', 'DASHBOARD_READ')
) AS grant_row (role_code, permission_code)
JOIN role r ON r.code = grant_row.role_code
JOIN permission p ON p.code = grant_row.permission_code;

-- ADMIN holds every permission.
INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM role r
CROSS JOIN permission p
WHERE r.code = 'ADMIN';

-- Inactive system users that can never log in ('!' is not a BCrypt hash).
-- They only own the seed rule versions as author and approver.
INSERT INTO app_user (full_name, email, password_hash, active) VALUES
    ('Seed author', 'seed.author@monedasegura.local', '!', false),
    ('Seed approver', 'seed.approver@monedasegura.local', '!', false);

INSERT INTO rule (code, name) VALUES
    ('SCORE_BLOCK', 'Block on high score'),
    ('SCORE_REVIEW', 'Review on medium score'),
    ('VELOCITY_1H', 'Velocity in one hour'),
    ('HIGH_AMOUNT_NEW_DEVICE', 'High amount on a new device'),
    ('ATO_FAILED_LOGINS', 'Failed logins on a new device');

INSERT INTO rule_version (rule_id, created_by_id, approved_by_id, version, condition_json, action, status, approved_at)
SELECT rl.id,
       (SELECT id FROM app_user WHERE email = 'seed.author@monedasegura.local'),
       (SELECT id FROM app_user WHERE email = 'seed.approver@monedasegura.local'),
       1,
       seed.condition_json::jsonb,
       seed.action,
       'ACTIVE',
       now()
FROM (VALUES
    ('SCORE_BLOCK', '{"all":[{"feature":"score","op":">=","value":0.9}]}', 'BLOCK'),
    ('SCORE_REVIEW', '{"all":[{"feature":"score","op":">=","value":0.6}]}', 'REVIEW'),
    ('VELOCITY_1H', '{"all":[{"feature":"tx_count_1h","op":">","value":5}]}', 'BLOCK'),
    ('HIGH_AMOUNT_NEW_DEVICE', '{"all":[{"feature":"amount","op":">=","value":3000000},{"feature":"is_new_device","op":"=","value":true}]}', 'REVIEW'),
    ('ATO_FAILED_LOGINS', '{"all":[{"feature":"failed_logins_1h","op":">=","value":3},{"feature":"is_new_device","op":"=","value":true}]}', 'BLOCK')
) AS seed (rule_code, condition_json, action)
JOIN rule rl ON rl.code = seed.rule_code;

CREATE INDEX idx_expenses_user_id_date
    ON expenses (user_id, date);

CREATE INDEX idx_shared_expenses_group_id
    ON shared_expenses (group_id);

CREATE INDEX idx_settlements_group_id
    ON settlements (group_id);

ALTER TABLE shared_expenses
    ADD COLUMN category VARCHAR(255) NOT NULL DEFAULT 'Other';

CREATE TABLE monthly_budgets (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category VARCHAR(255) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    user_id BIGINT,
    group_id BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_monthly_budgets_user_category
        UNIQUE (user_id, category),
    CONSTRAINT uk_monthly_budgets_group_category
        UNIQUE (group_id, category),
    CONSTRAINT ck_monthly_budgets_one_owner
        CHECK (
            (user_id IS NOT NULL AND group_id IS NULL)
            OR (user_id IS NULL AND group_id IS NOT NULL)
        ),
    CONSTRAINT fk_monthly_budgets_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_monthly_budgets_group
        FOREIGN KEY (group_id) REFERENCES expense_groups (id)
) ENGINE=InnoDB;

CREATE TABLE recurring_expenses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(255) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    category VARCHAR(255) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    frequency VARCHAR(16) NOT NULL,
    next_run_date DATE NOT NULL,
    day_of_month INT NOT NULL,
    end_date DATE,
    active BOOLEAN NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_recurring_expenses_due (active, next_run_date),
    CONSTRAINT fk_recurring_expenses_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

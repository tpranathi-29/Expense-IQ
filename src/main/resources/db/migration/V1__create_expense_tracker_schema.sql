CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS expenses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(255) NOT NULL,
    amount DECIMAL(19, 2) NOT NULL,
    category VARCHAR(255) NOT NULL,
    type VARCHAR(255) NOT NULL,
    date DATE NOT NULL,
    description VARCHAR(1000) NOT NULL,
    receipt VARCHAR(255),
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_expenses_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS expense_groups (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    owner_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_expense_groups_owner
        FOREIGN KEY (owner_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS expense_group_members (
    group_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (group_id, user_id),
    CONSTRAINT fk_expense_group_members_group
        FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_expense_group_members_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS shared_expenses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    description VARCHAR(160) NOT NULL,
    total_amount DECIMAL(12, 2) NOT NULL,
    date DATE NOT NULL,
    group_id BIGINT NOT NULL,
    payer_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_shared_expenses_group
        FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_shared_expenses_payer
        FOREIGN KEY (payer_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS expense_shares (
    id BIGINT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(12, 2) NOT NULL,
    shared_expense_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_expense_shares_expense_user
        UNIQUE (shared_expense_id, user_id),
    CONSTRAINT fk_expense_shares_expense
        FOREIGN KEY (shared_expense_id) REFERENCES shared_expenses (id),
    CONSTRAINT fk_expense_shares_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS settlements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(12, 2) NOT NULL,
    note VARCHAR(255),
    created_at DATETIME(6) NOT NULL,
    group_id BIGINT NOT NULL,
    from_user_id BIGINT NOT NULL,
    to_user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_settlements_group
        FOREIGN KEY (group_id) REFERENCES expense_groups (id),
    CONSTRAINT fk_settlements_from_user
        FOREIGN KEY (from_user_id) REFERENCES users (id),
    CONSTRAINT fk_settlements_to_user
        FOREIGN KEY (to_user_id) REFERENCES users (id)
) ENGINE=InnoDB;

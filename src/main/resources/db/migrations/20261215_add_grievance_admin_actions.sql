-- Additive, non-destructive audit table for persistent administrator activity.
-- Hibernate ddl-auto=update also creates this table when the application starts.
CREATE TABLE IF NOT EXISTS grievance_admin_actions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    grievance_id BIGINT NOT NULL,
    action_type VARCHAR(60) NOT NULL,
    description VARCHAR(300) NOT NULL,
    performed_by_username VARCHAR(100) NOT NULL,
    performed_by_name VARCHAR(150) NOT NULL,
    performed_by_role VARCHAR(60) NOT NULL,
    performed_by_department VARCHAR(100) NULL,
    previous_value VARCHAR(500) NULL,
    new_value VARCHAR(500) NULL,
    remarks TEXT NULL,
    performed_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_grievance_admin_actions_grievance_time (grievance_id, performed_at),
    CONSTRAINT fk_grievance_admin_actions_grievance
        FOREIGN KEY (grievance_id) REFERENCES grievances(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

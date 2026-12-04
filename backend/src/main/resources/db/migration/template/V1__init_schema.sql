-- Initial schema of the template (users, local roles, items).
--
-- Template migrations use versions V1 to V999 (db/migration/template),
-- application migrations V1000 and up (db/migration/app).
-- Never modify a migration once it has been applied to a database:
-- add a new one instead.

CREATE TABLE users (
    id          BIGINT       NOT NULL,
    created_at  DATETIME(6)  DEFAULT NULL,
    updated_at  DATETIME(6)  DEFAULT NULL,
    deleted     BIT(1)       NOT NULL,
    first_name  VARCHAR(255) NOT NULL,
    last_name   VARCHAR(255) DEFAULT NULL,
    login       VARCHAR(255) NOT NULL,
    main_role   ENUM('ADMIN','MANAGER','USER') NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_login UNIQUE (login)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    created_at  DATETIME(6)  DEFAULT NULL,
    updated_at  DATETIME(6)  DEFAULT NULL,
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE users_app_specific_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_users_app_specific_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_users_app_specific_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE items (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    created_at  DATETIME(6)   DEFAULT NULL,
    updated_at  DATETIME(6)   DEFAULT NULL,
    deleted     BIT(1)        NOT NULL,
    name        VARCHAR(255)  DEFAULT NULL,
    description VARCHAR(1000) DEFAULT NULL,
    author_id   BIGINT        DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_items_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

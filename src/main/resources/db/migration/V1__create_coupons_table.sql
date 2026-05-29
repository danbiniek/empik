CREATE TABLE coupons
(
    uuid         VARCHAR(50) PRIMARY KEY,
    code         VARCHAR(50) UNIQUE,
    created      DATE       NOT NULL DEFAULT NOW(),
    max_use      INT        NOT NULL,
    current_use  INT        NOT NULL DEFAULT 0,
    country_code VARCHAR(2) NULL
);
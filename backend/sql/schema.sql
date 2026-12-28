-- CampusMate database. Safe to run more than once: it never drops data.
CREATE TABLE IF NOT EXISTS Users (
    user_id            INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    authentication_uid VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE, -- Firebase Auth UID
    display_name       VARCHAR(80)  NOT NULL,
    email              VARCHAR(255) NOT NULL,
    role               ENUM('student', 'admin') NOT NULL DEFAULT 'student'                 -- only changed by hand, see README
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS Campus_records (
    record_id     INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id       INT UNSIGNED NOT NULL,
    title         VARCHAR(100)  NOT NULL,
    description   VARCHAR(1000) NOT NULL,
    category      ENUM('Study Spaces', 'Campus Facilities', 'Campus Issues') NOT NULL,
    status        ENUM('New', 'Verified', 'Resolved') NOT NULL DEFAULT 'New',
    location_name VARCHAR(255)  NOT NULL,
    latitude      DECIMAL(9, 6) NOT NULL,
    longitude     DECIMAL(9, 6) NOT NULL,
    `timestamp`   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,                        -- set by the server
    CONSTRAINT fk_record_owner FOREIGN KEY (user_id) REFERENCES Users (user_id) ON DELETE CASCADE,
    CONSTRAINT chk_latitude  CHECK (latitude  BETWEEN -90  AND 90),
    CONSTRAINT chk_longitude CHECK (longitude BETWEEN -180 AND 180),
    INDEX idx_filter (category, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

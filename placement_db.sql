CREATE DATABASE IF NOT EXISTS placement_db;
USE placement_db;

CREATE TABLE IF NOT EXISTS students (
    student_id       VARCHAR(20)  NOT NULL,
    name             VARCHAR(100) NOT NULL,
    email            VARCHAR(100) NOT NULL,
    phone            VARCHAR(20)  NOT NULL,
    branch           VARCHAR(20)  NOT NULL,
    semester         INT          NOT NULL,
    cgpa             DOUBLE       NOT NULL,
    backlogs         INT          NOT NULL,
    aptitude_score   INT          NOT NULL DEFAULT 0,
    technical_score  INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (student_id)
);

CREATE TABLE IF NOT EXISTS companies (
    company_id       VARCHAR(20)  NOT NULL,
    company_name     VARCHAR(100) NOT NULL,
    minimum_cgpa     DOUBLE       NOT NULL,
    maximum_backlogs INT          NOT NULL,
    PRIMARY KEY (company_id)
);

CREATE TABLE IF NOT EXISTS company_branches (
    company_id  VARCHAR(20) NOT NULL,
    branch      VARCHAR(20) NOT NULL,
    PRIMARY KEY (company_id, branch),
    FOREIGN KEY (company_id) REFERENCES companies(company_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS interview_slots (
    slot_id      VARCHAR(20)  NOT NULL,
    student_id   VARCHAR(20)  NOT NULL,
    student_name VARCHAR(100) NOT NULL,
    company_name VARCHAR(100) NOT NULL,
    round_name   VARCHAR(100) NOT NULL,
    room         VARCHAR(100) NOT NULL,
    time_slot    VARCHAR(50)  NOT NULL,
    drive_date   VARCHAR(30)  NOT NULL,
    passed       BOOLEAN      NOT NULL DEFAULT FALSE,
    PRIMARY KEY (slot_id)
);

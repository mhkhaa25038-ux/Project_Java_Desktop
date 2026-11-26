-- DA SUA: truy van kiem tra cuoi file chi ro labsync_db, tranh loi #1109 khi phpMyAdmin chon information_schema.
-- Neu da import du 25 bang/2 view thi KHONG import lai file nay; chi chay truy van kiem tra rieng.
-- ============================================================
-- LABSYNC | CSDL MOI TRONG, CHI GIU TAI KHOAN DANG NHAP GOC
-- SUA TRUC TIEP TU SQL GOC v35 TRONG PROJECT DA GUI
-- KHONG CHUC NANG GIANG VIEN XIN NGHI / XET DUYET HOC BU
-- ============================================================
-- Database: labsync_db (GIU NGUYEN ten goc, KHONG tao DB ten khac)
-- MySQL 8.x, utf8mb4; import CHI 1 LAN khi CSDL chua co bang.
-- KHONG co lenh DROP / DELETE / TRUNCATE / ALTER.
-- 25 bang goc, 2 view; du lieu hoc vien, lop, phong, may, buoi hoc TRONG.
-- Giu 4 vai tro + 7 tai khoan dang nhap DEMO da co trong SQL goc.
-- Giu 3 ho so instructor lien ket user_id de giang vien dang nhap/dung app.
-- KHONG the tu sao chep tai khoan rieng o MySQL hien tai ma khong co dump.
-- Neu labsync_db cu con bang: can su dung CSDL TRONG; import chong se bao loi.
-- Bang schedule_change_history DUOC GIU LAI cho chuc nang doi lich,
-- nhung bo 6 cot, 2 index, 1 FK va gia tri LEAVE_REQUEST cua v35.
-- ============================================================

SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS `labsync_db`
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `labsync_db`;

-- 1. AUTHENTICATION AND ROLE-BASED ACCESS (Business operation 10)
CREATE TABLE roles (
  role_id TINYINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  role_code VARCHAR(30) NOT NULL UNIQUE,
  role_name VARCHAR(60) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE user_accounts (
  user_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(60) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  full_name VARCHAR(150) NOT NULL,
  email VARCHAR(150) UNIQUE,
  role_id TINYINT UNSIGNED NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES roles(role_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 2. TRAINING TECHNOLOGIES, INSTRUCTORS AND BATCHES (Operations 2-3)
CREATE TABLE training_technologies (
  technology_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  technology_code VARCHAR(30) NOT NULL UNIQUE,
  technology_name VARCHAR(100) NOT NULL,
  description VARCHAR(500),
  is_active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE instructors (
  instructor_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  instructor_code VARCHAR(30) NOT NULL UNIQUE,
  full_name VARCHAR(150) NOT NULL,
  phone VARCHAR(25),
  email VARCHAR(150) UNIQUE,
  user_id BIGINT UNSIGNED UNIQUE,
  status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
  CONSTRAINT fk_instructor_user FOREIGN KEY (user_id) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE instructor_skills (
  instructor_id BIGINT UNSIGNED NOT NULL,
  technology_id BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (instructor_id, technology_id),
  CONSTRAINT fk_skill_instructor FOREIGN KEY (instructor_id) REFERENCES instructors(instructor_id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_skill_technology FOREIGN KEY (technology_id) REFERENCES training_technologies(technology_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE students (
  student_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  student_code VARCHAR(30) NOT NULL UNIQUE,
  full_name VARCHAR(150) NOT NULL,
  national_id VARCHAR(25) UNIQUE,
  email VARCHAR(150) UNIQUE,
  phone VARCHAR(25) UNIQUE,
  date_of_birth DATE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE batches (
  batch_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  batch_code VARCHAR(30) NOT NULL UNIQUE,
  technology_id BIGINT UNSIGNED NOT NULL,
  track_type ENUM('FAST_TRACK','NORMAL_TRACK','SLOW_TRACK') NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  max_students INT UNSIGNED NOT NULL,
  status ENUM('PLANNED','OPEN','IN_PROGRESS','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PLANNED',
  created_by BIGINT UNSIGNED,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_batch_technology FOREIGN KEY (technology_id) REFERENCES training_technologies(technology_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_batch_creator FOREIGN KEY (created_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- ISO weekday: 1=Monday, ..., 7=Sunday
CREATE TABLE batch_weekly_schedules (
  weekly_schedule_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  batch_id BIGINT UNSIGNED NOT NULL,
  weekday TINYINT UNSIGNED NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  UNIQUE KEY uq_batch_weekday_shift (batch_id, weekday, start_time, end_time),
  CONSTRAINT fk_weekly_batch FOREIGN KEY (batch_id) REFERENCES batches(batch_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 3. STUDENT ENROLLMENT (Operation 1)
-- Unique student+batch pair prevents duplicate enrollment records.
-- To re-enroll a cancelled student, reactivate the original record.
CREATE TABLE enrollments (
  enrollment_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  student_id BIGINT UNSIGNED NOT NULL,
  batch_id BIGINT UNSIGNED NOT NULL,
  status ENUM('ACTIVE','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
  enrolled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  cancelled_at TIMESTAMP NULL DEFAULT NULL,
  UNIQUE KEY uq_student_batch (student_id, batch_id),
  INDEX idx_enroll_batch_status (batch_id, status),
  CONSTRAINT fk_enroll_student FOREIGN KEY (student_id) REFERENCES students(student_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_enroll_batch FOREIGN KEY (batch_id) REFERENCES batches(batch_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 4. INSTRUCTOR ASSIGNMENTS (Operation 3)
-- One active assignment per batch is enforced by Java service logic.
-- The Java service locks the batch row before closing/inserting assignments.
-- Generated columns were removed to avoid error #1215 on older MySQL versions.
CREATE TABLE instructor_assignments (
  assignment_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  batch_id BIGINT UNSIGNED NOT NULL,
  instructor_id BIGINT UNSIGNED NOT NULL,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ended_at DATETIME NULL,
  assigned_by BIGINT UNSIGNED,
  INDEX idx_assignment_batch_active (batch_id, ended_at),
  INDEX idx_assignment_instructor (instructor_id, assigned_at, ended_at),
  CONSTRAINT fk_assign_batch FOREIGN KEY (batch_id) REFERENCES batches(batch_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_assign_instructor FOREIGN KEY (instructor_id) REFERENCES instructors(instructor_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_assign_user FOREIGN KEY (assigned_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 5. LABORATORIES AND PRACTICAL-SESSION SCHEDULING (Operations 4-6)
CREATE TABLE laboratories (
  lab_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  lab_code VARCHAR(30) NOT NULL UNIQUE,
  lab_name VARCHAR(100) NOT NULL,
  location VARCHAR(200),
  capacity INT UNSIGNED NOT NULL,
  status ENUM('ACTIVE','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'ACTIVE'
) ENGINE=InnoDB;

CREATE TABLE practical_sessions (
  session_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  batch_id BIGINT UNSIGNED NOT NULL,
  instructor_id BIGINT UNSIGNED NOT NULL,
  start_at DATETIME NOT NULL,
  end_at DATETIME NOT NULL,
  status ENUM('SCHEDULED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
  scheduled_by BIGINT UNSIGNED,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_session_batch_time (batch_id, start_at, end_at),
  INDEX idx_session_instructor_time (instructor_id, start_at, end_at),
  CONSTRAINT fk_session_batch FOREIGN KEY (batch_id) REFERENCES batches(batch_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_session_instructor FOREIGN KEY (instructor_id) REFERENCES instructors(instructor_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_session_creator FOREIGN KEY (scheduled_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE schedule_change_history (
  change_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT UNSIGNED NOT NULL,
  old_start_at DATETIME,
  old_end_at DATETIME,
  new_start_at DATETIME,
  new_end_at DATETIME,
  old_instructor_id BIGINT UNSIGNED,
  new_instructor_id BIGINT UNSIGNED,
  old_status VARCHAR(20),
  new_status VARCHAR(20),
  reason VARCHAR(500) NOT NULL,
  changed_by BIGINT UNSIGNED,
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_change_session FOREIGN KEY (session_id) REFERENCES practical_sessions(session_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_change_old_instructor FOREIGN KEY (old_instructor_id) REFERENCES instructors(instructor_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_change_new_instructor FOREIGN KEY (new_instructor_id) REFERENCES instructors(instructor_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_change_user FOREIGN KEY (changed_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;


-- Lab allocation history: released_at NULL denotes the current allocation.
-- The Java service locks the session/lab row to prevent duplicate allocations.
CREATE TABLE lab_allocations (
  allocation_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT UNSIGNED NOT NULL,
  lab_id BIGINT UNSIGNED NOT NULL,
  allocated_by BIGINT UNSIGNED,
  allocated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  released_at DATETIME NULL,
  note VARCHAR(500),
  INDEX idx_allocation_session_active (session_id, released_at),
  INDEX idx_allocation_lab (lab_id, released_at),
  CONSTRAINT fk_alloc_session FOREIGN KEY (session_id) REFERENCES practical_sessions(session_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_alloc_lab FOREIGN KEY (lab_id) REFERENCES laboratories(lab_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_alloc_user FOREIGN KEY (allocated_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 6. COMPUTER INVENTORY AND ROOM MOVEMENTS (Operation 7)
CREATE TABLE computers (
  computer_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  computer_code VARCHAR(30) NOT NULL UNIQUE,
  lab_id BIGINT UNSIGNED NULL,
  cpu_model VARCHAR(120) NOT NULL,
  cpu_cores SMALLINT UNSIGNED NOT NULL,
  ram_gb DECIMAL(8,2) NOT NULL,
  storage_gb DECIMAL(10,2) NOT NULL,
  os_name VARCHAR(100) NOT NULL,
  status ENUM('WORKING','FAULTY','UNDER_MAINTENANCE') NOT NULL DEFAULT 'WORKING',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_computer_lab_status (lab_id, status),
  CONSTRAINT fk_computer_lab FOREIGN KEY (lab_id) REFERENCES laboratories(lab_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE computer_configuration_history (
  history_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  computer_id BIGINT UNSIGNED NOT NULL,
  old_configuration LONGTEXT,
  new_configuration LONGTEXT NOT NULL,
  change_reason VARCHAR(500),
  changed_by BIGINT UNSIGNED,
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_config_hist_computer FOREIGN KEY (computer_id) REFERENCES computers(computer_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_config_hist_user FOREIGN KEY (changed_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE computer_room_history (
  movement_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  computer_id BIGINT UNSIGNED NOT NULL,
  old_lab_id BIGINT UNSIGNED,
  new_lab_id BIGINT UNSIGNED,
  moved_by BIGINT UNSIGNED,
  moved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reason VARCHAR(500),
  CONSTRAINT fk_move_computer FOREIGN KEY (computer_id) REFERENCES computers(computer_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_move_old_lab FOREIGN KEY (old_lab_id) REFERENCES laboratories(lab_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_move_new_lab FOREIGN KEY (new_lab_id) REFERENCES laboratories(lab_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_move_user FOREIGN KEY (moved_by) REFERENCES user_accounts(user_id)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Room readiness is calculated live by Java from ACTIVE enrollments, WORKING PCs and capacity.
-- 8. ATTENDANCE: Instructor actions under agreed Student & Training scope
CREATE TABLE attendance (
  session_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  attendance_status ENUM('PRESENT','ABSENT','LATE','EXCUSED') NOT NULL,
  recorded_by BIGINT UNSIGNED NOT NULL,
  recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (session_id, student_id),
  CONSTRAINT fk_attendance_session FOREIGN KEY (session_id) REFERENCES practical_sessions(session_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_attendance_student FOREIGN KEY (student_id) REFERENCES students(student_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_attendance_user FOREIGN KEY (recorded_by) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Full attendance audit trail. Every INSERT/UPDATE should also write a row
-- here in the same JDBC transaction (including reason for corrections).
CREATE TABLE attendance_change_history (
  attendance_change_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  old_status ENUM('PRESENT','ABSENT','LATE','EXCUSED'),
  new_status ENUM('PRESENT','ABSENT','LATE','EXCUSED') NOT NULL,
  action_type ENUM('CREATED','UPDATED') NOT NULL,
  change_reason VARCHAR(500),
  changed_by BIGINT UNSIGNED NOT NULL,
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_attendance_audit_session (session_id, student_id, changed_at),
  CONSTRAINT fk_att_hist_record FOREIGN KEY (session_id, student_id)
    REFERENCES attendance(session_id, student_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_att_hist_user FOREIGN KEY (changed_by) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 9. EQUIPMENT INCIDENTS AND MAINTENANCE (Operation 9)
CREATE TABLE incident_tickets (
  incident_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  incident_code VARCHAR(40) NOT NULL UNIQUE,
  computer_id BIGINT UNSIGNED NOT NULL,
  reported_by BIGINT UNSIGNED NOT NULL,
  severity ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  title VARCHAR(200) NOT NULL,
  description TEXT NOT NULL,
  status ENUM('OPEN','ASSIGNED','IN_PROGRESS','RESOLVED','CLOSED') NOT NULL DEFAULT 'OPEN',
  assigned_technician_id BIGINT UNSIGNED,
  resolution_summary TEXT,
  reported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  resolved_at DATETIME,
  closed_at DATETIME,
  INDEX idx_incident_computer_status (computer_id, status),
  INDEX idx_incident_technician (assigned_technician_id, status),
  CONSTRAINT fk_incident_computer FOREIGN KEY (computer_id) REFERENCES computers(computer_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_incident_reporter FOREIGN KEY (reported_by) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_incident_technician FOREIGN KEY (assigned_technician_id) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- Track each status transition instead of overwriting past incident progress.
CREATE TABLE incident_status_history (
  incident_status_history_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  incident_id BIGINT UNSIGNED NOT NULL,
  old_status ENUM('OPEN','ASSIGNED','IN_PROGRESS','RESOLVED','CLOSED'),
  new_status ENUM('OPEN','ASSIGNED','IN_PROGRESS','RESOLVED','CLOSED') NOT NULL,
  changed_by BIGINT UNSIGNED NOT NULL,
  change_reason VARCHAR(500),
  changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_inc_status_history (incident_id, changed_at),
  CONSTRAINT fk_inc_status_incident FOREIGN KEY (incident_id) REFERENCES incident_tickets(incident_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_inc_status_user FOREIGN KEY (changed_by) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE maintenance_logs (
  maintenance_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  incident_id BIGINT UNSIGNED NOT NULL,
  technician_id BIGINT UNSIGNED NOT NULL,
  action_taken TEXT NOT NULL,
  result_notes TEXT,
  computer_status_after ENUM('WORKING','FAULTY','UNDER_MAINTENANCE'),
  performed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_maintenance_incident FOREIGN KEY (incident_id) REFERENCES incident_tickets(incident_id)
    ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_maintenance_technician FOREIGN KEY (technician_id) REFERENCES user_accounts(user_id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 10. REPORTING & STATISTICS: views, NOT independent data copies
CREATE VIEW v_batch_enrollment AS
SELECT b.batch_id, b.batch_code, b.track_type, b.status, b.max_students,
       COUNT(CASE WHEN e.status = 'ACTIVE' THEN 1 END) AS active_students,
       b.max_students - COUNT(CASE WHEN e.status = 'ACTIVE' THEN 1 END) AS remaining_seats
FROM batches b LEFT JOIN enrollments e ON e.batch_id = b.batch_id
GROUP BY b.batch_id, b.batch_code, b.track_type, b.status, b.max_students;

CREATE VIEW v_lab_computer_status AS
SELECT l.lab_id, l.lab_code, l.lab_name, l.capacity, l.status,
       COUNT(c.computer_id) AS total_computers,
       COUNT(CASE WHEN c.status = 'WORKING' THEN 1 END) AS working_computers,
       COUNT(CASE WHEN c.status = 'FAULTY' THEN 1 END) AS faulty_computers,
       COUNT(CASE WHEN c.status = 'UNDER_MAINTENANCE' THEN 1 END) AS maintenance_computers
FROM laboratories l LEFT JOIN computers c ON c.lab_id = l.lab_id
GROUP BY l.lab_id, l.lab_code, l.lab_name, l.capacity, l.status;


-- End of simplified 9-business-operation schema.

CREATE TABLE IF NOT EXISTS user_profiles (
  user_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  phone VARCHAR(25) NULL,
  biography VARCHAR(500) NULL,
  photo_data MEDIUMBLOB NULL,
  photo_type VARCHAR(20) NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_password_resets (
  user_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  token_hash CHAR(64) NOT NULL,
  expires_at DATETIME NOT NULL,
  issued_by BIGINT UNSIGNED NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_reset_issuer FOREIGN KEY (issued_by) REFERENCES user_accounts(user_id) ON DELETE RESTRICT
) ENGINE=InnoDB;


-- ADMINISTRATOR: MA DU PHONG TU KHOI PHUC (theo v14).
-- Integrated into the v15 one-time clean installation; no separate upgrade is needed.
USE labsync_db;
CREATE TABLE IF NOT EXISTS admin_backup_codes (
  code_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  code_hash CHAR(64) NOT NULL UNIQUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_backup_user FOREIGN KEY(user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE,
  INDEX idx_backup_user(user_id)
) ENGINE=InnoDB;

-- ============================================================
-- DU LIEU KHOI TAO: CHI TAI KHOAN/QUYEN VA HO SO GV LIEN KET
-- GIU NGUYEN PASSWORD HASH va USERNAME tu SQL demo goc.
-- ============================================================
INSERT INTO roles (role_id, role_code, role_name) VALUES
(1, 'ADMINISTRATOR', 'Administrator'),
(2, 'TRAINING_STAFF', 'Training Staff'),
(3, 'INSTRUCTOR', 'Instructor'),
(4, 'TECHNICAL_STAFF', 'Technical Staff');

INSERT INTO user_accounts (user_id, username, password_hash, full_name, email, role_id, is_active) VALUES
(1, 'admin_demo', 'pbkdf2$210000$YM8zA2WQK+nW39/H9K9q2A==$uz+DC6AFrgUV8ZRvwgdB2+6d5N45b4EU6J2czqKZCD4=', 'LabSync Administrator', 'admin.demo@example.test', 1, 1),
(2, 'kha_demo', 'pbkdf2$210000$Lw0MHjcT8pUjXj1y7nWkLQ==$kGU9A84gwjraNxrOcCxJi0/aK2+AtrX9NSiYSIMl7ws=', 'Mai Hữu Kha', 'kha.demo@example.test', 2, 1),
(3, 'gia_demo', 'pbkdf2$210000$vz86OwtLbUmYg6ttOQ3zLg==$ZNy42CI/uyOggV4+T3yBl0vGkAD1Vtcp5SLfbuCYqPI=', 'Nguyễn Hoàng Gia', 'gia.demo@example.test', 2, 1),
(4, 'gv_java', 'pbkdf2$210000$KefevxVqeduPelN9gtuIaw==$pJuwFHUxhGoC1fWGLsXHlgbmAgzMaHJYDDsaYPDGRhA=', 'Java Instructor', 'gv.java@example.test', 3, 1),
(5, 'gv_dotnet', 'pbkdf2$210000$AmVMsRJ1pl9qhXZS3yR3Qg==$cwGR2LtxCkH5SzKCuxViK54oHvvlfZNUyC0+zWIrKBk=', '.NET Instructor', 'gv.dotnet@example.test', 3, 1),
(6, 'gv_network', 'pbkdf2$210000$Fa2NkHQWfkTIo8k9AHMwMg==$5uvkhNuFhRNAdki1xCHVUzzCCMt0rY9CXdRct2vqDdI=', 'Networking Instructor', 'gv.network@example.test', 3, 1),
(7, 'bao_demo', 'pbkdf2$210000$boMzs5ASEr2jSsn26/684Q==$rG4StRfJqZJNwz/hfccjt6rdMFjF1ogovVRUruy5gi0=', 'Nguyễn Gia Bảo', 'bao.demo@example.test', 4, 1);

INSERT INTO instructors (instructor_id, instructor_code, full_name, phone, email, user_id, status) VALUES
(1, 'INS-JAVA-01', 'Nguyễn Minh Anh', '0000001001', 'minhanh@example.test', 4, 'ACTIVE'),
(2, 'INS-DOTNET-01', 'Trần Phương Lan', '0000001002', 'phuonglan@example.test', 5, 'ACTIVE'),
(3, 'INS-NET-01', 'Lê Quốc Bảo', '0000001003', 'quocbao@example.test', 6, 'ACTIVE');

-- KIEM TRA SAU IMPORT (chi doc):
SELECT r.role_code, u.username, u.full_name, u.is_active
FROM `labsync_db`.`user_accounts` AS u
JOIN `labsync_db`.`roles` AS r ON r.role_id=u.role_id
ORDER BY u.user_id;

SELECT 'tables' AS kind, COUNT(*) AS total
FROM information_schema.TABLES
WHERE TABLE_SCHEMA='labsync_db' AND TABLE_TYPE='BASE TABLE'
UNION ALL
SELECT 'views', COUNT(*)
FROM information_schema.TABLES
WHERE TABLE_SCHEMA='labsync_db' AND TABLE_TYPE='VIEW';

-- Su dung ten database day du de cau lenh kiem tra van chay dung
-- khi phpMyAdmin dang mo mot database khac (vi du information_schema).
SELECT
    (SELECT COUNT(*) FROM `labsync_db`.`students`) AS students,
    (SELECT COUNT(*) FROM `labsync_db`.`batches`) AS batches,
    (SELECT COUNT(*) FROM `labsync_db`.`practical_sessions`) AS sessions,
    (SELECT COUNT(*) FROM `labsync_db`.`laboratories`) AS laboratories,
    (SELECT COUNT(*) FROM `labsync_db`.`computers`) AS computers;

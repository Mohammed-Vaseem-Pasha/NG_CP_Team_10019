-- ============================================================
-- CareBridge MySQL Schema
-- Compatible with MySQL 8.x
-- ============================================================

CREATE DATABASE IF NOT EXISTS carebridge_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE carebridge_db;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    phone VARCHAR(20) NOT NULL,
    password VARCHAR(255) NOT NULL,
    address VARCHAR(255),
    latitude DOUBLE,
    longitude DOUBLE,
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Service Providers Table
CREATE TABLE IF NOT EXISTS providers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    name VARCHAR(120) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(160),
    provider_type VARCHAR(40) NOT NULL,
    service_category VARCHAR(80) NOT NULL,
    experience INT NOT NULL DEFAULT 0,
    area VARCHAR(120) NOT NULL DEFAULT 'Hanamkonda',
    location VARCHAR(255) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    availability VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    rating DOUBLE NOT NULL DEFAULT 4.5,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    charges DOUBLE DEFAULT 0.0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_provider_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 3. Service Requests Table (Home Services & General Requests)
CREATE TABLE IF NOT EXISTS service_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(80) NOT NULL,
    service_type VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    location VARCHAR(255) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    source VARCHAR(30) NOT NULL DEFAULT 'WEB',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    booking_number BIGINT NULL,
    booking_code VARCHAR(30) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_request_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 4. Vehicle Emergencies Table
CREATE TABLE IF NOT EXISTS vehicle_emergencies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    vehicle_type VARCHAR(40) NOT NULL,
    emergency_type VARCHAR(60) NOT NULL,
    problem_description TEXT NOT NULL,
    location VARCHAR(255) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    status VARCHAR(30) NOT NULL DEFAULT 'REPORTED',
    booking_number BIGINT NULL,
    booking_code VARCHAR(30) NULL,
    assigned_provider_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_emergency_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_emergency_provider FOREIGN KEY (assigned_provider_id) REFERENCES providers(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 5. Community Helpers Table
CREATE TABLE IF NOT EXISTS community_helpers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    provider_id BIGINT NULL,
    name VARCHAR(120) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    skills VARCHAR(255) NOT NULL,
    location VARCHAR(255) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    charges DOUBLE NOT NULL DEFAULT 0.0,
    availability BOOLEAN NOT NULL DEFAULT TRUE,
    rating DOUBLE NOT NULL DEFAULT 4.7,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_helper_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 6. Bookings Table
CREATE TABLE IF NOT EXISTS bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    provider_id BIGINT NOT NULL,
    service_type VARCHAR(100) NOT NULL,
    description TEXT,
    location VARCHAR(255) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'REQUEST_CREATED',
    booking_number BIGINT NULL,
    booking_code VARCHAR(30) NULL,
    user_rating INT NULL,
    rating_feedback TEXT NULL,
    created_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_booking_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_booking_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 7. Booking Notifications Table
CREATE TABLE IF NOT EXISTS booking_notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    receiver_type VARCHAR(30) NOT NULL,
    receiver_id BIGINT NULL,
    message VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'UNREAD',
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 8. Chat Messages Table
CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    message TEXT NOT NULL,
    timestamp DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'SENT',
    CONSTRAINT fk_chat_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 9. Travel Drivers Table
CREATE TABLE IF NOT EXISTS drivers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NULL,
    password VARCHAR(255) NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'DRIVER',
    phone VARCHAR(20) NOT NULL,
    vehicle_type VARCHAR(30) NOT NULL,
    vehicle_number VARCHAR(30) NOT NULL,
    area VARCHAR(120) NOT NULL,
    location VARCHAR(255) NOT NULL DEFAULT 'Warangal',
    address VARCHAR(255) NOT NULL,
    latitude DOUBLE NOT NULL,
    longitude DOUBLE NOT NULL,
    availability VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    rating DOUBLE NOT NULL DEFAULT 4.7,
    CONSTRAINT fk_driver_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 10. Warangal Travel Bookings Table
CREATE TABLE IF NOT EXISTS travel_bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    passenger_name VARCHAR(120) NULL,
    driver_id BIGINT NULL,
    vehicle_type VARCHAR(30) NOT NULL,
    pickup_location VARCHAR(255) NOT NULL,
    destination_location VARCHAR(255) NOT NULL,
    pickup_latitude DOUBLE NOT NULL,
    pickup_longitude DOUBLE NOT NULL,
    destination_latitude DOUBLE NOT NULL,
    destination_longitude DOUBLE NOT NULL,
    distance_km DOUBLE NOT NULL,
    estimated_minutes INT NOT NULL,
    estimated_fare DOUBLE NOT NULL,
    distance VARCHAR(60) NOT NULL DEFAULT '0 km',
    estimated_time VARCHAR(60) NOT NULL DEFAULT '0 mins',
    fare DOUBLE NOT NULL DEFAULT 0.0,
    status VARCHAR(50) NOT NULL DEFAULT 'REQUESTED',
    booking_number BIGINT NULL,
    booking_code VARCHAR(30) NULL,
    created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_travel_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_travel_driver FOREIGN KEY (driver_id) REFERENCES drivers(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 11. Travel Ride Chat Messages Table
CREATE TABLE IF NOT EXISTS travel_chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    message TEXT NOT NULL,
    timestamp DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'SENT',
    CONSTRAINT fk_travel_chat_booking FOREIGN KEY (booking_id) REFERENCES travel_bookings(id) ON DELETE CASCADE
) ENGINE=InnoDB;

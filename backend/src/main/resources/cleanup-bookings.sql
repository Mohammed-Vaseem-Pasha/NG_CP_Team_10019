-- ============================================================
-- CareBridge Pre-Demo Transaction Cleanup & Sequence Reset
-- Clears old demo bookings, requests, notifications, and chats
-- while preserving all users, demo accounts, providers,
-- community helpers, and drivers.
-- ============================================================

USE carebridge_db;

SET FOREIGN_KEY_CHECKS = 0;

DELETE FROM travel_chat_messages;
DELETE FROM chat_messages;
DELETE FROM booking_notifications;
DELETE FROM bookings;
DELETE FROM travel_bookings;
DELETE FROM vehicle_emergencies;
DELETE FROM service_requests;

ALTER TABLE travel_chat_messages AUTO_INCREMENT = 1;
ALTER TABLE chat_messages AUTO_INCREMENT = 1;
ALTER TABLE booking_notifications AUTO_INCREMENT = 1;
ALTER TABLE bookings AUTO_INCREMENT = 1;
ALTER TABLE travel_bookings AUTO_INCREMENT = 1;
ALTER TABLE vehicle_emergencies AUTO_INCREMENT = 1;
ALTER TABLE service_requests AUTO_INCREMENT = 1;

SET FOREIGN_KEY_CHECKS = 1;

-- ==========================================
-- USERS
-- Demo password: password
-- Replace the BCrypt placeholder with a valid
-- hash generated using BCryptPasswordEncoder.
-- ==========================================

INSERT INTO users (name, email, password, role)
VALUES
('Admin User', 'admin@bookstore.com',
 '$2y$10$KH6vUrMEY1Ub4mbUxQ47EO91OVgJd7KXQRZ9jNFYtSHkP/tgtl.UO', 'ADMIN'),

('Aarav Sharma', 'aarav@bookstore.com',
 '$2y$10$LMcJ80Q0TE1jONiJgbSyZuiNyTDqheGzMfv0i3Qm4bvDScR42dcPe', 'USER'),

('Priya Verma', 'priya@bookstore.com',
 '$2y$10$8ex6KBpq22qLePwiuPSNH.EYizIYkjR1ADk9HePHKl8ct0lEeOUya', 'USER');
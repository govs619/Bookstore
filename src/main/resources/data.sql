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


-- ==========================================
-- BOOKS
-- ==========================================

INSERT INTO books
(title, author, description, price, stock)
VALUES
('Effective Java', 'Joshua Bloch',
 'Best practices for the Java programming language.',
 650.00, 12),

('Clean Code', 'Robert C. Martin',
 'A handbook of agile software craftsmanship.',
 550.00, 8),

('Spring in Action', 'Craig Walls',
 'Practical guide to building applications with Spring.',
 720.00, 10),

('Designing Data-Intensive Applications',
 'Martin Kleppmann',
 'Principles for reliable, scalable data systems.',
 899.00, 5),

('The Pragmatic Programmer',
 'David Thomas and Andrew Hunt',
 'Classic advice for software developers.',
 600.00, 15),

('Head First Design Patterns',
 'Eric Freeman and Elisabeth Robson',
 'An accessible introduction to design patterns.',
 780.00, 7),

('Refactoring', 'Martin Fowler',
 'Improving the design of existing code.',
 850.00, 4),

('Java: The Complete Reference',
 'Herbert Schildt',
 'Comprehensive reference for Java.',
 999.00, 9);


-- ==========================================
-- CARTS
-- ==========================================

INSERT INTO carts (user_id) VALUES
(2),
(3);


-- ==========================================
-- CART ITEMS
-- ==========================================

INSERT INTO cart_items
(cart_id, book_id, quantity)
VALUES
(1, 1, 1),
(1, 3, 2),
(2, 2, 1),
(2, 5, 1);


-- ==========================================
-- ORDERS
-- ==========================================

INSERT INTO orders
(user_id, total_amount, status, order_date, idempotency_key, payment_method)
VALUES
(2, 1200.00, 'DELIVERED',
 TIMESTAMP '2026-10-20 11:30:00',
 '6f1c2a4e-8b3d-4e5f-9a70-1d2c3b4a5e61', 'VISA'),

(3, 780.00, 'PLACED',
 TIMESTAMP '2026-11-05 14:15:00',
 'a3b8d9c0-5e47-4f21-8c6a-7b9d0e1f2a34', 'MASTERCARD');


-- ==========================================
-- ORDER ITEMS
-- ==========================================

INSERT INTO order_items
(order_id, book_id, quantity, unit_price)
VALUES
(1, 1, 1, 650.00),
(1, 5, 1, 550.00),
(2, 6, 1, 780.00);
-- LibraSphere Default Roles and Configurable Library Settings

INSERT INTO roles (name, description) VALUES
('ROLE_ADMIN', 'System administrator with complete access to inventory, users, reports, audit logs, and settings'),
('ROLE_LIBRARIAN', 'Library staff managing circulation, copies, members, reservations, and fine collections'),
('ROLE_MEMBER', 'Registered library member able to browse catalog, reserve books, and view loans/fines');

INSERT INTO library_settings (setting_key, setting_value, value_type, description) VALUES
('library_name', 'LibraSphere Central Library', 'STRING', 'Display name of the library institution'),
('default_loan_days', '14', 'INTEGER', 'Standard borrowing duration in days for issued copies'),
('max_renewals', '2', 'INTEGER', 'Maximum number of times a loan can be renewed when unreserved'),
('default_borrow_limit', '5', 'INTEGER', 'Default maximum active loans allowed per member'),
('daily_fine_amount', '1.50', 'DECIMAL', 'Overdue fine charged per day per overdue book copy'),
('reservation_pickup_expiry_hours', '48', 'INTEGER', 'Hours a reserved copy is held for pickup before expiring'),
('due_soon_reminder_days', '2', 'INTEGER', 'Days before due date to send due-soon notifications'),
('membership_expiry_reminder_days', '14', 'INTEGER', 'Days before membership expiry to notify the member'),
('max_unpaid_fine_before_block', '25.00', 'DECIMAL', 'Unpaid fine threshold above which new borrowing is blocked');

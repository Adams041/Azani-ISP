CREATE DATABASE IF NOT EXISTS azani_isp;
USE azani_isp;

CREATE TABLE IF NOT EXISTS institutions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    category ENUM('PRIMARY', 'JUNIOR', 'SENIOR', 'COLLEGE') NOT NULL,
    contact_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    email VARCHAR(150) NOT NULL,
    user_count INT NOT NULL,
    computers_required INT NOT NULL DEFAULT 0,
    computers_available INT NOT NULL DEFAULT 0,
    lan_nodes_required INT NOT NULL DEFAULT 0,
    lan_nodes_available INT NOT NULL DEFAULT 0,
    bandwidth_mbps INT NOT NULL,
    installation_ready BOOLEAN NOT NULL DEFAULT FALSE,
    connection_status ENUM('PENDING_INSTALLATION', 'CONNECTED', 'DISCONNECTED')
        NOT NULL DEFAULT 'PENDING_INSTALLATION',
    upgrade_discount BOOLEAN NOT NULL DEFAULT FALSE,
    registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS charges (
    id INT AUTO_INCREMENT PRIMARY KEY,
    institution_id INT NOT NULL,
    charge_type ENUM('REGISTRATION', 'INSTALLATION', 'PC_PURCHASE', 'LAN_PURCHASE',
                     'MONTHLY', 'OVERDUE_FINE', 'RECONNECTION') NOT NULL,
    description VARCHAR(255) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    billing_month DATE NULL,
    due_date DATE NULL,
    paid BOOLEAN NOT NULL DEFAULT FALSE,
    paid_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_charges_institution FOREIGN KEY (institution_id)
        REFERENCES institutions(id) ON DELETE CASCADE,
    UNIQUE KEY uq_monthly_charge (institution_id, charge_type, billing_month)
);

CREATE TABLE IF NOT EXISTS payments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    institution_id INT NOT NULL,
    charge_id INT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    paid_at DATETIME NOT NULL,
    CONSTRAINT fk_payments_institution FOREIGN KEY (institution_id)
        REFERENCES institutions(id) ON DELETE CASCADE,
    CONSTRAINT fk_payments_charge FOREIGN KEY (charge_id)
        REFERENCES charges(id) ON DELETE CASCADE
);

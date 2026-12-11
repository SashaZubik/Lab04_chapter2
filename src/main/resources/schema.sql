CREATE TABLE IF NOT EXISTS rents (
    email VARCHAR(255) PRIMARY KEY,
    phone VARCHAR(50),
    owner_name VARCHAR(255) NOT NULL,
    rent_type VARCHAR(50) NOT NULL,
    category VARCHAR(50) NOT NULL,
    base_price DOUBLE NOT NULL,
    orders INT DEFAULT 1,
    paid BOOLEAN DEFAULT FALSE
);
CREATE TABLE IF NOT EXISTS sleeping_bags (
    id INT AUTO_INCREMENT PRIMARY KEY,
    rent_email VARCHAR(255) NOT NULL,
    bag_name VARCHAR(255) NOT NULL,
    bag_price DOUBLE NOT NULL,
    FOREIGN KEY (rent_email) REFERENCES rents(email) ON DELETE CASCADE
);
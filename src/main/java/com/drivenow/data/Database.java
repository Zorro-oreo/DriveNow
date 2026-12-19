package com.drivenow.data;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Database {
    private static final String URL = "jdbc:sqlite:drivenow.db";
    private Connection connection;

    public void connect(){
        try {
            connection = DriverManager.getConnection(URL);
            createTables();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot open database: " + e.getMessage(), e);
        }
    }

    private void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
            CREATE TABLE IF NOT EXISTS branches (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                city TEXT NOT NULL,
                address TEXT
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS car_categories (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                base_daily_rate REAL NOT NULL,
                interval_km INTEGER NOT NULL,
                interval_days INTEGER NOT NULL,
                rank INTEGER NOT NULL
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS cars (
                plate TEXT PRIMARY KEY,
                model TEXT NOT NULL,
                year INTEGER NOT NULL,
                km INTEGER NOT NULL,
                status TEXT NOT NULL CHECK (status IN ('AVAILABLE', 'RENTED', 'DUE_FOR_SERVICE', 'IN_SERVICE')),
                last_service_date TEXT,
                km_at_last_service INTEGER NOT NULL,
                category_id INTEGER NOT NULL REFERENCES car_categories(id),
                branch_id INTEGER NOT NULL REFERENCES branches(id)
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY,
                role TEXT NOT NULL CHECK (role IN ('CUSTOMER', 'STAFF', 'ADMIN')),
                name TEXT NOT NULL,
                phone TEXT,
                email TEXT NOT NULL UNIQUE,
                password_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
                license_number TEXT,
                outstanding_balance REAL DEFAULT 0,
                employee_id TEXT,
                branch_id INTEGER REFERENCES branches(id)
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS reservations (
                number TEXT PRIMARY KEY,
                customer_id INTEGER NOT NULL REFERENCES users(id),
                car_plate TEXT NOT NULL REFERENCES cars(plate),
                pickup_branch_id INTEGER NOT NULL REFERENCES branches(id),
                return_branch_id INTEGER NOT NULL REFERENCES branches(id),
                pickup_date TEXT NOT NULL,
                return_date TEXT NOT NULL,
                actual_return_time TEXT,
                pickup_km INTEGER,
                return_km INTEGER,
                total_price REAL NOT NULL,
                one_way_fee REAL DEFAULT 0,
                late_fee REAL DEFAULT 0,
                status TEXT NOT NULL
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS payments (
                transaction_id TEXT PRIMARY KEY,
                reservation_number TEXT NOT NULL REFERENCES reservations(number),
                amount REAL NOT NULL,
                date TEXT NOT NULL,
                type TEXT NOT NULL,
                successful INTEGER NOT NULL
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS maintenance_records (
                id INTEGER PRIMARY KEY,
                car_plate TEXT NOT NULL REFERENCES cars(plate),
                service_date TEXT NOT NULL,
                km_at_service INTEGER NOT NULL,
                notes TEXT
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS notifications (
                id INTEGER PRIMARY KEY,
                customer_id INTEGER NOT NULL REFERENCES users(id),
                reservation_number TEXT REFERENCES reservations(number),
                message TEXT NOT NULL,
                sent_at TEXT NOT NULL,
                delivered INTEGER NOT NULL
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS pricing_rules (
                id INTEGER PRIMARY KEY,
                type TEXT NOT NULL,
                multiplier REAL NOT NULL,
                branch_id INTEGER REFERENCES branches(id),
                start_date TEXT,
                end_date TEXT,
                min_days INTEGER
            )""");

            st.execute("""
            CREATE TABLE IF NOT EXISTS audit_log (
                id INTEGER PRIMARY KEY,
                time TEXT NOT NULL,
                user_name TEXT NOT NULL,
                action TEXT NOT NULL
            )""");
        }
    }
}

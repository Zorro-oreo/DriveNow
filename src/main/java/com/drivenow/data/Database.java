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
        }
    }
}

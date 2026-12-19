package com.drivenow.data;
import com.drivenow.model.*;
import com.drivenow.model.pricing.BranchRule;
import com.drivenow.model.pricing.DurationRule;
import com.drivenow.model.pricing.PricingRule;
import com.drivenow.model.pricing.SeasonRule;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;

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

    public void saveAll(DataStore store) {
        try {
            connection.setAutoCommit(false);          // start one transaction
            clearTables();
            saveBranches(store);
            saveCategories(store);
            saveCars(store);
            saveUsers(store);
            saveReservations(store);
            savePayments(store);
            saveMaintenance(store);
            saveNotifications(store);
            savePricingRules(store);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO audit_log (time, user_name, action) VALUES (?, ?, ?)")) {
                for (AuditEntry entry : AuditLog.getInstance().pending()) {
                    ps.setString(1, entry.time().toString());
                    ps.setString(2, entry.userName());
                    ps.setString(3, entry.action());
                    ps.executeUpdate();
                }
            }
            connection.commit();                      // all or nothing
            AuditLog.getInstance().markSaved();
        } catch (SQLException e) {
            try { connection.rollback(); } catch (SQLException ignored) { }
            throw new IllegalStateException("Saving failed: " + e.getMessage(), e);
        } finally {
            try { connection.setAutoCommit(true); } catch (SQLException ignored) { }
        }
    }

    private void clearTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (String t : new String[]{"payments", "notifications", "maintenance_records",
                    "reservations", "pricing_rules", "users", "cars", "car_categories", "branches"}) {
                st.executeUpdate("DELETE FROM " + t);
            }
        }
    }

    private void saveBranches(DataStore store) throws SQLException {
        String sql = "INSERT INTO branches (id, name, city, address) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Branch b : store.getBranches()) {
                ps.setInt(1, b.getId());
                ps.setString(2, b.getName());
                ps.setString(3, b.getCity());
                ps.setString(4, b.getAddress());
                ps.executeUpdate();
            }
        }
    }

    private void saveCategories(DataStore store) throws SQLException {
        String sql = "INSERT INTO car_categories (id, name, base_daily_rate, interval_km, interval_days, rank) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (CarCategory c : store.getCategories()) {
                ps.setInt(1, c.getId());
                ps.setString(2, c.getName());
                ps.setDouble(3, c.getBaseDailyRate());
                ps.setInt(4, c.getIntervalKm());
                ps.setInt(5, c.getIntervalDays());
                ps.setInt(6, c.getRank());
                ps.executeUpdate();
            }
        }
    }

    private void saveCars(DataStore store) throws SQLException {
        String sql = "INSERT INTO cars (plate, model, year, km, status, last_service_date, km_at_last_service, "
                + "category_id, branch_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Car c : store.getCars()) {
                ps.setString(1, c.getPlate());
                ps.setString(2, c.getModel());
                ps.setInt(3, c.getYear());
                ps.setInt(4, c.getKm());
                ps.setString(5, c.getStatus().name());
                ps.setString(6, text(c.getLastServiceDate()));
                ps.setInt(7, c.getKmAtLastService());
                ps.setInt(8, c.getCategory().getId());
                ps.setInt(9, c.getBranch().getId());
                ps.executeUpdate();
            }
        }
    }

    private void saveUsers(DataStore store) throws SQLException {
        String sql = "INSERT INTO users (id, role, name, phone, email, password_hash, salt, license_number, "
                + "outstanding_balance, employee_id, branch_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (User u : store.getUsers()) {
                ps.setInt(1, u.getId());
                ps.setString(2, u.getRole().name());
                ps.setString(3, u.getName());
                ps.setString(4, u.getPhone());
                ps.setString(5, u.getEmail());
                ps.setString(6, u.getPasswordHash());
                ps.setString(7, u.getSalt());
                if (u instanceof Customer c) {                 // customer-only columns
                    ps.setString(8, c.getLicenseNumber());
                    ps.setDouble(9, c.getOutstandingBalance());
                    ps.setString(10, null);
                    ps.setObject(11, null);
                } else if (u instanceof Staff s) {             // staff and admin columns
                    ps.setString(8, null);
                    ps.setDouble(9, 0);
                    ps.setString(10, s.getEmployeeId());
                    ps.setObject(11, s.getBranch() == null ? null : s.getBranch().getId());
                }
                ps.executeUpdate();
            }
        }
    }

    private void saveReservations(DataStore store) throws SQLException {
        String sql = "INSERT INTO reservations (number, customer_id, car_plate, pickup_branch_id, return_branch_id, "
                + "pickup_date, return_date, actual_return_time, pickup_km, return_km, total_price, one_way_fee, "
                + "late_fee, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Reservation r : store.getReservations()) {
                ps.setString(1, r.getNumber());
                ps.setInt(2, r.getCustomer().getId());
                ps.setString(3, r.getCar().getPlate());
                ps.setInt(4, r.getPickupBranch().getId());
                ps.setInt(5, r.getReturnBranch().getId());
                ps.setString(6, text(r.getPickupDate()));
                ps.setString(7, text(r.getReturnDate()));
                ps.setString(8, text(r.getActualReturnTime()));
                ps.setInt(9, r.getPickupKm());
                ps.setInt(10, r.getReturnKm());
                ps.setDouble(11, r.getTotalPrice());
                ps.setDouble(12, r.getOneWayFee());
                ps.setDouble(13, r.getLateFee());
                ps.setString(14, r.getStatus().name());
                ps.executeUpdate();
            }
        }
    }

    private void savePayments(DataStore store) throws SQLException {
        String sql = "INSERT INTO payments (transaction_id, reservation_number, amount, date, type, successful) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Payment p : store.getPayments()) {
                ps.setString(1, p.getTransactionId());
                ps.setString(2, p.getReservationNumber());
                ps.setDouble(3, p.getAmount());
                ps.setString(4, text(p.getDate()));
                ps.setString(5, p.getType().name());
                ps.setInt(6, p.isSuccessful() ? 1 : 0);
                ps.executeUpdate();
            }
        }
    }

    private void saveMaintenance(DataStore store) throws SQLException {
        String sql = "INSERT INTO maintenance_records (id, car_plate, service_date, km_at_service, notes) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (MaintenanceRecord m : store.getMaintenanceRecords()) {
                ps.setInt(1, m.getId());
                ps.setString(2, m.getCar().getPlate());
                ps.setString(3, text(m.getServiceDate()));
                ps.setInt(4, m.getKmAtService());
                ps.setString(5, m.getNotes());
                ps.executeUpdate();
            }
        }
    }

    private void saveNotifications(DataStore store) throws SQLException {
        String sql = "INSERT INTO notifications (id, customer_id, reservation_number, message, sent_at, delivered) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Notification n : store.getNotifications()) {
                ps.setInt(1, n.getId());
                ps.setInt(2, n.getCustomer().getId());
                ps.setString(3, n.getReservation() == null ? null : n.getReservation().getNumber());
                ps.setString(4, n.getMessage());
                ps.setString(5, text(n.getSentAt()));
                ps.setInt(6, n.isDelivered() ? 1 : 0);
                ps.executeUpdate();
            }
        }
    }

    private void savePricingRules(DataStore store) throws SQLException {
        String sql = "INSERT INTO pricing_rules (id, type, multiplier, branch_id, start_date, end_date, min_days) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (PricingRule rule : store.getPricingRules()) {
                ps.setInt(1, rule.getId());
                ps.setDouble(3, rule.getMultiplier());
                ps.setObject(4, null);
                ps.setString(5, null);
                ps.setString(6, null);
                ps.setObject(7, null);
                if (rule instanceof BranchRule b) {
                    ps.setString(2, "BRANCH");
                    ps.setInt(4, b.getBranch().getId());
                } else if (rule instanceof SeasonRule s) {
                    ps.setString(2, "SEASON");
                    ps.setString(5, text(s.getStartDate()));
                    ps.setString(6, text(s.getEndDate()));
                } else if (rule instanceof DurationRule d) {
                    ps.setString(2, "DURATION");
                    ps.setInt(7, d.getMinDays());
                }
                ps.executeUpdate();
            }
        }
    }

    public void loadAll(DataStore store) {
        try (Statement st = connection.createStatement()) {

            ResultSet rs = st.executeQuery("SELECT * FROM audit_log ORDER BY id");
            while (rs.next()) {
                AuditLog.getInstance().load(new AuditEntry(dateTime(rs.getString("time")),
                        rs.getString("user_name"), rs.getString("action")));
            }

            rs = st.executeQuery("SELECT * FROM branches");
            while (rs.next()) {
                store.addBranch(new Branch(rs.getInt("id"), rs.getString("name"),
                        rs.getString("city"), rs.getString("address")));
            }

            rs = st.executeQuery("SELECT * FROM car_categories");
            while (rs.next()) {
                store.addCategory(new CarCategory(rs.getInt("id"), rs.getString("name"),
                        rs.getDouble("base_daily_rate"), rs.getInt("interval_km"),
                        rs.getInt("interval_days"), rs.getInt("rank")));
            }

            rs = st.executeQuery("SELECT * FROM cars");
            while (rs.next()) {
                Branch branch = store.findBranch(rs.getInt("branch_id"));
                Car car = new Car(rs.getString("plate"), rs.getString("model"), rs.getInt("year"),
                        rs.getInt("km"), CarStatus.valueOf(rs.getString("status")),
                        date(rs.getString("last_service_date")), rs.getInt("km_at_last_service"),
                        store.findCategory(rs.getInt("category_id")), branch);
                branch.addCar(car);                       // keep the branch's car list in sync
                store.addCar(car);
            }

            rs = st.executeQuery("SELECT * FROM users");
            while (rs.next()) {
                int id = rs.getInt("id");
                String name = rs.getString("name"), phone = rs.getString("phone"), email = rs.getString("email");
                String hash = rs.getString("password_hash"), salt = rs.getString("salt");
                Branch branch = store.findBranch(rs.getInt("branch_id"));
                switch (Role.valueOf(rs.getString("role"))) {   // role column picks the subclass
                    case CUSTOMER -> store.addUser(new Customer(id, name, phone, email, hash, salt,
                            rs.getString("license_number"), rs.getDouble("outstanding_balance")));
                    case STAFF -> store.addUser(new Staff(id, name, phone, email, hash, salt,
                            rs.getString("employee_id"), branch));
                    case ADMIN -> store.addUser(new Admin(id, name, phone, email, hash, salt,
                            rs.getString("employee_id"), branch));
                }
            }

            rs = st.executeQuery("SELECT * FROM reservations");
            while (rs.next()) {
                Customer customer = (Customer) findUser(store, rs.getInt("customer_id"));
                Reservation r = new Reservation(rs.getString("number"), customer,
                        store.findCar(rs.getString("car_plate")),
                        store.findBranch(rs.getInt("pickup_branch_id")),
                        store.findBranch(rs.getInt("return_branch_id")),
                        date(rs.getString("pickup_date")), date(rs.getString("return_date")),
                        dateTime(rs.getString("actual_return_time")),
                        rs.getInt("pickup_km"), rs.getInt("return_km"),
                        rs.getDouble("total_price"), rs.getDouble("one_way_fee"), rs.getDouble("late_fee"),
                        ReservationStatus.valueOf(rs.getString("status")));
                store.addReservation(r);
            }

            rs = st.executeQuery("SELECT * FROM payments");
            while (rs.next()) {
                Payment p = new Payment(rs.getString("transaction_id"), rs.getString("reservation_number"),
                        rs.getDouble("amount"), dateTime(rs.getString("date")),
                        PaymentType.valueOf(rs.getString("type")), rs.getInt("successful") == 1);
                Reservation r = store.findReservation(p.getReservationNumber());
                if (r != null) r.addPayment(p);
                store.addPayment(p);
            }

            rs = st.executeQuery("SELECT * FROM maintenance_records");
            while (rs.next()) {
                store.addMaintenanceRecord(new MaintenanceRecord(rs.getInt("id"),
                        store.findCar(rs.getString("car_plate")), date(rs.getString("service_date")),
                        rs.getInt("km_at_service"), rs.getString("notes")));
            }

            rs = st.executeQuery("SELECT * FROM notifications");
            while (rs.next()) {
                store.addNotification(new Notification(rs.getInt("id"),
                        (Customer) findUser(store, rs.getInt("customer_id")),
                        store.findReservation(rs.getString("reservation_number")),
                        rs.getString("message"), dateTime(rs.getString("sent_at")),
                        rs.getInt("delivered") == 1));
            }

            rs = st.executeQuery("SELECT * FROM pricing_rules");
            while (rs.next()) {
                int id = rs.getInt("id");
                double m = rs.getDouble("multiplier");
                switch (rs.getString("type")) {
                    case "BRANCH" -> store.addPricingRule(new BranchRule(id, m, store.findBranch(rs.getInt("branch_id"))));
                    case "SEASON" -> store.addPricingRule(new SeasonRule(id, m,
                            date(rs.getString("start_date")), date(rs.getString("end_date"))));
                    case "DURATION" -> store.addPricingRule(new DurationRule(id, m, rs.getInt("min_days")));
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Loading failed: " + e.getMessage(), e);
        }
    }

    public boolean isEmpty() {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM branches")) {
            return rs.getInt(1) == 0;
        } catch (SQLException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private static User findUser(DataStore store, int id) {
        for (User u : store.getUsers()) {
            if (u.getId() == id) return u;
        }
        return null;
    }

    private static String text(Object value) {            // LocalDate / LocalDateTime -> "2026-12-20"
        return value == null ? null : value.toString();
    }

    private static LocalDate date(String s) {
        return s == null ? null : LocalDate.parse(s);
    }

    private static LocalDateTime dateTime(String s) {
        return s == null ? null : LocalDateTime.parse(s);
    }
}

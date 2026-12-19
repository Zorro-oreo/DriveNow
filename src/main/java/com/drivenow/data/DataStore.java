package com.drivenow.data;
import com.drivenow.model.*;
import com.drivenow.model.pricing.PricingRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DataStore {
    private static DataStore instance;

    private final List<Branch> branches = new ArrayList<>();
    private final List<CarCategory> categories = new ArrayList<>();
    private final List<Car> cars = new ArrayList<>();
    private final List<User> users = new ArrayList<>();
    private final List<Reservation> reservations = new ArrayList<>();
    private final List<Payment> payments = new ArrayList<>();
    private final List<MaintenanceRecord> maintenanceRecords = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();
    private final List<PricingRule> pricingRules = new ArrayList<>();

    private Database database;

    private DataStore() { }

    public static DataStore getInstance() {
        if (instance == null) {
            instance = new DataStore();
        }
        return instance;
    }

    public void setDatabase(Database database) {
        this.database = database;
    }

    public void save() {
        if (database != null) {
            database.saveAll(this);
        }
    }

    public List<Branch> getBranches() { return Collections.unmodifiableList(branches); }
    public List<CarCategory> getCategories() { return Collections.unmodifiableList(categories); }
    public List<Car> getCars() { return Collections.unmodifiableList(cars); }
    public List<User> getUsers() { return Collections.unmodifiableList(users); }
    public List<Reservation> getReservations() { return Collections.unmodifiableList(reservations); }
    public List<Payment> getPayments() { return Collections.unmodifiableList(payments); }
    public List<MaintenanceRecord> getMaintenanceRecords() { return Collections.unmodifiableList(maintenanceRecords); }
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }
    public List<PricingRule> getPricingRules() { return Collections.unmodifiableList(pricingRules); }

    public void addBranch(Branch b) { branches.add(b); }
    public void addCategory(CarCategory c) { categories.add(c); }
    public void addCar(Car c) { cars.add(c); }
    public void addUser(User u) { users.add(u); }
    public void addReservation(Reservation r) { reservations.add(r); }
    public void addPayment(Payment p) { payments.add(p); }
    public void addMaintenanceRecord(MaintenanceRecord m) { maintenanceRecords.add(m); }
    public void addNotification(Notification n) { notifications.add(n); }
    public void addPricingRule(PricingRule r) { pricingRules.add(r); }

    public User findUserByEmail(String email) {
        for (User u : users) {
            if (u.getEmail().equalsIgnoreCase(email)) {
                return u;
            }
        }
        return null;
    }

    public Branch findBranch(int id) {
        for (Branch b : branches) {
            if (b.getId() == id) return b;
        }
        return null;
    }

    public CarCategory findCategory(int id) {
        for (CarCategory c : categories) {
            if (c.getId() == id) return c;
        }
        return null;
    }

    public Car findCar(String plate) {
        for (Car c : cars) {
            if (c.getPlate().equals(plate)) return c;
        }
        return null;
    }

    public Reservation findReservation(String number) {
        for (Reservation r : reservations) {
            if (r.getNumber().equals(number)) return r;
        }
        return null;
    }

    public int nextUserId() {
        int max = 0;
        for (User u : users) {
            max = Math.max(max, u.getId());
        }
        return max + 1;
    }

    // ---------- remove (admin) ----------

    public void removeBranch(Branch b) { branches.remove(b); }
    public void removeCar(Car c) { cars.remove(c); }
    public void removeUser(User u) { users.remove(u); }
    public void removePricingRule(PricingRule r) { pricingRules.remove(r); }

    // ---------- next free ids ----------

    public int nextBranchId() {
        int max = 0;
        for (Branch b : branches) max = Math.max(max, b.getId());
        return max + 1;
    }

    public int nextRuleId() {
        int max = 0;
        for (PricingRule r : pricingRules) max = Math.max(max, r.getId());
        return max + 1;
    }
}

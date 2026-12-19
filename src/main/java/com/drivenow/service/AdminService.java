package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.model.*;
import com.drivenow.model.pricing.BranchRule;
import com.drivenow.model.pricing.DurationRule;
import com.drivenow.model.pricing.PricingRule;
import com.drivenow.model.pricing.SeasonRule;
import com.drivenow.util.PasswordHasher;
import com.drivenow.util.Validator;

import java.time.LocalDate;

/** UC-16 to UC-20: everything the admin can change about the system's setup. */
public class AdminService {

    private final DataStore store;
    private final AuditLog audit = AuditLog.getInstance();

    public AdminService(DataStore store) {
        this.store = store;
    }

    // ---------- branches (UC-19, NFR-08) ----------

    public Branch addBranch(Admin admin, String name, String city, String address) {
        requireText(name, "Branch name");
        requireText(city, "City");
        for (Branch b : store.getBranches()) {
            if (b.getName().equalsIgnoreCase(name.trim())) {
                throw new IllegalArgumentException("A branch called " + name.trim() + " already exists.");
            }
        }
        Branch branch = new Branch(store.nextBranchId(), name.trim(), city.trim(), trimOrNull(address));
        store.addBranch(branch);
        done(admin, "Added branch " + branch.getName());
        return branch;
    }

    public void updateBranch(Admin admin, Branch branch, String name, String city, String address) {
        require(branch, "branch");
        requireText(name, "Branch name");
        requireText(city, "City");
        branch.setName(name.trim());
        branch.setCity(city.trim());
        branch.setAddress(trimOrNull(address));
        done(admin, "Updated branch " + branch.getName());
    }

    public void removeBranch(Admin admin, Branch branch) {
        require(branch, "branch");
        if (!branch.getCars().isEmpty()) {
            throw new IllegalStateException("Move or remove the branch's " + branch.getCars().size() + " car(s) first.");
        }
        for (User u : store.getUsers()) {
            if (u instanceof Staff s && s.getBranch() == branch) {
                throw new IllegalStateException(s.getName() + " still works at this branch.");
            }
        }
        for (Reservation r : store.getReservations()) {
            if (r.getPickupBranch() == branch || r.getReturnBranch() == branch) {
                throw new IllegalStateException("Reservation " + r.getNumber() + " uses this branch.");
            }
        }
        for (PricingRule rule : store.getPricingRules()) {
            if (rule instanceof BranchRule br && br.getBranch() == branch) {
                throw new IllegalStateException("Remove the pricing rule for this branch first.");
            }
        }
        store.removeBranch(branch);
        done(admin, "Removed branch " + branch.getName());
    }

    // ---------- cars (UC-18) ----------

    public Car addCar(Admin admin, String plate, String model, int year, int km,
                      CarCategory category, Branch branch) {
        requireText(plate, "Plate");
        requireText(model, "Model");
        require(category, "category");
        require(branch, "branch");
        if (store.findCar(plate.trim().toUpperCase()) != null) {
            throw new IllegalArgumentException("A car with plate " + plate.trim().toUpperCase() + " already exists.");
        }
        if (year < 1990 || year > LocalDate.now().getYear() + 1) {
            throw new IllegalArgumentException("Enter a realistic model year.");
        }
        if (km < 0) {
            throw new IllegalArgumentException("Mileage cannot be negative.");
        }
        // a new car starts as freshly serviced at its current mileage
        Car car = new Car(plate.trim().toUpperCase(), model.trim(), year, km, CarStatus.AVAILABLE,
                LocalDate.now(), km, category, branch);
        branch.addCar(car);
        store.addCar(car);
        done(admin, "Added car " + car.getPlate() + " at " + branch.getName());
        return car;
    }

    /** Edit a car; a different branch moves it there (FR-14's transfer, done by the admin). */
    public void updateCar(Admin admin, Car car, String model, int year, CarCategory category, Branch branch) {
        require(car, "car");
        requireText(model, "Model");
        require(category, "category");
        require(branch, "branch");
        if (year < 1990 || year > LocalDate.now().getYear() + 1) {
            throw new IllegalArgumentException("Enter a realistic model year.");
        }
        if (branch != car.getBranch() && car.getStatus() == CarStatus.RENTED) {
            throw new IllegalStateException(car.getPlate() + " is rented out; it moves branch when it is returned.");
        }
        car.setModel(model.trim());
        car.setYear(year);
        car.setCategory(category);
        if (branch != car.getBranch()) {
            car.transferTo(branch);
        }
        done(admin, "Updated car " + car.getPlate());
    }

    public void removeCar(Admin admin, Car car) {
        require(car, "car");
        if (car.getStatus() == CarStatus.RENTED) {
            throw new IllegalStateException(car.getPlate() + " is rented out right now.");
        }
        if (!car.getReservations().isEmpty()) {
            throw new IllegalStateException(car.getPlate() + " has reservation history and cannot be deleted.");
        }
        car.getBranch().removeCar(car);
        store.removeCar(car);
        done(admin, "Removed car " + car.getPlate());
    }

    // ---------- staff accounts (UC-20) ----------

    public Staff addStaff(Admin admin, String name, String phone, String email, String password,
                          String employeeId, Branch branch) {
        requireText(name, "Name");
        requireText(email, "Email");
        requireText(employeeId, "Employee id");
        require(branch, "branch");
        if (!Validator.isValidPhone(phone)) {
            throw new IllegalArgumentException("Phone must be 11 digits starting with 01.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters.");
        }
        if (store.findUserByEmail(email.trim()) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        String salt = PasswordHasher.newSalt();
        Staff staff = new Staff(store.nextUserId(), name.trim(), phone.trim(), email.trim(),
                PasswordHasher.hash(password, salt), salt, employeeId.trim(), branch);
        store.addUser(staff);
        done(admin, "Added staff account " + staff.getEmail());
        return staff;
    }

    public void updateStaff(Admin admin, Staff staff, String name, String phone, String email, Branch branch) {
        require(staff, "staff member");
        require(branch, "branch");
        User other = store.findUserByEmail(email == null ? "" : email.trim());
        if (other != null && other != staff) {
            throw new IllegalArgumentException("Another account already uses this email.");
        }
        staff.updateProfile(name, phone, email);
        staff.setBranch(branch);
        done(admin, "Updated staff account " + staff.getEmail());
    }

    public void removeStaff(Admin admin, Staff staff) {
        require(staff, "staff member");
        if (staff == admin) {
            throw new IllegalStateException("You cannot remove your own account.");
        }
        if (staff instanceof Admin) {
            throw new IllegalStateException("Admin accounts cannot be removed here.");
        }
        store.removeUser(staff);
        done(admin, "Removed staff account " + staff.getEmail());
    }

    // ---------- categories: base rate and service interval (UC-16, UC-17) ----------

    public void updateCategory(Admin admin, CarCategory category, double dailyRate, int intervalKm, int intervalDays) {
        require(category, "category");
        if (dailyRate <= 0) throw new IllegalArgumentException("Daily rate must be above 0.");
        if (intervalKm <= 0 || intervalDays <= 0) {
            throw new IllegalArgumentException("Service intervals must be above 0.");
        }
        category.setBaseDailyRate(dailyRate);
        category.setIntervalKm(intervalKm);
        category.setIntervalDays(intervalDays);
        done(admin, "Set " + category.getName() + " to " + dailyRate + " EGP/day, service every "
                + intervalKm + " km or " + intervalDays + " days");
    }

    // ---------- pricing rules (UC-16, FR-17) ----------

    public PricingRule addBranchRule(Admin admin, Branch branch, double multiplier) {
        require(branch, "branch");
        return addRule(admin, new BranchRule(store.nextRuleId(), checkMultiplier(multiplier), branch));
    }

    public PricingRule addSeasonRule(Admin admin, LocalDate from, LocalDate to, double multiplier) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new IllegalArgumentException("Choose a valid season start and end.");
        }
        return addRule(admin, new SeasonRule(store.nextRuleId(), checkMultiplier(multiplier), from, to));
    }

    public PricingRule addDurationRule(Admin admin, int minDays, double multiplier) {
        if (minDays < 1) throw new IllegalArgumentException("Minimum days must be at least 1.");
        return addRule(admin, new DurationRule(store.nextRuleId(), checkMultiplier(multiplier), minDays));
    }

    public void removeRule(Admin admin, PricingRule rule) {
        require(rule, "pricing rule");
        store.removePricingRule(rule);
        done(admin, "Removed " + rule.describe());
    }

    // ---------- helpers ----------

    private PricingRule addRule(Admin admin, PricingRule rule) {
        store.addPricingRule(rule);
        done(admin, "Added " + rule.describe());
        return rule;
    }

    private static double checkMultiplier(double m) {
        if (m <= 0 || m > 5) throw new IllegalArgumentException("Multiplier must be between 0 and 5, e.g. 1.15 or 0.90.");
        return m;
    }

    /** NFR-09: log every change, then persist it. */
    private void done(Admin admin, String action) {
        audit.log(admin, action);
        store.save();
    }

    private static void require(Object value, String what) {
        if (value == null) throw new IllegalArgumentException("Choose a " + what + " first.");
    }

    private static void requireText(String value, String what) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(what + " is required.");
    }

    private static String trimOrNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

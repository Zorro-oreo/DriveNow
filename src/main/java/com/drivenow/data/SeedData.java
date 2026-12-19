package com.drivenow.data;
import com.drivenow.model.*;
import com.drivenow.model.pricing.BranchRule;
import com.drivenow.model.pricing.DurationRule;
import com.drivenow.model.pricing.SeasonRule;
import com.drivenow.util.PasswordHasher;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class SeedData {

    public static final String DEMO_PASSWORD = "Demo1234";

    private SeedData() { }

    public static void load(DataStore store) {

        // ----- branches -----
        Branch cairo   = new Branch(1, "New Cairo", "Cairo", "90th Street, Fifth Settlement");
        Branch zayed   = new Branch(2, "Sheikh Zayed", "Giza", "Arkan Plaza");
        Branch alex    = new Branch(3, "Alexandria", "Alexandria", "Corniche, Smouha");
        Branch capital = new Branch(4, "New Administrative Capital", "Cairo", "Government District");
        Branch hurghada = new Branch(5, "Hurghada", "Red Sea", "Sheraton Road");
        for (Branch b : new Branch[]{cairo, zayed, alex, capital, hurghada}) {
            store.addBranch(b);
        }

        // ----- categories: id, name, daily rate, service km, service days, rank -----
        CarCategory economy = new CarCategory(1, "Economy", 900, 10000, 180, 1);
        CarCategory sedan   = new CarCategory(2, "Sedan", 1400, 10000, 180, 2);
        CarCategory suv     = new CarCategory(3, "SUV", 2200, 8000, 150, 3);
        CarCategory luxury  = new CarCategory(4, "Luxury", 4000, 8000, 120, 4);
        for (CarCategory c : new CarCategory[]{economy, sedan, suv, luxury}) {
            store.addCategory(c);
        }

        // ----- cars: 3 per branch -----
        LocalDate serviced = LocalDate.now().minusDays(30);
        addCar(store, "ABC-1001", "Hyundai Accent", 2023, 12000, serviced, 11000, economy, cairo);
        addCar(store, "ABC-1002", "Toyota Corolla", 2024, 19100, serviced, 9000,  sedan, cairo); // 10,100 km since service: due at the next check (demo)
        addCar(store, "ABC-1003", "Kia Sportage", 2023, 20000, serviced, 19000, suv, cairo);
        addCar(store, "ZAY-2001", "Nissan Sunny", 2022, 30000, serviced, 29500, economy, zayed);
        addCar(store, "ZAY-2002", "Toyota Corolla", 2023, 15000, serviced, 14000, sedan, zayed);
        addCar(store, "ZAY-2003", "Mercedes C200", 2024, 8000, serviced, 7500, luxury, zayed);
        addCar(store, "ALX-3001", "Hyundai Elantra", 2023, 22000, serviced, 21000, sedan, alex);
        addCar(store, "ALX-3002", "Chevrolet Optra", 2022, 40000, serviced, 39000, economy, alex);
        addCar(store, "ALX-3003", "Nissan X-Trail", 2024, 10000, serviced, 9500, suv, alex);
        addCar(store, "CAP-4001", "BMW 320i", 2024, 6000, serviced, 5800, luxury, capital);
        addCar(store, "CAP-4002", "Kia Cerato", 2023, 16000, serviced, 15500, sedan, capital);
        addCar(store, "CAP-4003", "Toyota RAV4", 2023, 14000, serviced, 13000, suv, capital);
        addCar(store, "HRG-5001", "Jeep Wrangler", 2023, 25000, serviced, 24000, suv, hurghada);
        addCar(store, "HRG-5002", "Hyundai Tucson", 2024, 9000, serviced, 8500, suv, hurghada);
        addCar(store, "HRG-5003", "Renault Logan", 2022, 35000, serviced, 34500, economy, hurghada);

        // ----- users (all use the demo password, each with its own salt) -----
        Customer sara = customer(1, "Sara Ahmed", "01011111111", "sara@drivenow.com", "DL-100200");
        Customer omar = customer(2, "Omar Khaled", "01022222222", "omar@drivenow.com", "DL-100300");
        Customer mona = customer(3, "Mona Hassan", "01033333333", "mona@drivenow.com", "DL-100400");
        Staff ali   = staff(4, "Ali Mahmoud", "01044444444", "ali@drivenow.com", "EMP-01", cairo);
        Staff nour  = staff(5, "Nour Samir", "01055555555", "nour@drivenow.com", "EMP-02", hurghada);
        Staff karim = staff(6, "Karim Adel", "01066666666", "karim@drivenow.com", "EMP-03", alex);
        String salt = PasswordHasher.newSalt();
        Admin admin = new Admin(7, "Admin", "01077777777", "admin@drivenow.com",
                PasswordHasher.hash(DEMO_PASSWORD, salt), salt, "EMP-00", cairo);
        for (User u : new User[]{sara, omar, mona, ali, nour, karim, admin}) {
            store.addUser(u);
        }

        // ----- pricing rules -----
        store.addPricingRule(new BranchRule(1, 1.15, hurghada));
        store.addPricingRule(new BranchRule(2, 1.10, capital));
        int year = LocalDate.now().getYear();
        store.addPricingRule(new SeasonRule(3, 1.25, LocalDate.of(year, 6, 15), LocalDate.of(year, 9, 15)));
        store.addPricingRule(new SeasonRule(4, 1.20, LocalDate.of(year, 12, 20), LocalDate.of(year + 1, 1, 5)));
        store.addPricingRule(new DurationRule(5, 0.90, 7));
        store.addPricingRule(new DurationRule(6, 0.75, 30));

        // ----- one future booking on the overdue Corolla: "Run service check now" flags it and texts Omar -----
        Car corolla = store.findCar("ABC-1002");
        LocalDate from = LocalDate.now().plusDays(5);
        Reservation booking = new Reservation("RES-1001", omar, corolla, cairo, cairo,
                from, from.plusDays(3), null, 0, 0, 4200, 0, 0, ReservationStatus.CONFIRMED);
        store.addReservation(booking);
        Payment paid = new Payment("TXN-SEED-1001", "RES-1001", 4200,
                LocalDateTime.now().minusDays(1), PaymentType.CHARGE, true);
        booking.addPayment(paid);
        store.addPayment(paid);
    }

    private static void addCar(DataStore store, String plate, String model, int year, int km,
                               LocalDate lastService, int kmAtService, CarCategory category, Branch branch) {
        Car car = new Car(plate, model, year, km, CarStatus.AVAILABLE, lastService, kmAtService, category, branch);
        branch.addCar(car);
        store.addCar(car);
    }

    private static Customer customer(int id, String name, String phone, String email, String license) {
        String salt = PasswordHasher.newSalt();
        return new Customer(id, name, phone, email, PasswordHasher.hash(DEMO_PASSWORD, salt), salt, license);
    }

    private static Staff staff(int id, String name, String phone, String email, String employeeId, Branch branch) {
        String salt = PasswordHasher.newSalt();
        return new Staff(id, name, phone, email, PasswordHasher.hash(DEMO_PASSWORD, salt), salt, employeeId, branch);
    }
}

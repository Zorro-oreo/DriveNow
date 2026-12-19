package com.drivenow;

import com.drivenow.data.DataStore;
import com.drivenow.gateway.PaymentGateway;
import com.drivenow.gateway.SandboxPaymentGateway;
import com.drivenow.gateway.SimulatedSmsService;
import com.drivenow.service.*;

import java.util.concurrent.Executor;

public final class AppContext {
    private static AppContext instance;

    private final DataStore store;
    private final PaymentGateway gateway;
    private final SimulatedSmsService sms;
    private final PricingService pricing;
    private final ReservationService reservations;
    private final MaintenanceScheduler scheduler;
    private final RentalService rentals;
    private final AuthService auth;
    private final AdminService admin;

    private AppContext(DataStore store, Executor dispatcher) {
        this.store = store;
        this.gateway = new SandboxPaymentGateway();
        this.sms = new SimulatedSmsService();
        this.pricing = new PricingService(store);
        this.reservations = new ReservationService(store, pricing, gateway, sms);
        this.scheduler = new MaintenanceScheduler(store, reservations, sms, dispatcher);
        this.rentals = new RentalService(store, pricing, gateway, reservations, scheduler);
        this.auth = new AuthService(store);
        this.admin = new AdminService(store);
    }

    public static AppContext init(DataStore store, Executor dispatcher) {
        instance = new AppContext(store, dispatcher);
        return instance;
    }

    public static AppContext get() { return instance; }

    public DataStore getStore() { return store; }
    public SimulatedSmsService getSms() { return sms; }
    public PricingService getPricing() { return pricing; }
    public ReservationService getReservations() { return reservations; }
    public MaintenanceScheduler getScheduler() { return scheduler; }
    public RentalService getRentals() { return rentals; }
    public AuthService getAuth() { return auth; }
    public AdminService getAdmin() { return admin; }
}

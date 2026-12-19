package com.drivenow;

import com.drivenow.data.DataStore;
import com.drivenow.data.Database;
import com.drivenow.gateway.SandboxPaymentGateway;
import com.drivenow.gateway.SimulatedSmsService;
import com.drivenow.service.MaintenanceScheduler;
import com.drivenow.service.PricingService;
import com.drivenow.service.ReservationService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import com.drivenow.data.SeedData;
import java.io.IOException;

public class MainApp extends Application {
    private MaintenanceScheduler scheduler;

    @Override
    public void start(Stage stage) throws IOException {
        DataStore store = DataStore.getInstance();
        Database database = new Database();
        database.connect();
        if (database.isEmpty()) {          // first run: fill and save the demo data
            store.setDatabase(database);
            SeedData.load(store);
            store.save();
        } else {                           // later runs: read what's saved
            database.loadAll(store);
            store.setDatabase(database);
        }
        var sms = new SimulatedSmsService();
        var reservations = new ReservationService(store, new PricingService(store), new SandboxPaymentGateway(), sms);
        scheduler = new MaintenanceScheduler(store, reservations, sms, Platform::runLater);

        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("ui/login-view.fxml"));
        Scene scene = new Scene(loader.load(), 900, 600);
        scene.getStylesheets().add(MainApp.class.getResource("ui/styles.css").toExternalForm());

        stage.setTitle("DriveNow");
        stage.setScene(scene);
        stage.show();
        scheduler.start();

    }

    @Override
    public void stop() {
        if (scheduler != null) scheduler.close();
    }

}

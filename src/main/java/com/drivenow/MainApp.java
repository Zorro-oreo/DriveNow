package com.drivenow;

import com.drivenow.data.DataStore;
import com.drivenow.data.Database;
import com.drivenow.data.SeedData;
import com.drivenow.ui.SceneManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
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

        AppContext context = AppContext.init(store, Platform::runLater);

        SceneManager.init(stage);
        SceneManager.show("login-view.fxml");
        stage.setTitle("DriveNow");
        stage.show();

        context.getScheduler().start();
    }

    @Override
    public void stop() {
        if (AppContext.get() != null) {
            AppContext.get().getScheduler().close();
        }
    }
}

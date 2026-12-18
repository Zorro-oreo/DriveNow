package com.drivenow;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        // TODO: create DataStore, gateways and services here, then share them with the controllers

        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("ui/login-view.fxml"));
        Scene scene = new Scene(loader.load(), 900, 600);
        scene.getStylesheets().add(MainApp.class.getResource("ui/styles.css").toExternalForm());

        stage.setTitle("DriveNow");
        stage.setScene(scene);
        stage.show();
    }

}

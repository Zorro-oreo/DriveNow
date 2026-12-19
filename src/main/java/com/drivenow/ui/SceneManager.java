package com.drivenow.ui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class SceneManager {

    private static Stage stage;

    private SceneManager() { }

    public static void init(Stage mainStage) {
        stage = mainStage;
    }

    /** Replace what the main window shows, e.g. show("customer-view.fxml"). */
    public static void show(String fxml) {
        Parent root = load(fxml);
        if (stage.getScene() == null) {
            Scene scene = new Scene(root, 1100, 700);
            scene.getStylesheets().add(SceneManager.class.getResource("styles.css").toExternalForm());
            stage.setScene(scene);
        } else {
            stage.getScene().setRoot(root);   // keeps the window size and the stylesheet
        }
    }

    /** Open a separate window, used for the SMS inbox. */
    public static void openWindow(String fxml, String title) {
        Scene scene = new Scene(load(fxml), 420, 600);
        scene.getStylesheets().add(SceneManager.class.getResource("styles.css").toExternalForm());
        Stage window = new Stage();
        window.setTitle(title);
        window.setScene(scene);
        window.show();
    }

    private static Parent load(String fxml) {
        try {
            return FXMLLoader.load(SceneManager.class.getResource(fxml));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + fxml + ": " + e.getMessage(), e);
        }
    }
}
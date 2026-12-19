package com.drivenow.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import com.drivenow.AppContext;
import com.drivenow.model.User;

public class LoginController {

    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    private void onLogin() {
        try {
            User user = AppContext.get().getAuth().login(emailField.getText(), passwordField.getText());
            switch (user.getRole()) {
                case CUSTOMER -> SceneManager.show("customer-view.fxml");
                case STAFF    -> SceneManager.show("staff-view.fxml");
                case ADMIN    -> SceneManager.show("admin-view.fxml");
            }
        } catch (IllegalArgumentException e) {
            errorLabel.setText(e.getMessage());
        }
    }

}

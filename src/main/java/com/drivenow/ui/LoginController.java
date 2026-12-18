package com.drivenow.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {

    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    private void onLogin() {
        // TODO: call AuthService.login(...) and open the window for the user's role
        errorLabel.setText("Login is not connected yet.");
    }
}

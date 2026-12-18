module com.drivenow {
    requires javafx.controls;
    requires javafx.fxml;

    // FXMLLoader needs reflective access to the controllers
    opens com.drivenow.ui to javafx.fxml;
    // Uncomment once the first model class exists (TableView reads model getters by reflection):
    // opens com.drivenow.model to javafx.base;

    exports com.drivenow;
}

module com.drivenow {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    // FXMLLoader needs reflective access to the controllers
    opens com.drivenow.ui to javafx.fxml;
    // TableView reads model getters by reflection:
    opens com.drivenow.model to javafx.base;
    opens com.drivenow.model.pricing to javafx.base;

    exports com.drivenow;
}

module com.drivenow {

    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    opens com.drivenow.ui to javafx.fxml;

    opens com.drivenow.model to javafx.base;
    opens com.drivenow.data to javafx.base;
    opens com.drivenow.model.pricing to javafx.base;

    exports com.drivenow;

}

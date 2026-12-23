module com.elementalchess.app {
    requires com.elementalchess.engine;
    requires javafx.controls;
    requires javafx.fxml;
    requires java.prefs;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    exports com.elementalchess.app to javafx.graphics;
    opens com.elementalchess.app to javafx.fxml;
    opens com.elementalchess.app.controller to javafx.fxml;
    opens com.elementalchess.app.view to javafx.fxml;
}

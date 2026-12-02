module hu.otilsoft.moco {
    requires java.desktop;
    requires javafx.controls;
    requires javafx.fxml;
    requires kotlin.stdlib;
    requires kotlinx.serialization.core;
    requires kotlinx.serialization.json;

    opens hu.otilsoft.moco to javafx.graphics;
    opens hu.otilsoft.moco.view to javafx.fxml;
}

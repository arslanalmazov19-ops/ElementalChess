package com.elementalchess.app;

import com.elementalchess.engine.api.GameEngine;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModulePathTest {
    @Test
    void namedModulesKeepTheEngineIndependentAndResolveTheSqliteDriver() throws Exception {
        Module app = Launcher.class.getModule();
        Module engine = GameEngine.class.getModule();
        Module fxml = ModuleLayer.boot().findModule("javafx.fxml").orElseThrow();

        assertEquals("com.elementalchess.app", app.getName());
        assertEquals("com.elementalchess.engine", engine.getName());
        assertEquals(Set.of("java.base"), engine.getDescriptor().requires().stream()
                .map(requirement -> requirement.name()).collect(Collectors.toSet()));
        assertTrue(engine.isExported("com.elementalchess.engine.api", app));
        assertTrue(engine.isExported("com.elementalchess.engine.model", app));
        assertFalse(engine.isExported("com.elementalchess.engine.rules", app));
        assertTrue(app.isOpen("com.elementalchess.app", fxml));
        assertTrue(app.isOpen("com.elementalchess.app.controller", fxml));
        assertTrue(app.isOpen("com.elementalchess.app.view", fxml));
        assertFalse(app.isOpen("com.elementalchess.app.db", fxml));

        var driver = DriverManager.getDriver("jdbc:sqlite::memory:");
        assertEquals("org.xerial.sqlitejdbc", driver.getClass().getModule().getName());
        try (var connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             var query = connection.prepareStatement("SELECT ?")) {
            query.setString(1, "module-path");
            try (var result = query.executeQuery()) {
                assertTrue(result.next());
                assertEquals("module-path", result.getString(1));
            }
        }
    }
}

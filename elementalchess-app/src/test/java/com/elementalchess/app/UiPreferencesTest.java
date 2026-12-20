package com.elementalchess.app;

import com.elementalchess.app.view.VisualAssets.Theme;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UiPreferencesTest {
    @Test
    void persistsTheAppliedProfileAndHandlesInvalidValues() throws Exception {
        var node = Preferences.userNodeForPackage(UiPreferencesTest.class).node("test-" + UUID.randomUUID());
        try {
            assertEquals(UiPreferences.DEFAULT, UiPreferences.load(node));
            var applied = new UiPreferences(Language.EN, false, Theme.FROZEN_WASTELAND);
            applied.save(node);
            assertEquals(applied, UiPreferences.load(Preferences.userRoot().node(node.absolutePath())));
            node.put("language", "invalid");
            node.put("theme", "unknown");
            node.put("legal-move-dots", "bad");
            assertEquals(UiPreferences.DEFAULT, UiPreferences.load(node));
        } finally {
            node.removeNode();
        }
    }
}

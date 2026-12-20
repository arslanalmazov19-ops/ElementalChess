package com.elementalchess.app;

import com.elementalchess.app.view.VisualAssets.Theme;
import java.util.Arrays;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

record UiPreferences(Language language, boolean dots, Theme theme) {
    static final UiPreferences DEFAULT = new UiPreferences(Language.RU, true, Theme.ENCHANTED_MARBLE);

    static UiPreferences load(Preferences store) {
        String savedLanguage = store.get("language", "RU");
        String savedTheme = store.get("theme", "");
        return new UiPreferences("EN".equals(savedLanguage) ? Language.EN : Language.RU,
                store.getBoolean("legal-move-dots", true),
                Arrays.stream(Theme.values()).filter(theme -> theme.id().equals(savedTheme)).findFirst()
                        .orElse(DEFAULT.theme()));
    }

    void save(Preferences store) throws BackingStoreException {
        store.put("language", language.name());
        store.putBoolean("legal-move-dots", dots);
        store.put("theme", theme.id());
        store.flush();
    }
}

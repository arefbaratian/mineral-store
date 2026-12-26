
package com.aref.mineral_store.product.translation;

import com.aref.mineral_store.common.exception.UnsupportedLanguageException;
import java.util.Locale;
import java.util.Set;

public final class ProductLanguage {

    public static final String DEFAULT_LANGUAGE = "fa";

    private static final Set<String> SUPPORTED_LANGUAGES =
            Set.of("fa", "en");

    private ProductLanguage() {
        // Utility class; No need for instances.
    }

    public static String normalize(String languageCode) {

        if (languageCode == null || languageCode.isBlank()) {
            return DEFAULT_LANGUAGE;
        }

        String normalized = languageCode
                .trim()
                .toLowerCase(Locale.ROOT);

        if (!SUPPORTED_LANGUAGES.contains(normalized)) {
            throw new UnsupportedLanguageException(
                    "Unsupported language code: " + languageCode
            );
        }

        return normalized;
    }
}

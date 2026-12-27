/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * The texts of the UI bundles of CEN for the unit tests of the web package, without a Spring context.
 */
public final class WebTestTexts {
    private WebTestTexts() {
    }

    /**
     * @param supported the supported languages; the first is the default.
     * @return the texts.
     */
    public static MessageLocalizer texts(final List<Locale> supported) {
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/messages");
        messages.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messages.setFallbackToSystemLocale(false);
        TorgI18nProperties properties = new TorgI18nProperties();
        properties.setSupportedLocales(supported);
        properties.setDefaultLocale(supported.getFirst());
        return new MessageLocalizer(messages, properties);
    }

    /**
     * @return the texts with the four languages of the platform.
     */
    public static MessageLocalizer texts() {
        return texts(new TorgI18nProperties().getSupportedLocales());
    }
}

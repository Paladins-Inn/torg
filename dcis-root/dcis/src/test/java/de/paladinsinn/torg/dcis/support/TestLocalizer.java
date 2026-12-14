/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.springframework.context.support.ResourceBundleMessageSource;

/** A {@link MessageLocalizer} on the real DCIS bundles, for unit tests. */
public final class TestLocalizer {
    private TestLocalizer() {
        // utility class
    }

    /** @return a localizer reading {@code i18n/messages} and {@code i18n/catalog}; the locale is the thread's one. */
    public static MessageLocalizer create() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasenames("i18n/messages", "i18n/catalog");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        return new MessageLocalizer(source, new TorgI18nProperties());
    }
}

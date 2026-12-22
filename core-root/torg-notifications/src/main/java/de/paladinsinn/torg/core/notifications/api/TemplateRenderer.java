/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Locale;

/** Driven port of the templating: renders a message template for one output format (ADR-055). */
public interface TemplateRenderer {
    /**
     * @param templateId the id of the message template
     * @param locale     the locale of the recipient
     * @param model      the typed parameter of the template
     * @param format     the output format of the delivery channel
     * @param sender     the sender profile of the tenant, for the branding
     * @return the rendered notification
     * @throws IllegalArgumentException if the template is unknown or does not render
     */
    RenderedNotification render(String templateId, Locale locale, TemplateModel model, OutputFormat format,
                                SenderProfile sender);
}

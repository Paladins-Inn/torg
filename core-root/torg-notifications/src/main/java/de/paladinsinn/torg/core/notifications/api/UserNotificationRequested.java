/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Objects;
import java.util.UUID;

/**
 * The request to notify one user, published as a Spring event (ADR-055). The business code decides who gets which
 * notification; it names the user only by the id of the user profile. The central listener of
 * {@code torg-notifications} decides how: it asks the {@link UserContactResolver} of the application for the
 * destinations of the profile in the order of its preferred notification channel and requests the delivery.
 *
 * @param profileId  the id of the user profile of the recipient
 * @param tenant     the tenant, which selects the sender profile
 * @param templateId the id of the template
 * @param model      the model of the template
 * @param reference  what the notification is about, for the log only, for example {@code arbitration:} and the id; it MUST
 *                   NOT contain personal data; may be {@code null}
 */
public record UserNotificationRequested(UUID profileId, String tenant, String templateId, TemplateModel model,
                                        String reference) {
    public UserNotificationRequested {
        Objects.requireNonNull(profileId, "profileId");
        tenant = Texts.requireText(tenant, "tenant");
        templateId = Texts.requireText(templateId, "templateId");
        Objects.requireNonNull(model, "model");
    }
}

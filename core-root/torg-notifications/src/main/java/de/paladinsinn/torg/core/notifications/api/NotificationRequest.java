/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A notification to deliver (ADR-055).
 *
 * @param id         the id of the notification; logs and events name it
 * @param tenant     the tenant, such as a faction slug of the DCIS or the system name of the Torg Codex; it selects
 *                   the {@link SenderProfile}
 * @param templateId the id of the message template
 * @param model      the typed parameter of the message template
 * @param recipient  the recipient with locale, destinations, and delivery policy
 * @param options    optional extensions of the delivery channels; a delivery channel ignores the others
 */
public record NotificationRequest(UUID id, String tenant, String templateId, TemplateModel model, Recipient recipient,
                                  List<ChannelOptions> options) {
    public NotificationRequest {
        Objects.requireNonNull(id, "id");
        tenant = Texts.requireText(tenant, "tenant");
        templateId = Texts.requireText(templateId, "templateId");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(recipient, "recipient");
        options = options == null ? List.of() : List.copyOf(options);
    }

    /** @return a request with a new random id */
    public static NotificationRequest of(String tenant, String templateId, TemplateModel model, Recipient recipient,
                                         ChannelOptions... options) {
        return new NotificationRequest(UUID.randomUUID(), tenant, templateId, model, recipient, List.of(options));
    }

    /** @return the options of the given type, if the producer set them */
    public <T extends ChannelOptions> Optional<T> option(Class<T> type) {
        return options.stream().filter(type::isInstance).map(type::cast).findFirst();
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.time.Duration;
import java.util.Objects;

/**
 * A temporary failure; the service tries again.
 *
 * @param notBefore  the minimum wait before the next attempt, for example a Discord {@code retry_after}
 * @param reasonCode a bounded code without personal data, such as {@code smtp-4xx}
 */
public record RetryLater(Duration notBefore, String reasonCode) implements DeliveryResult {
    public RetryLater {
        Objects.requireNonNull(notBefore, "notBefore");
        reasonCode = Texts.requireText(reasonCode, "reasonCode");
    }
}

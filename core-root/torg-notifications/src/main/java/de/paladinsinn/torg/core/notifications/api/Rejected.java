/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * A permanent failure of this destination.
 *
 * @param reasonCode a bounded code without personal data, such as {@code discord-50007}
 */
public record Rejected(String reasonCode) implements DeliveryResult {
    public Rejected {
        reasonCode = Texts.requireText(reasonCode, "reasonCode");
    }
}

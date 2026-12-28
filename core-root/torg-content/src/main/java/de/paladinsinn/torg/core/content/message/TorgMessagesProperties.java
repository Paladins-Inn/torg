/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuration of the shared messages to users ({@code torg.messages}, ADR-024). */
@Getter
@Setter
@ConfigurationProperties(TorgMessagesProperties.PREFIX)
public class TorgMessagesProperties {
    /** The prefix of the properties. */
    public static final String PREFIX = "torg.messages";

    /**
     * Whether one request shows the result of every change that it made, in the order of the changes and each message
     * once. Off by default: one request then shows its first result only, so the consequences of an action show none.
     */
    private boolean allResults;
}

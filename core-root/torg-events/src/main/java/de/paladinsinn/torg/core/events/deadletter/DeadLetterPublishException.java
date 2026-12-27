/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

/**
 * The broker did not confirm a message of the dead letter handling, returned it as unroutable, or could not be
 * reached. The message names the reason by its class only, because the messages of broker exceptions can contain
 * names of the topology; it carries no cause and no event data.
 */
public class DeadLetterPublishException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param reason a short reason without event data
     */
    public DeadLetterPublishException(final String reason) {
        super(reason);
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * An email address.
 *
 * @param address     the address; personal data
 * @param displayName the name shown with the address, may be {@code null}
 */
public record EmailDestination(String address, String displayName) implements Destination {
    public EmailDestination {
        Texts.requireNoControl(Texts.requireText(address, "address"), "address");
        Texts.requireNoControl(displayName, "displayName");
    }

    /** @return an address without a display name */
    public static EmailDestination of(String address) {
        return new EmailDestination(address, null);
    }

    @Override
    public String toString() {
        return "EmailDestination[hidden]";
    }
}

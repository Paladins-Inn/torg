/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

/**
 * The lengths of the text columns of the torg-security tables, as the changesets
 * {@code 2026-12-25-500-expand} and {@code 2026-12-25-501-expand} define them (ADR-064).
 */
final class ColumnLengths {
    /** The OpenID Connect issuer. */
    static final int ISSUER = 512;
    /** The encrypted email address. */
    static final int EMAIL = 512;
    /** Subject, user name, name, and role. */
    static final int NAME = 255;
    /** The encrypted Discord id. */
    static final int DISCORD_ID = 256;
    /** A keyed digest in hexadecimal digits. */
    static final int DIGEST = 64;
    /** The encrypted DriveThruRPG API key. */
    static final int DRIVETHRU_API_KEY = 1024;
    /** The IANA id of a time zone. */
    static final int TIME_ZONE = 64;
    /** The name of an extension attribute. */
    static final int ATTRIBUTE_NAME = 64;
    /** The value of an extension attribute. */
    static final int ATTRIBUTE_VALUE = 2048;
    /** The type of a history event, the purpose of a link code, the prefix of an API key, and a key id. */
    static final int SHORT = 32;
    /** The visibility of a history event (ADR-053). */
    static final int VISIBILITY = 16;
    /** The preferred notification channel of a profile (ADR-055). */
    static final int NOTIFICATION_CHANNEL = 16;
    /** The data of a history event. */
    static final int HISTORY_DATA = 5000;
    /** The description of an API key. */
    static final int DESCRIPTION = 200;

    private ColumnLengths() {
    }
}

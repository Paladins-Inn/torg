/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The rules of a user profile (ADR-064), validated in the use cases (constitution, Principle I): the name has 1 to
 * {@value #NAME_MAX_LENGTH} characters, the optional email address at most {@value #EMAIL_MAX_LENGTH} bytes, the Discord id is
 * a Discord snowflake, the DriveThruRPG API key has 1 to {@value #DRIVETHRU_KEY_MAX_LENGTH} bytes, the time zone
 * is a known IANA zone id, and the attributes follow the profile extensions.
 */
public final class UserProfilePolicy {
    /** Maximum length of the name and the user name (column length). */
    public static final int NAME_MAX_LENGTH = 255;
    /** Maximum length of the email address (RFC 5321). */
    public static final int EMAIL_MAX_LENGTH = 254;
    /** Maximum length of a DriveThruRPG API key. */
    public static final int DRIVETHRU_KEY_MAX_LENGTH = 255;
    /** The form of a Discord user id: a snowflake of 17 to 20 digits. */
    public static final Pattern DISCORD_ID = Pattern.compile("[0-9]{17,20}");

    private final ProfileExtensions extensions;

    /**
     * @param extensions the profile extensions of the application.
     */
    public UserProfilePolicy(final ProfileExtensions extensions) {
        this.extensions = Objects.requireNonNull(extensions, "extensions");
    }

    /**
     * @return the profile extensions.
     */
    public ProfileExtensions extensions() {
        return extensions;
    }

    /**
     * @param profile the profile to check.
     * @return the violations; empty if the profile is valid.
     */
    public List<Violation> violationsOf(final UserProfile profile) {
        List<Violation> result = new ArrayList<>();
        String name = profile.getName();
        if (name == null || name.isBlank()) {
            result.add(Violation.of("name", Violation.REQUIRED));
        } else if (name.length() > NAME_MAX_LENGTH) {
            result.add(Violation.of("name", Violation.LENGTH, 1, NAME_MAX_LENGTH));
        }
        if (profile.getEmail() != null && bytes(profile.getEmail()) > EMAIL_MAX_LENGTH) {
            result.add(Violation.of("email", Violation.LENGTH, 0, EMAIL_MAX_LENGTH));
        }
        if (!TimeZoneIds.isKnown(profile.getTimeZone())) {
            result.add(Violation.of("timeZone", Violation.TIME_ZONE));
        }
        result.addAll(extensions.violationsOf(profile.getAttributes()));
        return List.copyOf(result);
    }

    /**
     * @param key a DriveThruRPG API key; may be {@code null}.
     * @return the violations of the key; empty if it is valid.
     */
    public List<Violation> violationsOfDriveThruRpgApiKey(final String key) {
        if (key == null || key.isBlank()) {
            return List.of(Violation.of("driveThruRpgApiKey", Violation.REQUIRED));
        }
        if (bytes(key.strip()) > DRIVETHRU_KEY_MAX_LENGTH) {
            return List.of(Violation.of("driveThruRpgApiKey", Violation.LENGTH, 1, DRIVETHRU_KEY_MAX_LENGTH));
        }
        return List.of();
    }

    /** Encrypted values count their UTF-8 bytes, so the encrypted text fits its column. */
    private static int bytes(final String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * @param discordId a Discord user id; may be {@code null}.
     * @return {@code true} if it is a Discord snowflake.
     */
    public static boolean isDiscordId(final String discordId) {
        return discordId != null && DISCORD_ID.matcher(discordId).matches();
    }
}

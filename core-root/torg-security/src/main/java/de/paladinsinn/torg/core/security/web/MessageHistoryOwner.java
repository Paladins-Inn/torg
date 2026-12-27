/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.util.WebUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * The opaque owner of the notification history of a browser tab (ADR-024): the parameter {@code owner} of the shared
 * fragment {@code torg/messages/toastRegion.jte}. The script discards a history of another owner, so a user never sees
 * the messages of the user before. The value names neither the profile nor the session, and nothing accepts it as a
 * credential or as an id.
 */
public final class MessageHistoryOwner {
    private static final String PURPOSE = "torg:message-history:";
    private static final String ATTRIBUTE = MessageHistoryOwner.class.getName();

    private MessageHistoryOwner() {
    }

    /**
     * @param application the name of the application; the same profile has another owner in another application.
     * @param profileId   the id of the user profile of the sign-in; may be {@code null}.
     * @return the owner of the profile, the same after a new login; {@code null} without a profile, which switches the
     *         history off.
     */
    public static String ofProfile(final String application, final UUID profileId) {
        Objects.requireNonNull(application, "application");
        return profileId == null ? null : digest(PURPOSE + application + ":" + profileId, "SHA-256");
    }

    /**
     * The owner of a sign-in without a user profile: a random value that lives as long as the session.
     *
     * @param session the session of the sign-in; may be {@code null}.
     * @return the owner; {@code null} without a session.
     */
    public static String ofSession(final HttpSession session) {
        if (session == null) {
            return null;
        }
        synchronized (WebUtils.getSessionMutex(session)) {
            if (session.getAttribute(ATTRIBUTE) instanceof String owner) {
                return owner;
            }
            String owner = UUID.randomUUID().toString();
            session.setAttribute(ATTRIBUTE, owner);
            return owner;
        }
    }

    /**
     * Gives the session a new owner at its next page, for a new sign-in that keeps the session.
     *
     * @param session the session of the new sign-in.
     */
    public static void renew(final HttpSession session) {
        session.removeAttribute(ATTRIBUTE);
    }

    /** Visible for the test of the algorithm that every Java platform has. */
    static String digest(final String value, final String algorithm) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm)
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

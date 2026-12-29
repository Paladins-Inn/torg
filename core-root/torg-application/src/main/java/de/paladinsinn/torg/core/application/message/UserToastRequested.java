/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.message;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Asks for one toast for the user of the current request (ADR-024). It is published as a local event of the
 * application; {@code torg-content} delivers it after the commit of the surrounding transaction. Outside of a request,
 * for example in a job, it shows nothing.
 *
 * <p>The code is one of a fixed list, and its text comes from the bundles ({@link ToastTexts}). A message about the
 * result of an action comes from a listener of the domain event of the action, never from the action itself. A message
 * that is no action, for example a conflict or a denied access, comes from the class that detects it.</p>
 *
 * @param severity  the severity.
 * @param code      the fixed code: lowercase words with hyphens and dots, never a text.
 * @param arguments the arguments of the text; the page escapes them.
 */
public record UserToastRequested(Severity severity, String code, List<String> arguments) {
    /** Possessive, so a long input needs neither a deep stack nor backtracking. */
    private static final Pattern CODE_PATTERN = Pattern.compile("[a-z][a-z0-9]*+(?:[.-][a-z0-9]++)*+");

    /** The severities of a toast. */
    public enum Severity {
        /** A hint. */
        INFO,
        /** The result of a successful action. */
        SUCCESS,
        /** A problem that the user should notice. */
        WARNING,
        /** A failure. */
        ERROR
    }

    /**
     * Validates the event.
     *
     * @throws IllegalArgumentException if the code is no code.
     */
    public UserToastRequested {
        Objects.requireNonNull(severity, "severity");
        if (!CODE_PATTERN.matcher(Objects.requireNonNull(code, "code")).matches()) {
            throw new IllegalArgumentException("A toast needs a fixed code.");
        }
        arguments = List.copyOf(arguments);
    }

    /**
     * @param severity  the severity.
     * @param code      the code.
     * @param arguments the arguments of the text.
     * @return the event.
     */
    public static UserToastRequested of(final Severity severity, final String code, final Object... arguments) {
        return new UserToastRequested(severity, code, Arrays.stream(arguments).map(String::valueOf).toList());
    }
}

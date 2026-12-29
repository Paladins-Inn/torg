/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;

/**
 * Failure of an editorial operation. Messages and issues are safe to show: they never contain protected source,
 * credentials or the existence of records outside the caller's scope.
 */
public class EditorialCatalogException extends RuntimeException {

    /** Outcome categories shared by both admin surfaces. */
    public enum Reason {
        /** Record missing or not editable by the caller. */
        NOT_FOUND,
        /** Operation or proposed scope not allowed for the caller. */
        DENIED,
        /** Somebody else saved the record at the same moment. */
        STALE,
        /** Invalid fields or markup. */
        INVALID,
        /** Uniqueness or related-record conflict. */
        CONFLICT,
        /** A required authorization service is unavailable; nothing was read or changed. */
        UNAVAILABLE
    }

    private final Reason reason;
    private final transient List<EditorialCatalog.Issue> issues;

    // Explicit constructor: it passes the message to super(...) without a stack trace and copies the issues.
    public EditorialCatalogException(Reason reason, String message, List<EditorialCatalog.Issue> issues) {
        super(message, null, false, false);
        this.reason = reason;
        this.issues = List.copyOf(issues);
    }

    public static EditorialCatalogException notFound() {
        return new EditorialCatalogException(Reason.NOT_FOUND, "The record does not exist or is not editable.", List.of());
    }

    public static EditorialCatalogException denied(String message) {
        return new EditorialCatalogException(Reason.DENIED, message, List.of());
    }

    public static EditorialCatalogException stale() {
        return new EditorialCatalogException(Reason.STALE,
                "Somebody else saved the record at the same moment. Reload it and repeat your changes.", List.of());
    }

    public static EditorialCatalogException invalid(List<EditorialCatalog.Issue> issues) {
        return new EditorialCatalogException(Reason.INVALID, "The change is invalid.", issues);
    }

    public static EditorialCatalogException conflict(List<EditorialCatalog.Issue> issues) {
        return new EditorialCatalogException(Reason.CONFLICT, "The change conflicts with an existing record.", issues);
    }

    public static EditorialCatalogException unavailable() {
        return new EditorialCatalogException(Reason.UNAVAILABLE,
                "Editorial permissions cannot be checked right now. Try again later.", List.of());
    }

    public Reason reason() {
        return reason;
    }

    public List<EditorialCatalog.Issue> issues() {
        return issues;
    }
}

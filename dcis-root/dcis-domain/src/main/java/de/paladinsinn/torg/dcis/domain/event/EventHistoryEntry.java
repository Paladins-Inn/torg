/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One history entry that a domain event asks for (ADR-053): the data object it belongs to, its visibility, and its
 * default text as message key with arguments. An argument of the type {@link HistoryOwnerType} stands for the English
 * display name of that type of data object.
 *
 * @param ownerType            the kind of the data object.
 * @param ownerId              the id of the data object.
 * @param visibility           the type of the entry: {@code public}, {@code private}, or {@code secret}.
 * @param textKey              the message key of the default text.
 * @param arguments            the arguments of the default text.
 * @param replaceable          whether the text of the user replaces the default text.
 * @param pseudonymizedCreator the former owner whose entries of this data object are pseudonymized before the entry
 *                             is written (ADR-041); {@code null} for none.
 * @param withoutCreator       whether the entry has no creator although the event has an actor, so that the creator gets
 *                             no reading right on it.
 * @author klenkes74
 * @since 4.1.0
 */
public record EventHistoryEntry(
        HistoryOwnerType ownerType,
        UUID ownerId,
        HistoryType visibility,
        String textKey,
        List<Object> arguments,
        boolean replaceable,
        UUID pseudonymizedCreator,
        boolean withoutCreator) {
    /**
     * Validates the entry and copies the arguments.
     *
     * @param ownerType            the kind of the data object.
     * @param ownerId              the id of the data object.
     * @param visibility           the type of the entry.
     * @param textKey              the message key of the default text.
     * @param arguments            the arguments of the default text.
     * @param replaceable          whether the text of the user replaces the default text.
     * @param pseudonymizedCreator the former owner whose entries are pseudonymized.
     * @param withoutCreator       whether the entry has no creator.
     */
    public EventHistoryEntry {
        Objects.requireNonNull(ownerType, "ownerType");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(textKey, "textKey");
        arguments = List.copyOf(Objects.requireNonNull(arguments, "arguments"));
    }

    /**
     * An entry whose creator is the actor of the event.
     *
     * @param ownerType            the kind of the data object.
     * @param ownerId              the id of the data object.
     * @param visibility           the type of the entry.
     * @param textKey              the message key of the default text.
     * @param arguments            the arguments of the default text.
     * @param replaceable          whether the text of the user replaces the default text.
     * @param pseudonymizedCreator the former owner whose entries are pseudonymized.
     */
    // Explicit constructor: it is a record overload that fills the omitted component.
    @SuppressWarnings("java:S107") // the parts of an entry
    public EventHistoryEntry(final HistoryOwnerType ownerType, final UUID ownerId, final HistoryType visibility,
                             final String textKey, final List<Object> arguments, final boolean replaceable,
                             final UUID pseudonymizedCreator) {
        this(ownerType, ownerId, visibility, textKey, arguments, replaceable, pseudonymizedCreator, false);
    }

    /**
     * @param ownerType   the kind of the data object.
     * @param ownerId     the id of the data object.
     * @param visibility  the type of the entry.
     * @param textKey     the message key of the default text.
     * @param replaceable whether the text of the user replaces the default text.
     * @param arguments   the arguments of the default text.
     * @return the entry without pseudonymization.
     */
    public static EventHistoryEntry of(
            final HistoryOwnerType ownerType, final UUID ownerId, final HistoryType visibility, final String textKey,
            final boolean replaceable, final Object... arguments) {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, List.of(arguments), replaceable, null);
    }

    /**
     * @param formerCreator the former owner whose entries of the data object lose their creator and text.
     * @return a copy that pseudonymizes the entries of the former owner first.
     */
    public EventHistoryEntry pseudonymizing(final UUID formerCreator) {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, arguments, replaceable, formerCreator,
                withoutCreator);
    }

    /**
     * @return a copy that is stored without a creator: the acting user of the event gets no reading right on it.
     */
    public EventHistoryEntry anonymous() {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, arguments, replaceable,
                pseudonymizedCreator, true);
    }
}

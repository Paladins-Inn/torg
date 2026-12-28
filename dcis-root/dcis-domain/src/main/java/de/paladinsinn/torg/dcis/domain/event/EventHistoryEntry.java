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
 * @param withoutCreator       whether the entry has no creator although the event has an actor, so that the creator gets
 *                             no reading right on it.
 * @param legal                whether the entry records the beginning or the end of a declaration with a legal effect: the
 *                             recorder writes it in the transaction of the change, so it has no gap. A legal entry has a
 *                             fixed text that no text of a user replaces, and it belongs to a data object of the DCIS.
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
        boolean withoutCreator,
        boolean legal) {
    /**
     * Validates the entry and copies the arguments.
     *
     * @param ownerType            the kind of the data object.
     * @param ownerId              the id of the data object.
     * @param visibility           the type of the entry.
     * @param textKey              the message key of the default text.
     * @param arguments            the arguments of the default text.
     * @param replaceable          whether the text of the user replaces the default text.
     * @param withoutCreator       whether the entry has no creator.
     * @param legal                whether the entry is a legal entry.
     */
    public EventHistoryEntry {
        Objects.requireNonNull(ownerType, "ownerType");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(textKey, "textKey");
        arguments = List.copyOf(Objects.requireNonNull(arguments, "arguments"));
        if (legal && (replaceable || ownerType == HistoryOwnerType.USER_PROFILE)) {
            throw new IllegalArgumentException("A legal entry has a fixed text and belongs to a data object of the DCIS.");
        }
    }

    /**
     * @param ownerType   the kind of the data object.
     * @param ownerId     the id of the data object.
     * @param visibility  the type of the entry.
     * @param textKey     the message key of the default text.
     * @param replaceable whether the text of the user replaces the default text.
     * @param arguments   the arguments of the default text.
     * @return the entry; its creator is the actor of the event.
     */
    public static EventHistoryEntry of(
            final HistoryOwnerType ownerType, final UUID ownerId, final HistoryType visibility, final String textKey,
            final boolean replaceable, final Object... arguments) {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, List.of(arguments), replaceable, false,
                false);
    }

    /**
     * @return a copy that is stored without a creator: the acting user of the event gets no reading right on it.
     */
    public EventHistoryEntry anonymous() {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, arguments, replaceable,
                true, legal);
    }

    /**
     * @return a copy that is a legal entry: the change does not take place if the entry cannot be written.
     */
    public EventHistoryEntry asLegal() {
        return new EventHistoryEntry(ownerType, ownerId, visibility, textKey, arguments, replaceable,
                withoutCreator, true);
    }
}

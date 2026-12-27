/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent.OwnerChange;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The default history entries of the use cases (ADR-053), in one place: the use cases put them into their domain
 * events, and the {@link HistoryRecorder} writes them. Every entry is {@code public} unless stated otherwise.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public final class HistoryEntries {
    /** The message key of the change of the commander factions; arguments: the added and the removed factions. */
    static final String COMMANDER_FACTIONS_CHANGED = "history.profile.commander_factions_changed";

    /** The message key of the owners of an operative before and after an assignment; arguments: both ids. */
    static final String OPERATIVE_OWNER_CHANGED = "history.operative.owner_changed";
    /** The message key of the entry of the former owner; argument: the id of the operative. */
    static final String OPERATIVE_HANDED_OVER = "history.profile.operative_handed_over";
    /** The message key of the entry of the new owner; argument: the id of the operative. */
    static final String OPERATIVE_TAKEN_OVER = "history.profile.operative_taken_over";
    /** The text for a missing owner. */
    private static final String NO_OWNER = "none";

    private HistoryEntries() {
    }

    /**
     * The {@code public} entry of a change of the commander factions of a user profile, for example
     * {@code Changed commander factions: added [syn-alpha]; removed []} (ADR-056).
     *
     * @param profile the id of the user profile.
     * @param added   the added factions, sorted.
     * @param removed the removed factions, sorted.
     * @return the entry.
     */
    public static EventHistoryEntry commanderFactions(
            final UUID profile, final Set<String> added, final Set<String> removed) {
        return text(HistoryOwnerType.USER_PROFILE, profile, COMMANDER_FACTIONS_CHANGED, false, added, removed);
    }

    /**
     * The entry of a common change: {@code Created <type>}, {@code Modified <type>}, {@code Deleted <type>},
     * {@code Restored <type>}, {@code Retired <type>}, or {@code Assigned <type> to a new owner}. The text of the user
     * replaces the default text.
     *
     * @param owner  the changed data object.
     * @param action the use case.
     * @return the entry.
     */
    public static EventHistoryEntry change(final HistoryOwner owner, final HistoryAction action) {
        return EventHistoryEntry.of(owner.type(), owner.id(), HistoryType.PUBLIC, action.key(), true, owner.type());
    }

    /**
     * The entries of the assignment of an operative to another owner (ADR-041, ADR-053):
     * <ul>
     *     <li>the {@code public} entry of the operative, {@code Assigned operative to a new owner} or the text of the
     *     user, which names no owner;</li>
     *     <li>the {@code private} entry of the operative with the ids of the user profiles of the former and the new
     *     owner. It has no creator: otherwise the user who assigned the operative would keep reading the new owner after
     *     losing the role. So {@code ADMIN}, {@code JUDGE}, {@code ORGA}, and the owner of the operative read it, the
     *     users who see the owner of an operative;</li>
     *     <li>the {@code private} entries of the user profiles of the former owner, if there is one, and of the new
     *     owner. They name the operative by its id and never the other user profile.</li>
     * </ul>
     *
     * @param operative the id of the operative.
     * @param change    the owners before and after the assignment.
     * @return the entries in this order.
     */
    static List<EventHistoryEntry> ownerAssigned(final UUID operative, final OwnerChange change) {
        List<EventHistoryEntry> result = new ArrayList<>();
        result.add(change(new HistoryOwner(HistoryOwnerType.OPERATIVE, operative, change.owner()),
                HistoryAction.OWNER_ASSIGNED));
        result.add(EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, operative, HistoryType.PRIVATE,
                OPERATIVE_OWNER_CHANGED, false, change.former() == null ? NO_OWNER : change.former(),
                change.owner()).anonymous());
        if (change.former() != null) {
            result.add(EventHistoryEntry.of(HistoryOwnerType.USER_PROFILE, change.former(), HistoryType.PRIVATE,
                    OPERATIVE_HANDED_OVER, false, operative));
        }
        result.add(EventHistoryEntry.of(HistoryOwnerType.USER_PROFILE, change.owner(), HistoryType.PRIVATE,
                OPERATIVE_TAKEN_OVER, false, operative));
        return List.copyOf(result);
    }

    /**
     * The entry of the pseudonymization of a data object before the purge of the profile of its owner (ADR-041,
     * ADR-064): the entries of the former owner lose their creator and text before the entry {@code Deleted <type>} is
     * written. The deletion of an operative by a user keeps the entries as they are.
     *
     * @param owner the data object before the pseudonymization; its controller is the former owner.
     * @return the entry.
     */
    public static EventHistoryEntry pseudonymization(final HistoryOwner owner) {
        return EventHistoryEntry.of(owner.type(), owner.id(), HistoryType.PUBLIC, HistoryAction.DELETED.key(), false,
                owner.type()).pseudonymizing(owner.controller());
    }

    /**
     * The entry of a use case with a default text of its own that names other objects by their ids, for example
     * {@code Assigned preceding judge <id>} (ADR-060). The text has the display name of the type of the owner as
     * argument {@code {0}} and the given arguments from {@code {1}} on.
     *
     * @param owner     the data object.
     * @param action    the use case.
     * @param arguments the ids of the objects that the entry names.
     * @return the {@code public} entry.
     */
    public static EventHistoryEntry action(
            final HistoryOwner owner, final HistoryAction action, final Object... arguments) {
        return actionOf(owner, action, HistoryType.PUBLIC, arguments);
    }

    /**
     * Like {@link #action(HistoryOwner, HistoryAction, Object...)}, for a fact that only {@code ADMIN}, {@code JUDGE},
     * {@code ORGA}, and the creator of the entry may read: for example that a party put the presiding judge on its own
     * blacklist (ADR-056, ADR-060).
     *
     * @param owner     the data object.
     * @param action    the use case.
     * @param arguments the ids of the objects that the entry names.
     * @return the {@code private} entry.
     */
    public static EventHistoryEntry privateAction(
            final HistoryOwner owner, final HistoryAction action, final Object... arguments) {
        return actionOf(owner, action, HistoryType.PRIVATE, arguments);
    }

    private static EventHistoryEntry actionOf(
            final HistoryOwner owner, final HistoryAction action, final HistoryType type, final Object... arguments) {
        Object[] values = new Object[arguments.length + 1];
        values[0] = owner.type();
        System.arraycopy(arguments, 0, values, 1, arguments.length);
        return EventHistoryEntry.of(owner.type(), owner.id(), type, action.key(), false, values);
    }

    /**
     * The {@code public} entry of a change of the team of a briefing or report, for example
     * {@code Registered operative <id>} or {@code Debriefed operative <id>}. The entry names the operative by its id,
     * because the pseudonymization of the operative does not rewrite the history of the briefing (ADR-041).
     *
     * @param activity  the briefing or report.
     * @param action    the use case.
     * @param operative the id of the operative.
     * @return the entry.
     */
    public static EventHistoryEntry participation(
            final HistoryOwner activity, final HistoryAction action, final UUID operative) {
        return EventHistoryEntry.of(activity.type(), activity.id(), HistoryType.PUBLIC, action.key(), false,
                activity.type(), operative);
    }

    /**
     * The entries of a change of a registration (ADR-053): the {@code public} entry of the briefing or report, the
     * {@code private} entry of the operative, for example {@code Registered for briefing <id>}, and, if the acting
     * user has a user profile, the {@code private} entry of that profile, for example
     * {@code Registered operative <id> for briefing <id>}. All entries name the acting user as their creator: the
     * owner of the operative sees who acted, also a commander (decision of the user, 2026-12-23).
     *
     * @param activity  the briefing or report.
     * @param action    the use case of the registration.
     * @param operative the id of the operative.
     * @param actor     the user profile of the acting user; {@code null} for none.
     * @return the entries in the order briefing or report, operative, and profile.
     */
    public static List<EventHistoryEntry> registration(
            final HistoryOwner activity, final HistoryAction action, final UUID operative, final UUID actor) {
        List<EventHistoryEntry> result = new ArrayList<>();
        result.add(participation(activity, action, operative));
        result.add(EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, operative, HistoryType.PRIVATE,
                action.operativeKey(), false, activity.type(), activity.id()));
        if (actor != null) {
            result.add(EventHistoryEntry.of(HistoryOwnerType.USER_PROFILE, actor, HistoryType.PRIVATE,
                    action.profileKey(), false, activity.type(), operative, activity.id()));
        }
        return result;
    }

    /**
     * The {@code public} entry of a use case with a message key of its own, for example the rating of a decision point
     * or the booking of XP of a faction.
     *
     * @param type        the kind of the data object.
     * @param id          the id of the data object.
     * @param key         the message key of the default text.
     * @param replaceable whether the text of the user replaces the default text.
     * @param arguments   the arguments of the default text.
     * @return the entry.
     */
    public static EventHistoryEntry text(
            final HistoryOwnerType type, final UUID id, final String key, final boolean replaceable,
            final Object... arguments) {
        return EventHistoryEntry.of(type, id, HistoryType.PUBLIC, key, replaceable, arguments);
    }
}

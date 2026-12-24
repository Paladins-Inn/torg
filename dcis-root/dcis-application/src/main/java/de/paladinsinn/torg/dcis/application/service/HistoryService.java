/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The history of the DCIS data objects (ADR-053): who reads which entries, who adds which manual entries, and the
 * default texts of the common use cases. The other services call it for the entry of their change and store the
 * entry together with the change, so both commit or fail together.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class HistoryService implements HistoryQuery, HistoryCommand {
    /** Roles that read every entry. */
    public static final Set<String> READ_ALL_ROLES = Set.of("ADMIN", "JUDGE", "ORGA");

    /** The types of manual entries per role. */
    private static final Map<String, Set<HistoryType>> MANUAL_TYPES = Map.of(
            "ADMIN", EnumSet.allOf(HistoryType.class),
            "JUDGE", EnumSet.allOf(HistoryType.class),
            "ORGA", EnumSet.of(HistoryType.PRIVATE, HistoryType.SECRET),
            "HANDLER", EnumSet.of(HistoryType.PUBLIC, HistoryType.PRIVATE));

    @NonNull
    private final HistoryPersistencePort persistence;
    @NonNull
    private final HistoryTextPort texts;
    @NonNull
    private final Clock clock;

    @Override
    public Page<HistoryEntry> history(
            final HistoryOwner owner,
            final HistoryType type,
            final boolean includeDeleted,
            final PageRequest request,
            final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, owner.id());
        Set<HistoryType> visible = EnumSet.of(HistoryType.PUBLIC);
        UUID privateCreator = null;
        if (readsAll(caller)) {
            visible = EnumSet.allOf(HistoryType.class);
        } else if (caller.owns(owner.controller())) {
            visible.add(HistoryType.PRIVATE);
        } else if (!caller.isAnonymous() && caller.profileId() != null) {
            privateCreator = caller.profileId();
        }
        if (type != null) {
            visible.retainAll(EnumSet.of(type));
            if (type != HistoryType.PRIVATE) {
                privateCreator = null;
            }
        }

        log.debug("Loading history. owner={}, types={}, privateCreator={}, includeDeleted={}, page={}",
                owner, visible, privateCreator, deleted, request.page());
        Page<HistoryEntry> result = persistence.find(owner.type(), owner.id(), visible, privateCreator, deleted,
                request);
        if (readsAll(caller) || caller.owns(owner.controller())) {
            return result;
        }
        // The creator is personal data: only the creator of an entry sees it, besides the roles above (ADR-053).
        return new Page<>(result.content().stream()
                .map(entry -> isCreator(caller, entry) ? entry : entry.withoutCreator())
                .toList(), result.page(), result.size(), result.totalElements());
    }

    private static boolean readsAll(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(READ_ALL_ROLES::contains);
    }

    private static boolean isCreator(final OperativeCaller caller, final HistoryEntry entry) {
        return entry.getCreator() != null && caller.owns(entry.getCreator());
    }

    @Override
    public Set<HistoryType> allowedTypes(final OperativeCaller caller) {
        Set<HistoryType> result = EnumSet.noneOf(HistoryType.class);
        caller.roles().forEach(role -> result.addAll(MANUAL_TYPES.getOrDefault(role, Set.of())));
        return Collections.unmodifiableSet(result);
    }

    @Override
    public String defaultText(final HistoryOwnerType ownerType, final HistoryAction action) {
        return texts.text(action.key(), texts.text("history.owner." + ownerType.getSlug()));
    }

    @Override
    public HistoryEntry add(
            final HistoryOwner owner, final HistoryType type, final String data, final OperativeCaller caller) {
        Set<HistoryType> allowed = allowedTypes(caller);
        if (allowed.isEmpty() || (type != null && !allowed.contains(type))) {
            log.info("History entry denied: type not allowed for the caller. owner={}, type={}, caller={}",
                    owner, type, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), owner.id());
        }
        if (caller.profileId() == null) {
            // A manual entry names its creator; a caller without a user profile cannot be named (ADR-053, ADR-056).
            log.info("History entry denied: the caller has no user profile. owner={}", owner);
            throw new OperativeAccessDeniedException(caller.logId(), owner.id());
        }

        List<Violation> violations = new ArrayList<>();
        if (type == null) {
            violations.add(Violation.of("type", Violation.REQUIRED));
        }
        if (data == null || data.isBlank()) {
            violations.add(Violation.of("data", Violation.REQUIRED));
        } else {
            violations.addAll(violationsOf("data", data));
        }
        if (!violations.isEmpty()) {
            log.info("History entry not added: data is invalid. owner={}, errors={}", owner, violations);
            throw InvalidOperativeException.of(violations);
        }

        HistoryEntry result = persistence.append(
                HistoryEntry.of(owner.type(), owner.id(), caller.profileId(), type, data.strip(), clock));
        log.info("History entry added. owner={}, entry={}, type={}, caller={}",
                owner, result.getId(), type, caller.logId());
        return result;
    }

    /**
     * Stores a prepared entry on its own, for a change of another data object that does not change the owner of the
     * entry (ADR-053). The entry joins the transaction of the calling use case.
     *
     * @param entry the entry, prepared by one of the {@code ...EntryFor} methods.
     * @return the stored entry.
     */
    public HistoryEntry record(final HistoryEntry entry) {
        return persistence.append(entry);
    }

    /**
     * Prepares the {@code public} entry of a change; the calling service stores it together with the change.
     *
     * @param owner  the changed data object.
     * @param action the use case.
     * @param text   the text the user entered; {@code null} or blank for the default text of the use case.
     * @param caller the user who changes the data object.
     * @return the entry, not yet stored.
     */
    public HistoryEntry entryFor(
            final HistoryOwner owner, final HistoryAction action, final String text, final OperativeCaller caller) {
        String data = text == null || text.isBlank() ? defaultText(owner.type(), action) : text.strip();
        return HistoryEntry.of(owner.type(), owner.id(), caller.profileId(), HistoryType.PUBLIC, data, clock);
    }

    /**
     * Prepares the {@code public} entry of a change of a registration of an operative for a briefing, a use case with
     * a default text of its own (ADR-053): for example {@code Registered operative <id>}. The entry names the operative
     * by its id, not by its name, because the pseudonymization of the operative does not rewrite the history of the
     * briefing (ADR-041).
     *
     * @param owner     the briefing.
     * @param action    the use case: {@link HistoryAction#REGISTERED}, {@link HistoryAction#CONFIRMED},
     *                  {@link HistoryAction#DECLINED}, or {@link HistoryAction#UNREGISTERED}.
     * @param operative the id of the operative.
     * @param caller    the user who changes the registration.
     * @return the entry, not yet stored.
     */
    public HistoryEntry participationEntryFor(
            final HistoryOwner owner, final HistoryAction action, final UUID operative, final OperativeCaller caller) {
        String data = texts.text(action.key(), texts.text("history.owner." + owner.type().getSlug()), operative);
        return HistoryEntry.of(owner.type(), owner.id(), caller.profileId(), HistoryType.PUBLIC, data, clock);
    }

    /**
     * Prepares the {@code public} entry of a use case with a default text of its own that names other objects by their
     * ids (ADR-053), for example {@code Assigned preceding judge <id>} of an arbitration (ADR-060). The text has the
     * display name of the type of the owner as argument {@code {0}} and the given arguments from {@code {1}} on.
     *
     * @param owner     the changed data object.
     * @param action    the use case.
     * @param caller    the user who changes the data object; a caller without user profile writes an entry of the
     *                  organisation.
     * @param arguments the ids of the objects that the entry names.
     * @return the entry, not yet stored.
     */
    public HistoryEntry actionEntryFor(
            final HistoryOwner owner, final HistoryAction action, final OperativeCaller caller,
            final Object... arguments) {
        return actionEntryOf(owner, action, HistoryType.PUBLIC, caller, arguments);
    }

    /**
     * Prepares the {@code private} entry of a use case with a default text of its own, like
     * {@link #actionEntryFor(HistoryOwner, HistoryAction, OperativeCaller, Object...)}, for a fact that only
     * {@code ADMIN}, {@code JUDGE}, {@code ORGA}, and the creator of the entry may read (ADR-053): for example that a
     * party put the presiding judge on its own blacklist, because a blacklist is private (ADR-056, ADR-060).
     *
     * @param owner     the data object.
     * @param action    the use case.
     * @param caller    the user who acts; the creator of the entry.
     * @param arguments the ids of the objects that the entry names.
     * @return the entry, not yet stored.
     */
    public HistoryEntry privateActionEntryFor(
            final HistoryOwner owner, final HistoryAction action, final OperativeCaller caller,
            final Object... arguments) {
        return actionEntryOf(owner, action, HistoryType.PRIVATE, caller, arguments);
    }

    private HistoryEntry actionEntryOf(
            final HistoryOwner owner, final HistoryAction action, final HistoryType type, final OperativeCaller caller,
            final Object... arguments) {
        Object[] values = new Object[arguments.length + 1];
        values[0] = texts.text("history.owner." + owner.type().getSlug());
        System.arraycopy(arguments, 0, values, 1, arguments.length);
        return HistoryEntry.of(owner.type(), owner.id(), caller.profileId(), type, texts.text(action.key(), values),
                clock);
    }

    /**
     * Writes the {@code private} entries of a change of a registration (ADR-053): one in the history of the operative
     * and one in the history of the user profile of the acting user, for example {@code Registered for briefing <id>}
     * and {@code Registered operative <id> for briefing <id>}. The entries name the objects by their ids. They are
     * {@code private}, so only {@code ADMIN}, {@code JUDGE}, {@code ORGA}, the acting user (their creator), and the
     * owner of the operative read them. Both entries name the acting user as their creator: the owner of the operative
     * sees who acted, also a commander, by decision of the user (2026-12-23). A caller without user profile gets no
     * entry of a profile. The entries join the transaction of the use case, so they commit or fail with the change.
     *
     * @param activity  the briefing or report.
     * @param action    the use case of the registration.
     * @param operative the operative.
     * @param caller    the user who changes the registration.
     * @return the stored entries.
     */
    public List<HistoryEntry> recordRegistration(
            final HistoryOwner activity, final HistoryAction action, final Operative operative,
            final OperativeCaller caller) {
        String type = texts.text("history.owner." + activity.type().getSlug());
        UUID actor = caller.profileId();
        List<HistoryEntry> entries = new ArrayList<>();
        // The creator stays also when the actor is not the owner: the owner sees who acted (decision of the user).
        entries.add(HistoryEntry.of(HistoryOwnerType.OPERATIVE, operative.getId(), actor, HistoryType.PRIVATE,
                texts.text(action.operativeKey(), type, activity.id()), clock));
        if (actor != null) {
            entries.add(HistoryEntry.of(HistoryOwnerType.USER_PROFILE, actor, actor, HistoryType.PRIVATE,
                    texts.text(action.profileKey(), type, operative.getId(), activity.id()), clock));
        }
        List<HistoryEntry> result = entries.stream().map(persistence::append).toList();
        log.debug("Recorded registration in the histories. activity={}, action={}, operative={}, entries={}",
                activity, action, operative.getId(), result.size());
        return result;
    }

    /**
     * Prepares the pseudonymization of the history of a data object (ADR-053): the entry {@code Deleted <type>} and
     * the rewrite of the entries of the former owner. The entry has no creator when the former owner pseudonymizes the
     * object, so it never names the former owner: it belongs to the organisation.
     *
     * @param owner  the data object before the pseudonymization; its controller is the former owner.
     * @param caller the user who pseudonymizes the data object.
     * @return the entry and the rewrite; the calling service stores both together with the change.
     */
    public Pseudonymization pseudonymizationOf(final HistoryOwner owner, final OperativeCaller caller) {
        UUID creator = caller.owns(owner.controller()) ? null : caller.profileId();
        HistoryEntry entry = HistoryEntry.of(owner.type(), owner.id(), creator, HistoryType.PUBLIC,
                defaultText(owner.type(), HistoryAction.DELETED), clock);
        return new Pseudonymization(entry, new HistoryPseudonymization(owner.type(), owner.id(), owner.controller(),
                HistoryEntry.PSEUDONYMIZED_DATA, entry.getCreated()));
    }

    /**
     * The history changes of a pseudonymization.
     *
     * @param entry   the entry of the pseudonymization.
     * @param rewrite the rewrite of the entries of the former owner.
     */
    public record Pseudonymization(HistoryEntry entry, HistoryPseudonymization rewrite) {
    }

    /**
     * @param field the name of the field of the text.
     * @param text  the text of an entry, may be {@code null}.
     * @return the violation if the text is too long for an entry; empty otherwise.
     */
    public List<Violation> violationsOf(final String field, final String text) {
        if (text != null && text.strip().length() > HistoryEntry.MAX_DATA_LENGTH) {
            return List.of(Violation.of(field, Violation.LENGTH, 1, HistoryEntry.MAX_DATA_LENGTH));
        }
        return List.of();
    }
}

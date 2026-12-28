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
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.domain.event.HistoryEntryAdded;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The history of the DCIS data objects (ADR-053): who reads which entries, who adds which manual entries, and the
 * default texts of the common use cases. The use cases publish domain events, and the {@link HistoryRecorder} writes
 * their entries after the commit of the change.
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

    /** The actions on an operative whose default text a user may have replaced (ADR-053). */
    private static final Set<HistoryAction> OPERATIVE_ACTIONS = EnumSet.of(HistoryAction.CREATED,
            HistoryAction.MODIFIED, HistoryAction.DELETED, HistoryAction.RETIRED, HistoryAction.RESTORED,
            HistoryAction.OWNER_ASSIGNED);
    /** The actions on a registration, which write an entry with an id into the history of the operative. */
    private static final Set<HistoryAction> REGISTRATION_ACTIONS = EnumSet.of(HistoryAction.REGISTERED,
            HistoryAction.APPROVED, HistoryAction.CONFIRMED, HistoryAction.DECLINED, HistoryAction.UNREGISTERED,
            HistoryAction.ADDED);
    /** Stands for the id of the briefing or report while the pattern of a default text is built. */
    private static final String ID_MARK = "#id#";
    private static final String ID_PATTERN = "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}";

    @NonNull
    private final HistoryPersistencePort persistence;
    @NonNull
    private final HistoryTextPort texts;
    @NonNull
    private final Clock clock;
    @NonNull
    private final DcisEventPort events;

    /**
     * A history that publishes no events.
     *
     * @param persistence the persistence of the entries.
     * @param texts       the default texts.
     * @param clock       the clock.
     */
    // Explicit constructor: the events are optional.
    public HistoryService(final HistoryPersistencePort persistence, final HistoryTextPort texts, final Clock clock) {
        this(persistence, texts, clock, DcisEventPort.NONE);
    }

    @Override
    public Page<HistoryEntry> history(
            final HistoryOwner owner,
            final HistoryType type,
            final boolean includeDeleted,
            final PageRequest request,
            final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, owner.id());
        boolean owns = !readsAll(caller) && caller.owns(owner.controller());
        boolean controls = owns && (!owner.sinceUnknown() || isFirstController(owner));
        if (owns && !controls) {
            // Somebody else may have controlled the data object until now.
            return historySince(owner, OffsetDateTime.now(clock), type, deleted, request, caller);
        }
        if (controls && owner.controllerSince() != null) {
            return historySince(owner, owner.controllerSince(), type, deleted, request, caller);
        }
        Set<HistoryType> visible = EnumSet.of(HistoryType.PUBLIC);
        UUID privateCreator = null;
        if (readsAll(caller)) {
            visible = EnumSet.allOf(HistoryType.class);
        } else if (controls) {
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
        if (readsAll(caller) || controls) {
            return result;
        }
        // The creator is personal data: only the creator of an entry sees it, besides the roles above (ADR-053).
        return new Page<>(result.content().stream()
                .map(entry -> isCreator(caller, entry) ? entry : entry.withoutCreator())
                .toList(), result.page(), result.size(), result.totalElements());
    }

    /**
     * An owner of an operative without a known time counts as its first owner only if the history shows nobody before;
     * otherwise they read the history as if they had taken the operative over just now.
     */
    private boolean isFirstController(final HistoryOwner owner) {
        return persistence.isFirstController(owner.type(), owner.id(), owner.controller());
    }

    /**
     * The history for a user who took the data object over (ADR-041): every public entry, the private entries since then,
     * the own private entries, and every private legal entry, because the present owner checks the consents of the
     * operative (ADR-053). The creators of older entries stay hidden, because they name the former owners.
     */
    private Page<HistoryEntry> historySince(
            final HistoryOwner owner, final OffsetDateTime since, final HistoryType type, final boolean deleted,
            final PageRequest request, final OperativeCaller caller) {
        boolean everyPublic = type == null || type == HistoryType.PUBLIC;
        Set<HistoryType> types = everyPublic ? EnumSet.of(HistoryType.PUBLIC) : EnumSet.noneOf(HistoryType.class);
        log.debug("Loading history since the assignment. owner={}, type={}, page={}", owner, type, request.page());
        Page<HistoryEntry> result = type == null || type == HistoryType.PRIVATE
                ? persistence.findForController(owner.type(), owner.id(), types, caller.profileId(), since, deleted,
                        request)
                : persistence.find(owner.type(), owner.id(), types, null, deleted, request);
        return new Page<>(result.content().stream()
                .map(entry -> isCreator(caller, entry) || !entry.getCreated().isBefore(since) ? entry
                        : entry.withoutCreator())
                .toList(), result.page(), result.size(), result.totalElements());
    }

    private static boolean readsAll(final OperativeCaller caller) {
        return caller.roles().stream().anyMatch(READ_ALL_ROLES::contains);
    }

    private static boolean isCreator(final OperativeCaller caller, final HistoryEntry entry) {
        return entry.getCreator() != null && caller.owns(entry.getCreator());
    }

    /**
     * Erases the texts that the owner of an operative typed into its history, when the operative is deleted (ADR-041).
     * This is an erasure of personal data and no history entry: the use case calls it in the transaction of the
     * deletion, never through an event, so that it cannot be lost.
     *
     * <p>The stored entries do not say whether a text was typed. So every text of the owner that is no known default text
     * becomes {@link HistoryEntry#ERASED_DATA}; the action of a typed text is unknown as well, so its default text can
     * not be restored. The creator, the type, and the time of the entries stay, and so do the entries of others.</p>
     *
     * @param operative the operative as owner of its history; its controller is the owner of the operative.
     * @return the number of erased texts.
     */
    int eraseTypedTexts(final HistoryOwner operative) {
        if (operative.controller() == null) {
            return 0;
        }
        Predicate<String> defaultText = defaultTexts();
        List<UUID> typed = persistence.findByCreator(operative.type(), operative.id(), operative.controller()).stream()
                .filter(HistoryService::isErasable)
                .filter(entry -> !defaultText.test(entry.getData()))
                .map(HistoryEntry::getId).toList();
        int count = typed.isEmpty() ? 0
                : persistence.replaceTexts(typed, HistoryEntry.ERASED_DATA, OffsetDateTime.now(clock));
        log.info("Erased the texts of the owner in the history of a deleted operative. operative={}, count={}",
                operative.id(), count);
        return count;
    }

    /**
     * Locks the user profile of the caller and an operative until the end of the transaction, as the
     * {@link HistoryRecorder} does for the entries of the events, so that a deletion or a purge that starts now finds the
     * manual entry of the caller. One that already runs is waited for.
     *
     * @param operative the operative as the caller found it.
     * @param caller    the user who adds a manual entry.
     * @return {@code true} if the entry would bring something back: the user profile of the caller was purged, or the
     *         operative was deleted meanwhile and the caller is its owner, whose texts the deletion erased, or may add
     *         no entry to a deleted operative.
     */
    boolean erasedFor(final Operative operative, final OperativeCaller caller) {
        // First the profile, then the operative: the purge locks them in the same order.
        if (caller.profileId() != null && !persistence.lockProfiles(Set.of(caller.profileId())).isEmpty()) {
            return true;
        }
        return persistence.lockErasedOperative(operative.getId(), operative.getVersion())
                && (caller.owns(operative.getOwner())
                || !OperativeVisibility.canAddHistory(operative.pseudonymize(clock), caller));
    }

    /**
     * Whether the deletion of an operative may erase the text of an entry. The one place for exceptions: entries that
     * are kept as legal evidence, such as granting or withdrawing a consent, stay.
     */
    private static boolean isErasable(final HistoryEntry entry) {
        return !entry.isLegal() && !HistoryEntry.ERASED_DATA.equals(entry.getData());
    }

    /** Recognises the default texts of the entries of an operative that name its owner as their creator (ADR-053). */
    private Predicate<String> defaultTexts() {
        Set<String> fixed = OPERATIVE_ACTIONS.stream().map(action -> defaultText(HistoryOwnerType.OPERATIVE, action))
                .collect(Collectors.toSet());
        List<Pattern> registrations = REGISTRATION_ACTIONS.stream()
                .flatMap(action -> Stream.of(HistoryOwnerType.BRIEFING, HistoryOwnerType.REPORT)
                        .map(type -> registrationText(action, type)))
                .toList();
        return text -> fixed.contains(text) || registrations.stream().anyMatch(known -> known.matcher(text).matches());
    }

    private Pattern registrationText(final HistoryAction action, final HistoryOwnerType type) {
        String text = texts.text(action.operativeKey(), texts.text("history.owner." + type.getSlug()), ID_MARK);
        return Pattern.compile(Arrays.stream(text.split(ID_MARK, -1)).map(Pattern::quote)
                .collect(Collectors.joining(ID_PATTERN)));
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
            violations.addAll(HistoryEntry.violationsOf("data", data));
        }
        if (!violations.isEmpty()) {
            log.info("History entry not added: data is invalid. owner={}, errors={}", owner, violations);
            throw InvalidOperativeException.of(violations);
        }

        HistoryEntry result = persistence.append(
                HistoryEntry.of(owner.type(), owner.id(), caller.profileId(), type, data.strip(), clock));
        events.publish(new HistoryEntryAdded(owner.type(), owner.id(), caller.profileId()));
        log.info("History entry added. owner={}, entry={}, type={}, caller={}",
                owner, result.getId(), type, caller.logId());
        return result;
    }
}

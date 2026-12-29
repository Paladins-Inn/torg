/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.ImageUrlPolicy;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * Use cases for reading and changing operatives. The faction (tenant) is an explicit parameter of the tenant-scoped
 * methods; an operative of another faction is reported as not found.
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Slf4j
@RequiredArgsConstructor
public class OperativeService implements OperativeQuery, OperativeCommand {
    @NonNull
    private final OperativePersistencePort persistence;
    @NonNull
    private final CatalogReferencePort catalog;
    /** The rules of the portrait, which is a title image (ADR-042). */
    @NonNull
    private final TitleImages titleImages;
    @NonNull
    private final OperativeNamingPolicy namingPolicy;
    @NonNull
    private final OperativeProfilePolicy profilePolicy;
    /** The manual entries of the history and the erasure of the texts of the owner (ADR-053). */
    @NonNull
    private final HistoryService history;
    /** The domain events of the changes; their listener writes the history (ADR-053). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<Operative> findById(final UUID id) {
        log.debug("Loading operative. id={}", id);
        Optional<Operative> result = persistence.findById(id);
        log.debug("Loaded operative. id={}, found={}", id, result.isPresent());
        return result;
    }

    @Override
    public Optional<Operative> findById(final String faction, final UUID id) {
        return findById(id).filter(operative -> faction.equals(operative.getFaction()));
    }

    @Override
    public Optional<Operative> findByIdForRequest(final UUID id, final String requestedFaction) {
        // The stored operative determines the tenant; a request naming another faction gets no hint that it exists.
        Optional<Operative> result = findById(id)
                .filter(operative -> catalog.isKnownFaction(operative.getFaction()))
                .filter(operative -> requestedFaction == null || requestedFaction.equals(operative.getFaction()));
        log.debug("Resolved operative of the request. operative={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Optional<Operative> findActiveById(final UUID id) {
        return findById(id).filter(operative -> !operative.isRetired());
    }

    @Override
    public List<Operative> findByOwner(final UUID owner) {
        log.debug("Loading operatives of owner. owner={}", owner);
        List<Operative> result = persistence.findByOwner(owner);
        log.debug("Loaded operatives of owner. owner={}, count={}", owner, result.size());
        return result;
    }

    @Override
    public Page<Operative> findByOwner(final UUID owner, final PageRequest request) {
        log.debug("Loading page of operatives of owner. owner={}, page={}, size={}",
                owner, request.page(), request.size());
        Page<Operative> result = persistence.findByOwner(owner, request);
        log.debug("Loaded page of operatives of owner. owner={}, page={}/{}, total={}",
                owner, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Page<Operative> findByOwner(final String faction, final UUID owner, final PageRequest request) {
        log.debug("Loading page of operatives of owner. faction={}, owner={}, page={}, size={}",
                faction, owner, request.page(), request.size());
        Page<Operative> result = persistence.findByOwner(faction, owner, request);
        log.debug("Loaded page of operatives of owner. faction={}, owner={}, page={}/{}, total={}",
                faction, owner, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Page<Operative> findAll(final PageRequest request) {
        log.debug("Loading page of operatives. page={}, size={}", request.page(), request.size());
        Page<Operative> result = persistence.findAll(request);
        log.debug("Loaded page of operatives. page={}/{}, total={}",
                result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Page<Operative> search(final String faction, final OperativeFilter filter, final PageRequest request) {
        log.debug("Searching operatives. faction={}, page={}, size={}", faction, request.page(), request.size());
        Page<Operative> result = persistence.search(faction, filter, request);
        log.debug("Searched operatives. faction={}, page={}/{}, total={}",
                faction, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Operative newOperative(final UUID owner) {
        log.debug("Preparing new operative. owner={}", owner);
        return Operative.newFor(owner, clock);
    }

    @Override
    public Operative newOperative(final String faction, final UUID owner) {
        log.debug("Preparing new operative. faction={}, owner={}", faction, owner);
        return Operative.newFor(faction, owner, clock);
    }

    @Override
    public Operative save(final Operative operative, final OperativeCaller caller) {
        log.debug("Saving operative. operative={}, caller={}", operative.getId(), caller.logId());
        return store(operative.getFaction(), false, operative, storedOf(operative), null, caller);
    }

    @Override
    public Operative save(final String faction, final Operative operative, final OperativeCaller caller) {
        return save(faction, operative, null, caller);
    }

    @Override
    public Operative save(
            final String faction, final Operative operative, final String historyEntry, final OperativeCaller caller) {
        log.debug("Saving operative. faction={}, operative={}, caller={}", faction, operative.getId(), caller.logId());

        if (!catalog.isKnownFaction(faction)) {
            log.info("Operative not saved: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }

        Optional<Operative> stored = storedOf(operative);
        if (stored.isPresent() && !faction.equals(stored.get().getFaction())) {
            // Same reaction as for a missing operative: no hint that the id exists in another faction.
            log.info("Operative not saved: belongs to another faction. faction={}, operative={}",
                    faction, operative.getId());
            throw new OperativeNotFoundException(faction, operative.getId());
        }

        if (stored.isEmpty() && catalog.isWithdrawnFaction(faction)) {
            // The Torg Codex deleted the faction; only its present operatives stay in it (ADR-043).
            log.info("Operative not saved: withdrawn faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }

        return store(faction, true, operative, stored, historyEntry, caller);
    }

    private Optional<Operative> storedOf(final Operative operative) {
        return Optional.ofNullable(operative.getId()).flatMap(persistence::findById);
    }

    private Operative store(
            final String faction,
            final boolean tenantScoped,
            final Operative operative,
            final Optional<Operative> stored,
            final String historyEntry,
            final OperativeCaller caller
    ) {
        // Ownership is checked against the submitted data and, for existing operatives, against the stored record,
        // so a foreign operative can not be changed by submitting its id with the caller's own profile as owner.
        authorize(operative, caller, OperativeVisibility::canEdit);
        stored.ifPresent(original -> {
            authorize(original, caller, OperativeVisibility::canEdit);
            refuseFrozen(original, caller);
            checkVersion(operative, original);
        });

        Operative built = withId(stored
                .map(original -> caller.isPrivileged() ? privilegedUpdate(operative, original)
                        : playerUpdate(operative, original))
                .orElseGet(() -> createFor(faction, operative, caller)));
        // An uploaded portrait is stored in its one canonical spelling (ADR-042).
        Operative toSave = built.toBuilder().portraitUrl(ImageUrlPolicy.canonical(built.getPortraitUrl())).build();

        List<Violation> violations = new ArrayList<>(namingPolicy.violationsOf(toSave));
        namingPolicy.reservedNameViolation(toSave.getName(), stored.map(Operative::getName).orElse(null))
                .ifPresent(violations::add);
        violations.addAll(profilePolicy.violationsOf(toSave));
        // A deleted cosm cannot be chosen, but an operative that has it keeps it (ADR-043).
        if (tenantScoped && toSave.getCosm() != null && !catalog.isKnownCosm(toSave.getCosm())
                && stored.map(Operative::getCosm).filter(toSave.getCosm()::equals).isEmpty()) {
            violations.add(Violation.of("cosm", Violation.UNKNOWN_COSM, toSave.getCosm()));
        }
        if (violations.stream().noneMatch(violation -> "name".equals(violation.field()))
                && nameTaken(toSave, stored)) {
            violations.add(Violation.of("name", Violation.NAME_TAKEN));
        }
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Operative not saved: data is invalid. operative={}, errors={}", operative.getId(), violations);
            throw InvalidOperativeException.of(violations);
        }

        // The entry of the change is stored in the transaction of the change (ADR-053).
        HistoryAction action = stored.isPresent() ? HistoryAction.MODIFIED : HistoryAction.CREATED;
        Operative result = persistence.save(toSave);
        publish(action == HistoryAction.CREATED ? DcisChange.CREATED : DcisChange.UPDATED, result,
                HistoryOwner.of(toSave), action, historyEntry, caller);
        // A replaced upload goes only if no data object uses it anymore, on behalf of the owner of the operative.
        stored.ifPresent(original -> titleImages.dropReplaced(original.getPortraitUrl(),
                toSave.getPortraitUrl(), original.getOwner()));
        log.info("Operative saved. operative={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    /**
     * The name is unique among the operatives of the owner, retired ones included (unique constraint of the database).
     * An unchanged name of a stored operative is no conflict with itself.
     */
    private boolean nameTaken(final Operative toSave, final Optional<Operative> stored) {
        // The owner of a stored operative never changes by saving it, so the name decides.
        if (toSave.getOwner() == null || stored.map(Operative::getName).filter(toSave.getName()::equals).isPresent()) {
            return false;
        }
        return persistence.existsByOwnerAndName(toSave.getOwner(), toSave.getName(), toSave.getId());
    }

    /**
     * The version the user opened has to be the stored one (optimistic locking, to-do 37). Without a version, for
     * example from the REST API, the stored version read by this use case counts; the persistence compares it again
     * when it saves, so a change of another user in between is refused as well.
     */
    private static void checkVersion(final Operative operative, final Operative stored) {
        if (operative.getVersion() != null && !operative.getVersion().equals(stored.getVersion())) {
            log.info("Operative not saved: changed by another user. operative={}, expected={}, actual={}",
                    stored.getId(), operative.getVersion(), stored.getVersion());
            throw new ConcurrentChangeException(HistoryOwnerType.OPERATIVE, stored.getId(), operative.getVersion(),
                    stored.getVersion());
        }
    }

    /** Privileged callers change everything except faction, owner, and consent (and the lifecycle timestamps). */
    private static Operative privilegedUpdate(final Operative operative, final Operative stored) {
        return operative.toBuilder()
                .version(stored.getVersion())
                .newsConsent(stored.getNewsConsent())
                .faction(stored.getFaction())
                .owner(stored.getOwner())
                .ownerSince(stored.getOwnerSince())
                .created(stored.getCreated())
                .deleted(stored.getDeleted())
                .build();
    }

    /** Players may only change name, description, cosm, occupation and portrait of existing operatives. */
    private static Operative playerUpdate(final Operative operative, final Operative stored) {
        log.debug("Player may only change the profile of an existing operative. operative={}", operative.getId());
        return stored.toBuilder()
                .name(operative.getName())
                .description(operative.getDescription())
                .cosm(operative.getCosm())
                .occupation(operative.getOccupation())
                .portraitUrl(operative.getPortraitUrl())
                .build();
    }

    /**
     * New operatives belong to the faction. New operatives of players start without XP, money, and Delphi Council notes
     * and belong to the user profile of the player.
     */
    private static Operative createFor(
            final String faction, final Operative operative, final OperativeCaller caller) {
        // A new operative has no stored version yet, and its owner has not consented to the naming (ADR-041).
        Operative.OperativeBuilder builder = operative.toBuilder().faction(faction).version(null).newsConsent(null)
                .ownerSince(operative.getOwner() == null ? null : operative.getCreated());
        if (caller.isPrivileged()) {
            return builder.build();
        }

        log.debug("Player creates a new operative. operative={}", operative.getId());
        return builder
                .owner(caller.profileId())
                .ownerSince(operative.getCreated())
                .xp(0)
                .money(0)
                .notes(null)
                .build();
    }

    @Override
    public Operative retire(final Operative operative, final OperativeCaller caller) {
        log.debug("Retiring operative. operative={}, caller={}", operative.getId(), caller.logId());

        // Retire the stored state, not submitted data, so no other changes can be smuggled in.
        Operative target = storedOf(operative).orElse(operative);
        return retireStored(target, caller);
    }

    @Override
    public Operative retire(final String faction, final UUID id, final OperativeCaller caller) {
        log.debug("Retiring operative. faction={}, operative={}, caller={}", faction, id, caller.logId());
        return retireStored(require(faction, id), caller);
    }

    private Operative retireStored(final Operative operative, final OperativeCaller caller) {
        authorize(operative, caller, OperativeVisibility::canRetire);
        refuseFrozen(operative, caller);
        Operative target = withId(operative);

        Operative result = persistence.save(target.retire(clock));
        publish(DcisChange.DELETED, result, HistoryOwner.of(target), HistoryAction.RETIRED, null, caller);
        log.info("Operative retired. operative={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    @Override
    public Operative reactivate(final String faction, final UUID id, final OperativeCaller caller) {
        log.debug("Reactivating operative. faction={}, operative={}, caller={}", faction, id, caller.logId());
        Operative stored = require(faction, id);
        // The reactivation is the one change that a frozen (pseudonymized and retired) operative accepts (ADR-041).
        authorize(stored, caller, OperativeVisibility::canReactivate);
        if (!stored.isRetired()) {
            log.info("Operative not reactivated: already active. operative={}, caller={}", id, caller.logId());
            return stored;
        }

        // A retired operative is a deleted entry, so its reactivation writes the entry of a restore (ADR-053). A
        // pseudonymized operative becomes a normal operative of its owner again, with its pseudonym (ADR-041).
        Operative result = persistence.save(stored.reactivate(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller);
        log.info("Operative reactivated. operative={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    @Override
    public Operative pseudonymize(final String faction, final UUID id, final OperativeCaller caller) {
        log.debug("Pseudonymizing operative. faction={}, operative={}, caller={}", faction, id, caller.logId());
        return pseudonymizeStored(require(faction, id), caller);
    }

    @Override
    public void delete(final Operative operative, final OperativeCaller caller) {
        log.debug("Deleting operative. operative={}, caller={}", operative.getId(), caller.logId());

        Optional<Operative> stored = storedOf(operative);
        if (stored.isEmpty()) {
            log.info("Operative not deleted: not found. operative={}", operative.getId());
            return;
        }

        pseudonymizeStored(stored.get(), caller);
    }

    private Operative pseudonymizeStored(final Operative target, final OperativeCaller caller) {
        authorize(target, caller, OperativeVisibility::canDelete);
        refuseFrozen(target, caller);

        // Only the data of the operative is pseudonymized: the owner and the history entries stay (ADR-041, ADR-053).
        Operative result = persistence.save(target.pseudonymize(clock));
        // The texts that the owner typed may name the old data. Their erasure belongs to this transaction: no event.
        history.eraseTypedTexts(HistoryOwner.of(target));
        // A pseudonymized operative is published as updated with its pseudonymized state (ADR-041, event catalogue).
        events.publish(NewsConsentHistory.withEnd(
                event(DcisChange.UPDATED, result, HistoryOwner.of(result), HistoryAction.DELETED, null, caller), target,
                NewsConsentChange.ENDED_BY_DELETION));
        titleImages.dropReplaced(target.getPortraitUrl(), null, target.getOwner());
        log.info("Operative pseudonymized. operative={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final Operative changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(event(change, changed, owner, action, text, caller));
    }

    private static OperativeEvent event(
            final DcisChange change, final Operative changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        return new OperativeEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action)));
    }

    @Override
    public HistoryEntry addHistory(
            final Operative operative, final HistoryType type, final String data, final OperativeCaller caller) {
        log.debug("Adding history entry to operative. operative={}, type={}, caller={}",
                operative.getId(), type, caller.logId());
        Operative stored = storedOf(operative).orElseThrow(() -> {
            log.info("Operative not found. faction={}, operative={}", operative.getFaction(), operative.getId());
            return new OperativeNotFoundException(operative.getFaction(), operative.getId());
        });
        // Callers without any manual type get the refusal of the history (403); the frozen state only matters for the
        // others (ADR-041).
        if (!history.allowedTypes(caller).isEmpty() && !OperativeVisibility.canAddHistory(stored, caller)) {
            log.info("History entry denied: the operative is frozen. operative={}, caller={}",
                    stored.getId(), caller.logId());
            throw new OperativePseudonymizedException(stored.getFaction(), stored.getId());
        }
        if (!history.allowedTypes(caller).isEmpty() && history.erasedFor(stored, caller)) {
            log.info("History entry denied: the operative was deleted at the same moment. operative={}, caller={}",
                    stored.getId(), caller.logId());
            throw new OperativePseudonymizedException(stored.getFaction(), stored.getId());
        }
        return history.add(HistoryOwner.of(stored), type, data, caller);
    }

    private Operative require(final String faction, final UUID id) {
        return findById(faction, id).orElseThrow(() -> {
            log.info("Operative not found. faction={}, operative={}", faction, id);
            return new OperativeNotFoundException(faction, id);
        });
    }

    /**
     * The history entry names its operative, so an operative gets its id before it is stored (the persistence would
     * assign one otherwise).
     */
    private static Operative withId(final Operative operative) {
        return operative.getId() != null ? operative : operative.toBuilder().id(UUID.randomUUID()).build();
    }

    // The rule is the one of the action, from OperativeVisibility (ADR-041).
    private static void authorize(final Operative operative, final OperativeCaller caller,
                                  final BiPredicate<Operative, OperativeCaller> rule) {
        if (!rule.test(operative, caller)) {
            log.info("Operative access denied: the rule of the action does not allow the caller. caller={}, "
                    + "operative={}", caller.logId(), operative.getId());
            throw new OperativeAccessDeniedException(caller.logId(), operative.getId());
        }
    }

    /**
     * A frozen operative (pseudonymized and retired) accepts no change but its reactivation and the manual history
     * entries of ADMIN, JUDGE, and ORGA, so its data stays pseudonymized and {@link Operative#isFrozen()} stays reliable
     * (ADR-041).
     */
    private static void refuseFrozen(final Operative stored, final OperativeCaller caller) {
        if (stored.isFrozen()) {
            log.info("Operative not changed: pseudonymized and retired. operative={}, caller={}",
                    stored.getId(), caller.logId());
            throw new OperativePseudonymizedException(stored.getFaction(), stored.getId());
        }
    }
}

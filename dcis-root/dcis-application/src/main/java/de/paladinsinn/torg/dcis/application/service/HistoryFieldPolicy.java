/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort.RecordedChange;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Which changed fields of a data object a reader sees in the comparison of a history entry (ADR-053, ADR-066): the same ones
 * that the reader sees on the page of the data object. Every rule names the fields that it shows, so a new field stays hidden
 * until somebody decides about it.
 *
 * <ul>
 *     <li>Notes, owner, and consent of an operative follow {@link OperativeVisibility}. The present owner does not see the
 *     owner in the entries from before the own time, and never another profile than its own (ADR-041).</li>
 *     <li>The cosm, the system name, and the description of a faction are hidden from every reader while the Torg Codex hides
 *     the value that it sent earlier (ADR-043).</li>
 *     <li>The source of an imported image of a faction is visible to {@code ORGA} and {@code ADMIN} (ADR-042).</li>
 *     <li>The teams show the operatives and their status to every reader; the consents and the personal ratings only to the
 *     managers, the commander, and the owner of the operative. A debrief shows other operatives to nobody else.</li>
 *     <li>Everybody but the managers sees a mission or a note to operatives only from its publication on: neither a change
 *     before it nor the unpublished values before the change that published it.</li>
 * </ul>
 *
 * @param owner    the data object; its controller is its commander or owner.
 * @param entry    the history entry.
 * @param caller   the reader.
 * @param since    the time since which the caller controls the data object as its owner; {@code null} without a limit.
 * @param operatives the ids of the operatives of the caller.
 */
record HistoryFieldPolicy(HistoryOwner owner, HistoryEntry entry, OperativeCaller caller, OffsetDateTime since,
                          Set<UUID> operatives) {
    private static final Map<HistoryOwnerType, Set<String>> VISIBLE = Map.of(
            HistoryOwnerType.OPERATIVE, Set.of("name", "faction", "cosm", "occupation", "portraitUrl", "xp",
                    "description", "deleted"),
            HistoryOwnerType.FACTION, Set.of("slug", "name", "cosm", "systemName", "description", "logo", "favicon",
                    "symbol", "withdrawn", "deleted"),
            HistoryOwnerType.CAMPAIGN, Set.of("slug", "name", "shortDescription", "ced", "factions", "deleted"),
            HistoryOwnerType.MISSION, Set.of("name", "ced", "description", "factions", "start", "period", "published",
                    "driveThruUrl", "successCriteria", "goodSuccessCriteria", "outstandingSuccessCriteria", "imageUrl",
                    "deleted"),
            HistoryOwnerType.BRIEFING, Set.of("mission", "faction", "ced", "date", "timeZone", "location", "maxOperatives",
                    "reservedPlaces", "team", "deleted"),
            HistoryOwnerType.DEBRIEF, Set.of("briefing", "ced", "success", "description", "team", "deleted"),
            HistoryOwnerType.REPORT, Set.of("name", "faction", "ced", "date", "success", "imageUrl", "team",
                    "deleted"),
            HistoryOwnerType.NOTE_TO_OPERATIVE, Set.of("name", "factions", "description", "ced", "publishDate", "start",
                    "period", "imageUrl", "deleted"),
            HistoryOwnerType.ARBITRATION, Set.of("name", "subjectType", "subjectId", "subjectFirst", "subjectSecond",
                    "claim", "judgment", "judge", "startedBy", "parties", "blocklist", "deleted"));
    private static final Set<String> IMAGES = Set.of("logo", "favicon", "symbol");
    private static final Set<String> CONSENT = Set.of("newsConsentSince", "newsConsentDeclaration");
    private static final String OPERATIVE = "operative";

    /**
     * @param change the recorded change with every field.
     * @return the changes that the reader sees.
     */
    List<Change> visible(final RecordedChange change) {
        boolean manager = MissionVisibility.canManage(caller);
        String publication = switch (owner.type()) {
            case MISSION -> "published";
            case NOTE_TO_OPERATIVE -> "publishDate";
            default -> null;
        };
        if (!manager && publication != null && !isPublished(change.state().get(publication))) {
            return List.of();
        }
        // The change of the publication itself published the data object: its former values were never public.
        boolean hidesBefore = !manager && publication != null && change.changes().stream()
                .anyMatch(field -> field.field().equals(publication) && !isPublished(field.before()));
        return change.changes().stream().filter(this::sees).map(field -> reduced(field, change.created()))
                .map(field -> hidesBefore ? new Change(field.field(), null, field.after(), true) : field)
                .filter(field -> !Objects.equals(field.before(), field.after())).toList();
    }

    /** A mission has a flag, a note to operatives a time. */
    private boolean isPublished(final Object value) {
        return Boolean.TRUE.equals(value)
                || value instanceof OffsetDateTime time && !time.isAfter(entry.getCreated());
    }

    private boolean sees(final Change change) {
        String field = change.field();
        if (owner.withheld().contains(field)) {
            return false;
        }
        return VISIBLE.getOrDefault(owner.type(), Set.of()).contains(field) || switch (owner.type()) {
            case OPERATIVE -> "notes".equals(field) && caller.isPrivileged() || seesOwner(field);
            case NOTE_TO_OPERATIVE -> "internalNote".equals(field) && NoteToOperativesVisibility.seesAll(caller);
            case REPORT -> "note".equals(field) && MissionVisibility.canManage(caller);
            default -> false;
        };
    }

    private boolean seesOwner(final String field) {
        boolean all = seesEveryOwner();
        boolean own = caller.owns(owner.controller());
        return CONSENT.contains(field) && (all || own)
                || "owner".equals(field) && (all || own && (since == null || !entry.getCreated().isBefore(since)));
    }

    private boolean seesEveryOwner() {
        return caller.roles().stream().anyMatch(OperativeVisibility.SEE_OWNER_ROLES::contains);
    }

    /** An owner sees only itself as owner, never the former one in the entry of the assignment. */
    private Object ownId(final Object profile) {
        return profile instanceof UUID id && caller.owns(id) ? id : null;
    }

    /** Removes the parts of embedded values that the reader does not see. */
    private Change reduced(final Change change, final boolean created) {
        UnaryOperator<Map<String, Object>> rule = null;
        if ("owner".equals(change.field()) && !seesEveryOwner()) {
            Object before = ownId(change.before());
            // Always hidden, also without a former owner: the reader does not learn whether there was one.
            return new Change(change.field(), before, ownId(change.after()), before == null && !created);
        }
        if ("team".equals(change.field()) && !caller.owns(owner.controller()) && !MissionVisibility.canManage(caller)) {
            rule = this::member;
        } else if (IMAGES.contains(change.field()) && !caller.isPrivileged()) {
            rule = image -> without(image, "sourceUrl");
        } else if ("blocklist".equals(change.field()) && !ArbitrationVisibility.readsAll(caller)) {
            rule = block -> without(block, "addedBy");
        }
        return rule == null ? change : new Change(change.field(), apply(rule, change.before()),
                apply(rule, change.after()));
    }

    private Map<String, Object> member(final Map<String, Object> member) {
        if (operatives.contains(member.get(OPERATIVE))) {
            return member;
        }
        if (owner.type() == HistoryOwnerType.DEBRIEF) {
            return null;
        }
        Map<String, Object> result = new TreeMap<>(member);
        result.keySet().retainAll(Set.of(OPERATIVE, "status"));
        return result;
    }

    private static Map<String, Object> without(final Map<String, Object> value, final String key) {
        Map<String, Object> result = new TreeMap<>(value);
        result.remove(key);
        return result.values().stream().allMatch(Objects::isNull) ? null : result;
    }

    @SuppressWarnings("unchecked") // the change log gives embedded values as maps with their field names
    private static Object apply(final UnaryOperator<Map<String, Object>> rule, final Object value) {
        if (value instanceof Collection<?> values) {
            List<Object> kept = values.stream().map(item -> apply(rule, item)).filter(Objects::nonNull).toList();
            return kept.isEmpty() ? null : kept;
        }
        return value == null ? null : rule.apply((Map<String, Object>) value);
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.dcis.web.model.ArbitrationActions;
import de.paladinsinn.torg.dcis.web.model.ArbitrationBlockView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationDetailView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormInput;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationListView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationPartyView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationRow;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Builds the view models of the arbitration pages (ADR-060) and reads the submitted forms. Every action that the user
 * may not take stays out of the model ({@link ArbitrationVisibility}); the use cases check every action again. The
 * names of deactivated user profiles are unknown, so the pages show a neutral text instead.
 */
@Component
@RequiredArgsConstructor
public class ArbitrationViewMapper {
    /** Arbitrations per list page, as in the other lists of the DCIS. */
    public static final int PAGE_SIZE = DcisViewMapper.PAGE_SIZE;
    /** The field of the parties in the violations; a party role names {@code parties[<id>].role}. */
    static final String PARTIES = "parties";
    /** The inputs of the start and edit form by the names of the fields. */
    private static final Map<String, String> FIELD_IDS = Map.of("name", "arb-name", "claim", "arb-claim-input",
            PARTIES, "arb-parties", "historyEntry", "arb-history-entry");
    /** The inputs of the forms of the detail page by the names of the fields. */
    private static final Map<String, String> DETAIL_FIELD_IDS = Map.of("judgment", "arb-judgment-input",
            "judge", "arb-judge-select", "blocklist", "arb-block-second", "historyEntry", "arb-conclude-history");

    private final MessageLocalizer t;
    /** The times in the time zone of the user (ADR-044). */
    private final UserTime time;

    /**
     * @param frame  the layout data.
     * @param filter the active filter.
     * @param tiles  whether the arbitrations are shown as tiles.
     * @param page   the arbitrations of the page (zero based).
     * @param caller the reader.
     * @return the list page.
     */
    public ArbitrationListView list(final Frame frame, final ArbitrationFilter filter, final boolean tiles,
                                    final Page<Arbitration> page, final OperativeCaller caller) {
        List<ArbitrationRow> rows = page.content().stream()
                .map(arbitration -> new ArbitrationRow(url(frame, arbitration.getId()), arbitration.getName(),
                        subject(arbitration.getSubject()), status(arbitration), statusCss(arbitration),
                        judge(arbitration), time.dateTime(arbitration.getCreated()), arbitration.isDeleted()))
                .toList();
        return new ArbitrationListView(frame, rows, tiles, filter.includeConcluded(), filter.includeDeleted(),
                DeletedEntries.mayInclude(caller), frame.url(Frame.ARBITRATIONS), pageUrl(frame, filter, false, 1),
                pageUrl(frame, filter, true, 1), Paging.of(page, number -> pageUrl(frame, filter, tiles, number)));
    }

    private static String pageUrl(final Frame frame, final ArbitrationFilter filter, final boolean tiles,
                                  final int page) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(frame.url(Frame.ARBITRATIONS));
        if (filter.includeConcluded()) {
            builder.queryParam("includeConcluded", true);
        }
        if (filter.includeDeleted()) {
            builder.queryParam("includeDeleted", true);
        }
        if (tiles) {
            builder.queryParam("view", "tiles");
        }
        return builder.queryParam("page", page).toUriString();
    }

    /**
     * @param frame         the layout data.
     * @param arbitration   the arbitration.
     * @param caller        the reader.
     * @param judges        the active judges an admin may choose; ignored for every other reader.
     * @param mayStart      tells whether the reader may start an arbitration about a subject
     *                      ({@code ArbitrationQuery#mayStart}).
     * @param judgmentInput the judgment to show again after a rejected change; {@code null} for the stored one.
     * @param errors        the translated errors of a rejected change.
     * @return the detail page.
     */
    public ArbitrationDetailView detail(final Frame frame, final Arbitration arbitration, final OperativeCaller caller,
                                        final List<UserProfile> judges, final Predicate<ArbitrationSubject> mayStart,
                                        final String judgmentInput, final List<String> errors) {
        String base = url(frame, arbitration.getId());
        boolean deleted = arbitration.isDeleted();
        boolean edits = ArbitrationVisibility.canEdit(arbitration, caller);
        boolean admin = ArbitrationVisibility.canDeleteOrAssign(caller);
        // Conflict of interest: a judge who is a party never changes the blocklist; an admin always may.
        boolean blocks = !deleted && ArbitrationVisibility.canManageBlocklist(caller)
                && (admin || !arbitration.isParty(caller.profileId()));
        boolean assigns = admin && !deleted && !arbitration.isConcluded();
        Map<UUID, String> participants = ArbitrationVisibility.participantNames(arbitration, caller);
        Map<UUID, String> names = partyNames(arbitration);
        List<ArbitrationBlockView> blocklist = arbitration.getBlocklist().stream()
                .sorted(Comparator.comparing(ArbitrationBlock::first).thenComparing(ArbitrationBlock::second))
                .map(block -> {
                    ArbitrationSubject entry = ArbitrationSubject.blocklistEntry(arbitration.getId(), block.first(),
                            block.second());
                    return new ArbitrationBlockView(block.first().toString(), block.second().toString(),
                            nameOf(names, block.first()), nameOf(names, block.second()), blocks,
                            !deleted && mayStart.test(entry) ? startUrl(frame, entry) : null);
                })
                .toList();
        ArbitrationSubject challenge = ArbitrationSubject.judge(arbitration.getId());
        ArbitrationActions actions = new ArbitrationActions(
                edits && !deleted ? base + "/edit" : null,
                edits && !deleted ? base + "/conclude" : null,
                admin && !deleted ? base + "/delete" : null,
                edits && deleted ? base + "/restore" : null,
                assigns ? base + "/judge" : null,
                blocks ? base + "/blocklist" : null,
                blocks ? base + "/blocklist/remove" : null,
                base + "/history",
                !deleted && arbitration.getJudge() != null && mayStart.test(challenge)
                        ? startUrl(frame, challenge) : null);
        List<Option> judgeOptions = assigns ? judges.stream()
                .map(judge -> new Option(judge.getId().toString(), judge.getName(),
                        judge.getId().equals(arbitration.getJudge())))
                .toList() : List.of();
        List<Option> partyOptions = blocks ? names.entrySet().stream()
                .map(entry -> new Option(entry.getKey().toString(), entry.getValue(), false))
                .toList() : List.of();
        return new ArbitrationDetailView(frame, arbitration.getId().toString(),
                new ArbitrationShown(arbitration.getClaim(), arbitration.partyIds(), arbitration.getJudgment()),
                arbitration.getJudge() == null ? null : arbitration.getJudge().toString(),
                arbitration.getName(), status(arbitration), statusCss(arbitration), subject(arbitration.getSubject()),
                subjectUrl(frame, arbitration.getSubject()), profileName(arbitration.getStartedByName()),
                time.dateTime(arbitration.getCreated()), time.dateTime(arbitration.getModified()),
                deleted ? time.dateTime(arbitration.getDeleted()) : null, arbitration.getClaim(),
                arbitration.isConcluded() ? arbitration.getJudgment() : null,
                judge(arbitration),
                parties(arbitration, participants), blocklist, actions, judgeOptions, partyOptions,
                judgmentInput != null ? judgmentInput : blank(arbitration.getJudgment()),
                judgmentInput != null && errors != null && !errors.isEmpty(), errors);
    }

    /**
     * @param frame   the layout data.
     * @param subject the subject of the new arbitration.
     * @param input   the submitted fields to show again; {@code null} for an empty form.
     * @param invalid the rejection of the use case; {@code null} for none.
     * @return the start form.
     */
    public ArbitrationFormView startForm(final Frame frame, final ArbitrationSubject subject,
                                         final ArbitrationFormInput input, final InvalidDataException invalid) {
        String subjectUrl = subjectUrl(frame, subject);
        return new ArbitrationFormView(frame, false, null, null, frame.url(Frame.ARBITRATIONS + "/new"),
                subjectUrl, null, subject(subject), subjectUrl,
                subject.type().name(), subject.id().toString(), text(subject.first()), text(subject.second()),
                input == null ? "" : blank(input.name()), input == null ? "" : blank(input.claim()),
                input == null ? "" : blank(input.historyEntry()), List.of(), List.of(), List.of(),
                errors(invalid), invalidFields(invalid));
    }

    /**
     * @param frame       the layout data.
     * @param arbitration the stored arbitration.
     * @param candidates  the active user profiles that may become a party.
     * @param input       the submitted fields to show again; {@code null} for the stored arbitration.
     * @param invalid     the rejection of the use case; {@code null} for none.
     * @return the edit form.
     */
    public ArbitrationFormView editForm(final Frame frame, final Arbitration arbitration,
                                        final List<UserProfile> candidates, final ArbitrationFormInput input,
                                        final InvalidDataException invalid) {
        String base = url(frame, arbitration.getId());
        Map<UUID, String> names = new LinkedHashMap<>();
        candidates.forEach(profile -> names.put(profile.getId(), profile.getName()));
        names.putAll(partyNames(arbitration));
        List<ArbitrationParty> shown = input == null ? sortedParties(arbitration) : partiesOf(input);
        Set<UUID> partyIds = new LinkedHashSet<>();
        List<ArbitrationPartyView> parties = new ArrayList<>();
        for (ArbitrationParty party : shown) {
            partyIds.add(party.getProfile());
            parties.add(new ArbitrationPartyView(party.getProfile().toString(), nameOf(names, party.getProfile()),
                    role(party.getRole()), roleOptions(party.getRole(), true)));
        }
        List<Option> candidateOptions = new ArrayList<>();
        candidateOptions.add(new Option("", t.text("arbitration.form.party.choose"), true));
        candidates.stream().filter(profile -> !partyIds.contains(profile.getId()))
                .filter(profile -> !profile.getId().equals(arbitration.getJudge()))
                .forEach(profile -> candidateOptions.add(new Option(profile.getId().toString(), profile.getName(),
                        false)));
        // A rejected form keeps the judgment that it showed at first, so a conclusion in the meantime is still detected.
        return new ArbitrationFormView(frame, true, arbitration.getId().toString(),
                input == null ? arbitration.getJudgment() : input.shownJudgment(), base + "/edit", base, base + "/history",
                subject(arbitration.getSubject()),
                subjectUrl(frame, arbitration.getSubject()), null, null, null, null,
                input == null ? arbitration.getName() : blank(input.name()),
                input == null ? arbitration.getClaim() : blank(input.claim()),
                input == null ? "" : blank(input.historyEntry()), parties, candidateOptions,
                roleOptions(ArbitrationPartyRole.WITNESS, false), errors(invalid), invalidFields(invalid));
    }

    /**
     * @param type   the submitted type of the subject.
     * @param id     the submitted id of the subject.
     * @param first  the submitted first user of a blocklist entry.
     * @param second the submitted second user of a blocklist entry.
     * @return the subject; empty if a value is malformed or the subject is incomplete.
     */
    public static Optional<ArbitrationSubject> subjectOf(final String type, final String id, final String first,
                                                         final String second) {
        Optional<ArbitrationSubjectType> subjectType = Arrays.stream(ArbitrationSubjectType.values())
                .filter(value -> value.name().equalsIgnoreCase(type)).findFirst();
        Optional<UUID> subjectId = uuid(id);
        if (subjectType.isEmpty() || subjectId.isEmpty()) {
            return Optional.empty();
        }
        ArbitrationSubject subject = new ArbitrationSubject(subjectType.get(), subjectId.get(),
                subjectType.get() == ArbitrationSubjectType.BLOCKLIST_ENTRY ? uuid(first).orElse(null) : null,
                subjectType.get() == ArbitrationSubjectType.BLOCKLIST_ENTRY ? uuid(second).orElse(null) : null);
        return subject.isComplete() ? Optional.of(subject) : Optional.empty();
    }

    /**
     * @param input   the submitted start form.
     * @param subject the subject of the new arbitration.
     * @return the draft for the use case: name, claim, and subject.
     */
    public static Arbitration draft(final ArbitrationFormInput input, final ArbitrationSubject subject) {
        return Arbitration.builder().name(strip(input.name())).claim(strip(input.claim())).subject(subject).build();
    }

    /**
     * @param input  the submitted edit form.
     * @param stored the stored arbitration.
     * @return the changes for the use case: name, claim, and the parties.
     */
    public static Arbitration changes(final ArbitrationFormInput input, final Arbitration stored) {
        return stored.toBuilder().name(strip(input.name())).claim(strip(input.claim()))
                .clearParties().parties(partiesOf(input)).build();
    }

    /**
     * @param input the submitted edit form.
     * @return the parties and the judgment that the form showed; it lists each party, also one that the user removes.
     */
    public static ArbitrationShown shown(final ArbitrationFormInput input) {
        return new ArbitrationShown(null, input.parties().stream().map(ArbitrationViewMapper::uuid)
                .flatMap(Optional::stream).collect(Collectors.toSet()), input.shownJudgment());
    }

    /**
     * Reads the parties of the edit form: a blank role removes a party, the new party joins with its role. A
     * malformed id is left out; an unknown role is missing, so the use case names the party in its violation.
     */
    private static List<ArbitrationParty> partiesOf(final ArbitrationFormInput input) {
        Map<UUID, ArbitrationParty> result = new LinkedHashMap<>();
        List<String> ids = input.parties();
        List<String> roles = input.partyRoles();
        for (int index = 0; index < ids.size(); index++) {
            String role = index < roles.size() ? roles.get(index) : null;
            if (role == null || role.isBlank()) {
                continue;
            }
            uuid(ids.get(index)).ifPresent(profile -> result.putIfAbsent(profile,
                    ArbitrationParty.of(profile, partyRole(role))));
        }
        uuid(input.newParty()).ifPresent(profile -> result.putIfAbsent(profile,
                ArbitrationParty.of(profile, partyRole(input.newPartyRole()))));
        return List.copyOf(result.values());
    }

    private static ArbitrationPartyRole partyRole(final String role) {
        return Arrays.stream(ArbitrationPartyRole.values()).filter(value -> value.name().equalsIgnoreCase(role))
                .findFirst().orElse(null);
    }

    /**
     * @param value a submitted id.
     * @return the id; empty if the value is blank or no UUID.
     */
    static Optional<UUID> uuid(final String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value.strip()));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    /**
     * @param invalid the rejection of the use case; {@code null} for none.
     * @return the translated messages of the violations.
     */
    public List<String> errors(final InvalidDataException invalid) {
        return invalid == null ? List.of() : invalid.violationCodes().stream()
                .map(violation -> ViolationMessages.message(violation, t)).toList();
    }

    /**
     * @param invalid the rejection of the use case.
     * @return the errors at the fields of the start and edit form (A11Y-16): name, claim, history entry, the parties
     *         as a group, and the role of one party.
     */
    public FormErrors fieldErrors(final InvalidDataException invalid) {
        FormErrors errors = new FormErrors(new ArrayList<>(), ArbitrationViewMapper::fieldId);
        errors.addAll(invalid.violationCodes(), t);
        return errors;
    }

    /**
     * @param invalid the rejection of the use case.
     * @return the errors at the fields of the forms of the detail page (A11Y-16): judgment, judge, and blocklist.
     */
    public FormErrors detailFieldErrors(final InvalidDataException invalid) {
        FormErrors errors = new FormErrors(new ArrayList<>(), DETAIL_FIELD_IDS);
        errors.addAll(invalid.violationCodes(), t);
        return errors;
    }

    private static String fieldId(final String field) {
        if (field.startsWith(PARTIES + "[")) {
            return "arb-party-" + field.substring(PARTIES.length() + 1, field.indexOf(']'));
        }
        return FIELD_IDS.get(field);
    }

    private static Set<String> invalidFields(final InvalidDataException invalid) {
        if (invalid == null) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (Violation violation : invalid.violationCodes()) {
            String field = violation.field() == null ? "" : violation.field();
            result.add(field.startsWith(PARTIES) ? PARTIES : field);
        }
        return result;
    }

    /**
     * @param frame   the layout data.
     * @param subject the subject of the new arbitration.
     * @return the start form of an arbitration about the subject, the target of the buttons "Request arbitration".
     */
    public static String startUrl(final Frame frame, final ArbitrationSubject subject) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(frame.url(Frame.ARBITRATIONS + "/new"))
                .queryParam("type", subject.type().name()).queryParam("id", subject.id());
        if (subject.type() == ArbitrationSubjectType.BLOCKLIST_ENTRY) {
            builder.queryParam("first", subject.first()).queryParam("second", subject.second());
        }
        return builder.toUriString();
    }

    private List<ArbitrationPartyView> parties(final Arbitration arbitration, final Map<UUID, String> names) {
        return sortedParties(arbitration).stream()
                .map(party -> new ArbitrationPartyView(party.getProfile().toString(), nameOf(names, party.getProfile()),
                        role(party.getRole()), List.of()))
                .toList();
    }

    /** The parties in a stable order: by role, then by id. */
    private static List<ArbitrationParty> sortedParties(final Arbitration arbitration) {
        return arbitration.getParties().stream()
                .sorted(Comparator.comparing(ArbitrationParty::getRole,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ArbitrationParty::getProfile))
                .toList();
    }

    /** The names of the parties in the order of {@link #sortedParties}; a deactivated profile has the neutral text. */
    private Map<UUID, String> partyNames(final Arbitration arbitration) {
        Map<UUID, String> result = new LinkedHashMap<>();
        sortedParties(arbitration).forEach(party -> result.put(party.getProfile(), profileName(party.getName())));
        return result;
    }

    private String nameOf(final Map<UUID, String> names, final UUID profile) {
        String name = names.get(profile);
        return name != null ? name : profileName(null);
    }

    private List<Option> roleOptions(final ArbitrationPartyRole selected, final boolean removable) {
        List<Option> result = new ArrayList<>();
        if (removable) {
            result.add(new Option("", t.text("arbitration.form.party.remove"), false));
        }
        Arrays.stream(ArbitrationPartyRole.values())
                .forEach(role -> result.add(new Option(role.name(), role(role), role == selected)));
        return result;
    }

    private String role(final ArbitrationPartyRole role) {
        return role == null ? t.text("arbitration.role.none")
                : t.text("arbitration.role." + role.name().toLowerCase(Locale.ROOT));
    }

    private String subject(final ArbitrationSubject subject) {
        return t.text("arbitration.subject." + subject.type().name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    private static String subjectUrl(final Frame frame, final ArbitrationSubject subject) {
        return switch (subject.type()) {
            case DEBRIEF -> frame.debriefUrl(subject.id());
            case REPORT -> frame.url(Frame.REPORTS + "/" + subject.id());
            case JUDGE, BLOCKLIST_ENTRY -> url(frame, subject.id());
        };
    }

    private String status(final Arbitration arbitration) {
        return t.text("arbitration.status." + statusKey(arbitration));
    }

    private static String statusKey(final Arbitration arbitration) {
        if (arbitration.isDeleted()) {
            return "deleted";
        }
        return arbitration.isConcluded() ? "concluded" : "active";
    }

    private static String statusCss(final Arbitration arbitration) {
        return switch (statusKey(arbitration)) {
            case "deleted" -> "text-bg-secondary";
            case "concluded" -> "text-bg-success";
            default -> "text-bg-primary";
        };
    }

    private String judge(final Arbitration arbitration) {
        if (arbitration.getJudge() == null) {
            return t.text("arbitration.judge.none");
        }
        return profileName(arbitration.getJudgeName());
    }

    /** The name of a user profile; a deactivated profile has no name, so the page shows a neutral text. */
    private String profileName(final String name) {
        return name == null || name.isBlank() ? t.text("arbitration.profile.unknown") : name;
    }

    private static String url(final Frame frame, final UUID id) {
        return frame.url(Frame.ARBITRATIONS + "/" + id);
    }

    private static String text(final UUID value) {
        return value == null ? null : value.toString();
    }

    private static String blank(final String value) {
        return value == null ? "" : value;
    }

    private static String strip(final String value) {
        return value == null ? null : value.strip();
    }
}

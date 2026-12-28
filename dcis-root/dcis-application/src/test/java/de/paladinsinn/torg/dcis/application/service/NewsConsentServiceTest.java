/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentDeclarationChangedException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentHoldChanged;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentRepetitionPlanned;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentRepetition;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The consent of the handler to the naming of an operative in Core Earth News (ADR-041): the scenarios of
 * {@code operative-news-consent.feature} with the use cases that begin and end it. All data is synthetic.
 */
class NewsConsentServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T08:00:00Z");
    private static final String FACTION = "syn-alpha";
    private static final String VERSION = "2026-12-28";
    private static final NewsConsentGrant CONFIRMED = new NewsConsentGrant(VERSION, "de", true);
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-4000-8000-0000000000c2");
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"), ADMIN_ID);
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"), UUID.randomUUID());

    private final MovingClock clock = new MovingClock();
    private final NewsConsentFixture ports = new NewsConsentFixture();
    private final Map<UUID, Operative> stored = new HashMap<>();
    private final Map<UUID, UserProfile> known = new HashMap<>();
    private final List<DcisEvent> events = new ArrayList<>();
    private final OperativePersistencePort operatives = mock(OperativePersistencePort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private final TitleImages images = new TitleImages(mock(OperativePortraitPort.class), mock(ImageReferencePort.class));
    private final NewsConsentRepetition repetition = new NewsConsentRepetition(Duration.ofHours(2), Duration.ofHours(24));
    private final NewsConsentRecorder recorder = new NewsConsentRecorder(ports, ports, repetition, clock);
    private final NewsConsentService service = new NewsConsentService(operatives, profiles, ports, ports, this::publish,
            clock);
    private final NewsConsentEvidenceService evidences = new NewsConsentEvidenceService(ports, this::publish, clock);
    private final NewsConsentRepeatService repeats = new NewsConsentRepeatService(ports, operatives, repetition,
            this::publish, clock);
    private final OperativeOwnerService owners = new OperativeOwnerService(operatives, profiles, images, this::publish,
            clock);
    private OperativeService commands;
    private UserProfile handler;
    private OperativeCaller owner;
    private Operative operative;

    /** A clock that the test moves on. */
    private static final class MovingClock extends Clock {
        private Instant now = NOW;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** Like the adapter: the listener of the evidences runs in the transaction of the change. */
    private void publish(final DcisEvent event) {
        events.add(event);
        if (event instanceof OperativeEvent changed) {
            recorder.record(changed);
        }
    }

    @BeforeEach
    void setUp() {
        when(operatives.findById(any())).thenAnswer(call -> Optional.ofNullable(stored.get(call.<UUID>getArgument(0))));
        when(operatives.findByOwner(any(UUID.class))).thenAnswer(call -> stored.values().stream()
                .filter(found -> found.isOwnedBy(call.getArgument(0))).toList());
        when(operatives.save(any())).thenAnswer(call -> {
            Operative saved = call.getArgument(0);
            stored.put(saved.getId(), saved);
            return saved;
        });
        when(profiles.findById(any())).thenAnswer(call -> Optional.ofNullable(known.get(call.<UUID>getArgument(0))));
        when(catalog.isKnownFaction(FACTION)).thenReturn(true);
        when(catalog.isKnownCosm("core-earth")).thenReturn(true);
        HistoryPersistencePort history = mock(HistoryPersistencePort.class);
        HistoryTextPort texts = (key, arguments) -> key;
        commands = new OperativeService(operatives, catalog, images, new OperativeNamingPolicy(),
                new OperativeProfilePolicy(), new HistoryService(history, texts, clock, this::publish), this::publish,
                clock);
        handler = profile("handler");
        owner = new OperativeCaller("syn-handler", Set.of("HANDLER"), handler.getId());
        operative = Operative.newFor(FACTION, handler.getId(), clock).toBuilder().name("Syn Runner")
                .description("Syn text").build();
        stored.put(operative.getId(), operative);
    }

    private UserProfile profile(final String name) {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid", "sub-" + name, "syn-" + name,
                "SYN " + name, name + "@example.invalid", EnumSet.of(UserRole.HANDLER), clock);
        known.put(profile.getId(), profile);
        return profile;
    }

    private Operative present() {
        return stored.get(operative.getId());
    }

    private void grant() {
        service.grant(FACTION, operative.getId(), CONFIRMED, owner);
    }

    private OperativeEvent last() {
        return (OperativeEvent) events.getLast();
    }

    /** The legal entry of the last event, as key and creator. */
    private String legal() {
        List<EventHistoryEntry> entries = last().history().entries().stream().filter(EventHistoryEntry::legal).toList();
        assertThat(entries).hasSize(1);
        assertThat(entries.getFirst().visibility()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entries.getFirst().replaceable()).isFalse();
        assertThat(entries.getFirst().ownerId()).isEqualTo(operative.getId());
        return entries.getFirst().textKey().replace("history.news-consent.", "");
    }

    @Test
    void theHandlerConsentsWithTheDeclaration() {
        grant();
        assertThat(present().getNewsConsent().declaration()).isEqualTo(VERSION);
        assertThat(present().getNewsConsent().since()).isEqualTo(NOW.atOffset(ZoneOffset.UTC));
        assertThat(legal()).isEqualTo("granted");
        assertThat(last().history().actor()).isEqualTo(handler.getId());
        assertThat(last().history().entries().getFirst().arguments()).containsExactly(VERSION);
        assertThat(ports.all()).singleElement().satisfies(evidence -> {
            assertThat(evidence.getOperative()).isEqualTo(operative.getId());
            assertThat(evidence.getProfile()).isEqualTo(handler.getId());
            assertThat(evidence.getGranted()).isEqualTo(NOW.atOffset(ZoneOffset.UTC));
            assertThat(evidence.getEnded()).isNull();
            assertThat(evidence.getDeclaration()).isEqualTo(VERSION);
            assertThat(evidence.getLanguage()).isEqualTo("de");
            assertThat(evidence.getHandlerName()).isEqualTo("SYN handler");
            assertThat(evidence.getHandlerEmail()).isEqualTo("handler@example.invalid");
        });
        assertThat(ports.plans).containsKey(operative.getId());
    }

    @Test
    void aProfileWithoutANameIsNamedByItsUserName() {
        known.put(handler.getId(), handler.toBuilder().name(null).email(null).build());
        grant();
        assertThat(ports.all().getFirst().getHandlerName()).isEqualTo("syn-handler");
        assertThat(ports.all().getFirst().getHandlerEmail()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"2026-12-28, de, false, newsConsentConfirmed", ", de, true, newsConsentDeclaration",
            "' ', de, true, newsConsentDeclaration", "2026-12-28, xx, true, newsConsentLanguage",
            "2026-12-28, , true, newsConsentLanguage"})
    void withoutTheDeclarationThereIsNoConsent(final String version, final String language, final boolean confirmed,
                                               final String field) {
        NewsConsentGrant grant = new NewsConsentGrant(version, language, confirmed);
        assertThatThrownBy(() -> service.grant(FACTION, operative.getId(), grant, owner))
                .isInstanceOfSatisfying(InvalidOperativeException.class, invalid ->
                        assertThat(invalid.violationCodes()).extracting(Violation::field).containsExactly(field));
        assertNothingHappened();
    }

    private void assertNothingHappened() {
        assertThat(present().hasNewsConsent()).isFalse();
        assertThat(events).isEmpty();
        assertThat(ports.evidences).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"ADMIN", "ORGA", "JUDGE", "HANDLER", "COMMANDER"})
    void nobodyConsentsForTheHandler(final String role) {
        OperativeCaller other = new OperativeCaller("syn-other", Set.of(role), UUID.randomUUID());
        assertThatThrownBy(() -> service.grant(FACTION, operative.getId(), CONFIRMED, other))
                .isInstanceOf(OperativeAccessDeniedException.class);
        stored.put(operative.getId(), operative.toBuilder().owner(null).build());
        assertThatThrownBy(() -> service.grant(FACTION, operative.getId(), CONFIRMED, other))
                .as("nobody owns it").isInstanceOf(OperativeAccessDeniedException.class);
        assertNothingHappened();
    }

    @Test
    void aDeletedAClosedAndAnUnknownObjectAreRefused() {
        stored.put(operative.getId(), operative.pseudonymize(clock));
        assertThatThrownBy(this::grant).isInstanceOf(OperativePseudonymizedException.class);
        assertThatThrownBy(() -> service.grant(FACTION, UUID.randomUUID(), CONFIRMED, owner))
                .isInstanceOf(OperativeNotFoundException.class);
        assertThatThrownBy(() -> service.withdraw("other", operative.getId(), false, owner))
                .isInstanceOf(OperativeNotFoundException.class);
        stored.put(operative.getId(), operative);
        ports.closedProfiles.add(handler.getId());
        assertThatThrownBy(this::grant).isInstanceOf(OperativeAccessDeniedException.class);
        ports.closedProfiles.clear();
        known.clear();
        assertThatThrownBy(this::grant).isInstanceOf(OperativeAccessDeniedException.class);
        assertNothingHappened();
    }

    @Test
    void theHandlerWithdraws() {
        grant();
        clock.now = NOW.plusSeconds(60);
        service.withdraw(FACTION, operative.getId(), false, owner);
        assertThat(present().hasNewsConsent()).isFalse();
        assertThat(legal()).isEqualTo("withdrawn");
        assertThat(ports.all()).singleElement().satisfies(evidence -> {
            assertThat(evidence.getGranted()).isEqualTo(NOW.atOffset(ZoneOffset.UTC));
            assertThat(evidence.getEnded()).isEqualTo(clock.now.atOffset(ZoneOffset.UTC));
        });
        assertThat(ports.plans.get(operative.getId()).changed()).isEqualTo(clock.now);
        service.grant(FACTION, operative.getId(), CONFIRMED, owner);
        assertThat(legal()).isEqualTo("granted");
        assertThat(ports.all()).as("an evidence of its own").hasSize(2);
        assertThat(ports.all().getFirst().getEnded()).isNotNull();
        assertThat(ports.all().getLast().getEnded()).isNull();
    }

    @Test
    void anAdminWithdrawsOnlyOnRequestOfTheHandler() {
        grant();
        assertThatThrownBy(() -> service.withdraw(FACTION, operative.getId(), false, ADMIN))
                .isInstanceOfSatisfying(InvalidOperativeException.class, invalid ->
                        assertThat(invalid.violationCodes()).extracting(Violation::field)
                                .containsExactly("newsConsentRequested"));
        assertThat(present().hasNewsConsent()).isTrue();
        service.withdraw(FACTION, operative.getId(), true, ADMIN);
        assertThat(legal()).isEqualTo("withdrawn-on-request");
        assertThat(last().history().actor()).isEqualTo(ADMIN_ID);
        for (String role : List.of("ORGA", "JUDGE", "HANDLER")) {
            OperativeCaller other = new OperativeCaller("syn-other", Set.of(role), UUID.randomUUID());
            assertThatThrownBy(() -> service.withdraw(FACTION, operative.getId(), true, other))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
    }

    @Test
    void theUsersWhoSeeTheOwnerSeeTheConsent() {
        assertThat(OperativeVisibility.canSeeNewsConsent(operative, owner)).isTrue();
        assertThat(OperativeVisibility.canSeeNewsConsent(operative, JUDGE)).isTrue();
        assertThat(OperativeVisibility.canSeeNewsConsent(operative, OperativeCaller.anonymous())).isFalse();
    }

    @Test
    void anAdminWhoIsTheHandlerActsAsTheHandler() {
        OperativeCaller both = new OperativeCaller("syn-handler", Set.of("ADMIN", "HANDLER"), handler.getId());
        service.grant(FACTION, operative.getId(), CONFIRMED, both);
        service.withdraw(FACTION, operative.getId(), false, both);
        assertThat(legal()).isEqualTo("withdrawn");
    }

    @Test
    void repeatingChangesNothing() {
        service.withdraw(FACTION, operative.getId(), false, owner);
        assertNothingHappened();
        grant();
        Operative before = present();
        grant();
        assertThat(present()).isSameAs(before);
        assertThat(events).hasSize(1);
        assertThat(ports.evidences).hasSize(1);
    }

    @Test
    void aNewVersionKeepsTheConsentUntilTheHandlerConfirmsIt() {
        grant();
        ports.version = "2027-06-01";
        assertThat(present().getNewsConsent().declaration()).isEqualTo(VERSION);
        assertThatThrownBy(this::grant).isInstanceOfSatisfying(NewsConsentDeclarationChangedException.class,
                changed -> assertThat(changed.getPresentVersion()).isEqualTo("2027-06-01"));
        clock.now = NOW.plusSeconds(60);
        service.grant(FACTION, operative.getId(), new NewsConsentGrant("2027-06-01", "en", true), owner);
        assertThat(present().getNewsConsent().declaration()).isEqualTo("2027-06-01");
        assertThat(legal()).isEqualTo("renewed");
        assertThat(ports.all()).extracting(NewsConsentEvidence::getDeclaration).containsExactly(VERSION, "2027-06-01");
        assertThat(ports.all().getFirst().getEnded()).isEqualTo(clock.now.atOffset(ZoneOffset.UTC));
    }

    @Test
    void theTextFollowsTheLanguageAndFallsBackToEnglish() {
        assertThat(service.presentDeclaration("de").language()).isEqualTo("de");
        assertThat(service.presentDeclaration("xx").language()).isEqualTo("en");
        assertThat(service.declaration(VERSION, "xx")).isEmpty();
        NewsConsentService empty = new NewsConsentService(operatives, profiles, ports, new NewsConsentFixture() {
            @Override
            public Optional<de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration> find(
                    final String wanted, final String language) {
                return Optional.empty();
            }
        }, this::publish, clock);
        assertThatThrownBy(() -> empty.presentDeclaration("en")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anAssignmentEndsTheConsent() {
        UserProfile next = profile("next");
        grant();
        assertThat(owners.assignOwner(FACTION, operative.getId(), handler.getId(), null, JUDGE).hasNewsConsent())
                .as("the present owner again").isTrue();
        owners.assignOwner(FACTION, operative.getId(), next.getId(), "Typed text", JUDGE);
        assertThat(present().hasNewsConsent()).isFalse();
        assertThat(legal()).isEqualTo("ended-by-assignment");
        assertThat(last().ownerChange()).isNotNull();
        assertThat(ports.all().getFirst().getEnded()).isNotNull();
        assertThatThrownBy(this::grant).as("the former handler").isInstanceOf(OperativeAccessDeniedException.class);
        owners.assignOwner(FACTION, operative.getId(), handler.getId(), null, JUDGE);
        assertThat(last().newsConsent()).as("no consent, no legal entry").isNull();
    }

    @Test
    void theDeletionEndsTheConsentAlsoAfterAReactivation() {
        grant();
        commands.pseudonymize(FACTION, operative.getId(), JUDGE);
        assertThat(legal()).isEqualTo("ended-by-deletion");
        assertThat(last().history().entries().getFirst().textKey()).as("the toast of the deletion")
                .isEqualTo("history.default.deleted");
        commands.reactivate(FACTION, operative.getId(), owner);
        assertThat(present().hasNewsConsent()).isFalse();
    }

    @Test
    void editingCreatingAndRetiringNeverChangeTheConsent() {
        Operative smuggled = operative.toBuilder().id(UUID.randomUUID()).name("Syn New").build()
                .grantNewsConsent(VERSION, clock);
        OperativeCaller orga = new OperativeCaller("syn-orga", Set.of("ORGA"), UUID.randomUUID());
        assertThat(commands.save(FACTION, smuggled, owner).hasNewsConsent()).isFalse();
        assertThat(commands.save(FACTION, smuggled.toBuilder().id(UUID.randomUUID()).build(), orga).hasNewsConsent())
                .isFalse();
        assertThat(commands.save(FACTION, operative.grantNewsConsent(VERSION, clock), orga).hasNewsConsent()).isFalse();
        grant();
        for (OperativeCaller caller : List.of(owner, orga)) {
            assertThat(commands.save(FACTION, present().toBuilder().newsConsent(null).build(), caller).hasNewsConsent())
                    .isTrue();
        }
        commands.retire(FACTION, operative.getId(), owner);
        assertThat(present().hasNewsConsent()).isTrue();
        service.withdraw(FACTION, operative.getId(), false, owner);
        assertThat(present().hasNewsConsent()).as("withdrawn while retired").isFalse();
    }

    @Test
    void theClosingOfTheAccountEndsEveryConsent() {
        Operative second = operative.toBuilder().id(UUID.randomUUID()).name("Syn Second").build();
        stored.put(second.getId(), second);
        grant();
        assertThat(service.endForClosedAccount(handler.getId(), ADMIN_ID)).isEqualTo(1);
        assertThat(present().hasNewsConsent()).isFalse();
        assertThat(legal()).isEqualTo("ended-by-closing");
        assertThat(last().history().actor()).isEqualTo(ADMIN_ID);
        assertThat(service.endForClosedAccount(handler.getId(), null)).isZero();
    }

    @Test
    void thePurgeEndsARemainingConsentWithoutACreatorAndKeepsTheEvidence() {
        grant();
        clock.now = Instant.parse("2030-03-15T03:30:00Z");
        ProfileReferencePort references = mock(ProfileReferencePort.class);
        when(references.release(any(), any(), any()))
                .thenReturn(new de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences(
                        0, 0, 0, 0, 0));
        new ProfilePurgeService(operatives, images, this::publish, references, clock)
                .pseudonymizeForPurge(handler.getId());
        assertThat(legal()).isEqualTo("ended-by-deletion");
        assertThat(last().history().actor()).isNull();
        assertThat(evidences.startRetention(handler.getId())).isEqualTo(1);
        UUID evidence = ports.all().getFirst().getId();
        assertThat(ports.all().getFirst().getDeleteAfter()).isEqualTo(OffsetDateTime.parse("2034-01-01T00:00:00Z"));
        clock.now = Instant.parse("2033-12-31T23:59:59Z");
        assertThat(evidences.findDue()).isEmpty();
        clock.now = Instant.parse("2034-01-01T03:45:00Z");
        evidences.setHold(evidence, true, ADMIN);
        assertThat(evidences.findDue()).as("held").isEmpty();
        assertThat(evidences.deleteDue(evidence)).isFalse();
        evidences.setHold(evidence, false, ADMIN);
        assertThat(evidences.findDue()).containsExactly(evidence);
        assertThat(evidences.deleteDue(evidence)).isTrue();
        assertThat(ports.evidences).isEmpty();
    }

    @Test
    void onlyAnAdminReadsAndHoldsTheEvidence() {
        grant();
        UUID evidence = ports.all().getFirst().getId();
        NewsConsentEvidenceFilter filter = new NewsConsentEvidenceFilter(operative.getId(), null);
        PageRequest page = new PageRequest(0, 20);
        assertThat(evidences.find(filter, page, ADMIN).content()).hasSize(1);
        for (OperativeCaller other : List.of(owner, JUDGE, OperativeCaller.anonymous(),
                new OperativeCaller("syn-orga", Set.of("ORGA"), UUID.randomUUID()))) {
            assertThatThrownBy(() -> evidences.find(filter, page, other))
                    .isInstanceOf(OperativeAccessDeniedException.class);
            assertThatThrownBy(() -> evidences.setHold(evidence, true, other))
                    .isInstanceOf(OperativeAccessDeniedException.class);
        }
        events.clear();
        evidences.setHold(evidence, true, ADMIN);
        evidences.setHold(evidence, true, ADMIN);
        assertThat(events).as("once").containsExactly(new NewsConsentHoldChanged(evidence, true, ADMIN_ID));
        assertThatThrownBy(() -> evidences.setHold(UUID.randomUUID(), true, ADMIN))
                .isInstanceOf(NewsConsentEvidenceNotFoundException.class);
    }

    @Test
    void withoutTheEvidenceNothingTakesPlace() {
        ports.failure = new IllegalStateException("synthetic failure");
        assertThatThrownBy(this::grant).isInstanceOf(LegalEntryNotWrittenException.class);
        ports.failure = null;
        stored.put(operative.getId(), operative);
        events.clear();
        grant();
        ports.failure = new IllegalStateException("synthetic failure");
        assertThatThrownBy(() -> service.withdraw(FACTION, operative.getId(), false, owner))
                .isInstanceOfSatisfying(LegalEntryNotWrittenException.class,
                        failed -> assertThat(failed.getOwnerId()).isEqualTo(operative.getId()));
    }

    @Test
    void aMissingEvidenceNeverPreventsTheEnd() {
        grant();
        ports.evidences.clear();
        service.withdraw(FACTION, operative.getId(), false, owner);
        assertThat(present().hasNewsConsent()).isFalse();
    }

    @Test
    void theEventIsSentAgainEveryTwoHoursForADayByOneReplica() {
        grant();
        assertThat(repeats.findDue()).isEmpty();
        assertThat(repeats.repeat(operative.getId())).as("not due").isFalse();
        int sent = 0;
        for (int hour = 1; hour <= 30; hour++) {
            clock.now = NOW.plus(Duration.ofHours(hour));
            events.clear();
            for (UUID due : repeats.findDue()) {
                assertThat(repeats.repeat(due)).isTrue();
                assertThat(repeats.repeat(due)).as("the other replica").isFalse();
                assertThat(last().history().entries()).as("no history").isEmpty();
                assertThat(last().newsConsent()).isNull();
                assertThat(last().operative().hasNewsConsent()).isTrue();
                sent++;
            }
        }
        assertThat(sent).isEqualTo(12);
        assertThat(ports.plans).isEmpty();
    }

    @Test
    void aRepetitionThatAnotherReplicaTookIsNotSent() {
        grant();
        clock.now = NOW.plus(Duration.ofHours(3));
        NewsConsentFixture taken = new NewsConsentFixture() {
            @Override
            public boolean take(final UUID id, final Instant due, final Instant next) {
                return false;
            }
        };
        taken.plans.putAll(ports.plans);
        events.clear();
        assertThat(new NewsConsentRepeatService(taken, operatives, repetition, this::publish, clock)
                .repeat(operative.getId())).isFalse();
        assertThat(events).isEmpty();
    }

    @Test
    void anUnchangedConsentIsNoBusinessOfTheRecorder() {
        commands.retire(FACTION, operative.getId(), owner);
        assertThat(ports.plans).isEmpty();
        assertThat(NewsConsentChange.values()).hasSize(7);
    }

    @Test
    void onlyAnAdminLetsEveryConsentBeSentAgain() {
        grant();
        clock.now = NOW.plus(Duration.ofDays(30));
        ports.plans.clear();
        ports.consented = Set.of(operative.getId());
        events.clear();
        for (OperativeCaller other : List.of(owner, JUDGE, OperativeCaller.anonymous(),
                new OperativeCaller("syn-orga", Set.of("ORGA"), UUID.randomUUID()))) {
            assertThatThrownBy(() -> repeats.repeatAll(other)).isInstanceOf(OperativeAccessDeniedException.class);
        }
        assertThat(ports.plans).isEmpty();
        assertThat(events).isEmpty();
        assertThat(repeats.repeatAll(ADMIN)).isEqualTo(1);
        assertThat(repeats.repeatAll(ADMIN)).as("idempotent").isEqualTo(1);
        assertThat(events).containsOnly(new NewsConsentRepetitionPlanned(1, ADMIN_ID));
        assertThat(repeats.findDue()).as("at once").containsExactly(operative.getId());
        assertThat(repeats.repeat(operative.getId())).isTrue();
        assertThat(ports.plans.get(operative.getId()).next()).isEqualTo(clock.now.plus(Duration.ofHours(2)));
        assertThat(ports.evidences).as("no consent changes").hasSize(1);
    }
}

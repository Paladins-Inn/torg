/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

/**
 * The history of the DCIS data objects apart from the actions (ADR-053), in the real application with PostgreSQL and a
 * pool with ONE connection: the ordinary entries follow the commit and never prevent the action; a legal entry joins the
 * transaction and stops it. The legal entry is synthetic: a listener of the test asks for it when a faction is created.
 */
@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=1",
    "spring.datasource.hikari.minimum-idle=1", "spring.datasource.hikari.connection-timeout=5000"})
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class, DcisHistoryDecouplingIT.Observers.class})
@ExtendWith(OutputCaptureExtension.class)
class DcisHistoryDecouplingIT {
    private static final String LEGAL_TEXT_KEY = "history.owner.faction";

    @Autowired
    private FactionCommand factions;
    @Autowired
    private FactionPersistencePort stored;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private DcisEventPort events;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private OperativeOwnerCommand owners;
    @Autowired
    private NewsConsentCommand consents;
    @Autowired
    private NewsConsentRepeatCommand repeat;
    @MockitoSpyBean
    private HistoryPersistencePort history;
    @Autowired
    private MeterRegistry meters;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Observers observers;

    private final List<UUID> factionIds = new ArrayList<>();
    private OperativeCaller admin;
    private UUID profile;

    @TestConfiguration(proxyBeanMethods = false)
    static class Observers {
        private final List<UserToastRequested> toasts = new ArrayList<>();
        private boolean legal;
        private boolean actionFails;

        @Bean
        Object historyObservers(final ObjectProvider<DcisEventPort> events) {
            return new Object() {
                @EventListener
                void on(final UserToastRequested toast) {
                    toasts.add(toast);
                }

                /** Runs after the other listeners, like a later step of the action. */
                @EventListener
                @Order
                void on(final FactionEvent event) {
                    if (legal) {
                        legal = false;
                        events.getObject().publish(new FactionEvent(DcisChange.NOTED, event.faction(), EventHistory.of(
                                event.history().actor(), "Text of the user", EventHistoryEntry.of(HistoryOwnerType.FACTION,
                                        event.faction().getId(), HistoryType.PRIVATE, LEGAL_TEXT_KEY, false).asLegal())));
                    }
                    if (actionFails) {
                        throw new IllegalStateException("The action of the test fails.");
                    }
                }
            };
        }
    }

    @BeforeEach
    void signIn() {
        String user = "it-history-" + UUID.randomUUID().toString().substring(0, 8);
        TestUserProfiles.TestUser test = TestUserProfiles.signIn(login, user, "ADMIN");
        profile = test.profileId();
        admin = test.caller("ADMIN");
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user,
                null, List.of(new UserProfileAuthority(profile))));
        observers.toasts.clear();
    }

    // The database is shared with the other tests, which count the factions.
    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        observers.legal = false;
        observers.actionFails = false;
        Mockito.reset(history);
        for (UUID faction : factionIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", faction);
            jdbc.update("DELETE FROM dcis_faction WHERE id = ?", faction);
        }
    }

    private static Faction faction() {
        return Faction.builder().slug("hi-" + UUID.randomUUID().toString().substring(0, 8))
                .name("Invented History Order").description("Invented faction.").cosm("core-earth").build();
    }

    private Faction create(final Faction faction) {
        Faction created = factions.create(faction, admin);
        factionIds.add(created.getId());
        return created;
    }

    private List<String> texts(final UUID owner) {
        return jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? ORDER BY created, id", String.class,
                owner);
    }

    private double missing(final String kind) {
        return meters.get(HistoryWriter.MISSING).tag(HistoryWriter.KIND, kind).counter().count();
    }

    private boolean exists(final Faction faction) {
        return stored.findBySlug(faction.getSlug()).isPresent();
    }

    @Test
    void theEntryIsThereWhenTheUseCaseReturns() {
        Faction created = create(faction());

        assertThat(texts(created.getId())).containsExactly("Created faction");
        assertThat(jdbc.queryForObject("SELECT creator_profile_id FROM history_entry WHERE owner_id = ?", UUID.class,
                created.getId())).isEqualTo(profile);
    }

    @Test
    void theActionStaysWhenTheHistoryFails(final CapturedOutput output) {
        double before = missing("faction");
        doThrow(new IllegalStateException("SYN secret")).when(history).append(any());

        Faction created = create(faction());

        assertThat(exists(created)).isTrue();
        assertThat(texts(created.getId())).isEmpty();
        assertThat(missing("faction")).isEqualTo(before + 1);
        assertThat(observers.toasts).contains(UserToastRequested.of(UserToastRequested.Severity.WARNING,
                HistoryWriter.TOAST));
        assertThat(output).contains("History entry not written. object=" + created.getId()
                + ", kind=faction, entry=history.default.created, attempts=3").doesNotContain("SYN secret");
    }

    @Test
    void aRepetitionSucceeds() {
        double before = missing("faction");
        doThrow(new IllegalStateException("once")).doCallRealMethod().when(history).append(any());

        assertThat(texts(create(faction()).getId())).containsExactly("Created faction");
        assertThat(missing("faction")).isEqualTo(before);
    }

    @Test
    void anActionThatIsRolledBackWritesNoEntry() {
        observers.actionFails = true;
        observers.legal = true;
        Faction refused = faction();

        assertThatThrownBy(() -> create(refused)).hasMessageContaining("action of the test");

        assertThat(exists(refused)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?", Integer.class,
                profile)).as("neither an ordinary nor a legal entry").isZero();
    }

    @Test
    void aLegalEntryIsPartOfTheAction() {
        observers.legal = true;

        Faction created = create(faction());

        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? AND legal", String.class,
                created.getId())).as("a fixed text, never the one of the user").containsExactly("faction");
        assertThat(texts(created.getId())).hasSize(2).contains("Created faction");
    }

    @Test
    void anActionWithoutItsLegalEntryDoesNotTakePlace() {
        observers.legal = true;
        doThrow(new IllegalStateException("synthetic failure")).when(history).append(argThat(HistoryEntry::isLegal));
        Faction refused = faction();

        assertThatThrownBy(() -> create(refused)).isInstanceOf(LegalEntryNotWrittenException.class);

        assertThat(exists(refused)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?", Integer.class,
                profile)).isZero();
        assertThat(observers.toasts).extracting(UserToastRequested::code).doesNotContain(HistoryWriter.TOAST);
    }

    @Test
    void theEntriesOfOneEventAndOfSeveralEventsKeepTheirOrder() {
        UUID mission = UUID.randomUUID();
        factionIds.add(mission);
        EventHistoryEntry[] entries = java.util.stream.Stream.of("operative", "faction", "mission", "report")
                .map(key -> EventHistoryEntry.of(HistoryOwnerType.MISSION, mission, HistoryType.PUBLIC,
                        "history.owner." + key, false)).toArray(EventHistoryEntry[]::new);
        OffsetDateTime before = OffsetDateTime.now().minusNanos(1_000_000);

        events.publish(new MissionEvent(DcisChange.NOTED, Mission.builder().id(mission).build(),
                EventHistory.of(null, null, entries)));
        events.publish(new MissionEvent(DcisChange.NOTED, Mission.builder().id(mission).build(),
                EventHistory.of(null, "Last text", EventHistoryEntry.of(HistoryOwnerType.MISSION, mission,
                        HistoryType.PUBLIC, "history.owner.mission", true))));

        assertThat(texts(mission)).containsExactly("operative", "faction", "mission", "report", "Last text");
        assertThat(jdbc.queryForObject("SELECT min(created) FROM history_entry WHERE owner_id = ?", OffsetDateTime.class,
                mission)).isBetween(before, OffsetDateTime.now().plusNanos(1_000_000));
    }

    @Test
    void nobodyActsWithATextThatTheDatabaseRefuses() {
        Faction refused = faction();

        assertThatThrownBy(() -> factions.create(refused, "Synthetic\u0000text", admin))
                .isInstanceOfSatisfying(InvalidFactionException.class, invalid -> assertThat(invalid.violationCodes())
                        .extracting(Violation::code).containsExactly(Violation.CHARACTERS));

        assertThat(exists(refused)).as("refused before the action").isFalse();
    }

    @Test
    void aRefusedTextThatPassesTheCheckStillLeavesTheEntry(final CapturedOutput output) {
        UUID mission = UUID.randomUUID();
        factionIds.add(mission);
        double before = meters.get(HistoryWriter.DEFAULTED).tag(HistoryWriter.KIND, "mission").counter().count();

        events.publish(new MissionEvent(DcisChange.NOTED, Mission.builder().id(mission).build(),
                EventHistory.of(profile, "Synthetic\u0000text", EventHistoryEntry.of(HistoryOwnerType.MISSION, mission,
                        HistoryType.PUBLIC, "history.owner.mission", true))));

        assertThat(texts(mission)).as("the default text").containsExactly("mission");
        assertThat(meters.get(HistoryWriter.DEFAULTED).tag(HistoryWriter.KIND, "mission").counter().count())
                .isEqualTo(before + 1);
        assertThat(output).contains("History entry written with its default text").contains("object=" + mission);
    }

    @Test
    void theHistoryOfAProfileNeverPreventsItsClosing() {
        assertThat(lifecycle.close(profile)).isTrue();

        assertThat(jdbc.queryForList("SELECT type FROM torg_user_profile_history WHERE user_profile_id = ?"
                + " ORDER BY created, id", String.class, profile)).containsExactly("CREATED", "CLOSED");
    }

    /** Operative news consent: "Without its legal entry, the action does not take place", and with it, it does. */
    @Test
    void theConsentAndItsLegalEntryStandOrFallTogether() {
        TestUserProfiles.TestUser handler = TestUserProfiles.signIn(login, "it-consent-"
                + UUID.randomUUID().toString().substring(0, 8), "HANDLER");
        OperativeCaller owner = handler.caller("HANDLER");
        UUID next = TestUserProfiles.signIn(login, "it-consent-next-" + UUID.randomUUID().toString().substring(0, 8),
                "HANDLER").profileId();
        Operative operative = operatives.save("delphi-council", operativeQuery.newOperative("delphi-council",
                handler.profileId()).toBuilder().name("Syn Consent").build(), owner);
        UUID id = operative.getId();
        factionIds.add(id);
        NewsConsentGrant grant = new NewsConsentGrant("2026-12-31", "en", true);

        failLegalEntries();
        assertNotWritten(() -> consents.grant("delphi-council", id, grant, owner));
        assertThat(consentOf(id)).isFalse();
        assertThat(evidencesOf(id)).isZero();
        Mockito.reset(history);
        consents.grant("delphi-council", id, grant, owner);
        assertThat(consentOf(id)).isTrue();

        failLegalEntries();
        String before = stateOf(id);
        assertNotWritten(() -> consents.withdraw("delphi-council", id, false, owner));
        assertNotWritten(() -> owners.assignOwner("delphi-council", id, next, null, admin));
        assertNotWritten(() -> operatives.pseudonymize("delphi-council", id, owner));
        assertNotWritten(() -> lifecycle.close(handler.profileId()));
        assertThat(stateOf(id)).as("nothing changed").isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT closed_at IS NULL FROM torg_user_profile WHERE id = ?", Boolean.class,
                handler.profileId())).as("the account stays open").isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_news_consent_evidence WHERE operative_id = ?"
                + " AND ended_at IS NULL", Integer.class, id)).isOne();

        Mockito.reset(history);
        assertThat(lifecycle.close(handler.profileId())).isTrue();
        assertThat(consentOf(id)).isFalse();
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? AND legal ORDER BY created",
                String.class, id)).containsExactly(
                        "Granted the consent to be named in Core Earth News, declaration 2026-12-31",
                        "Ended the consent to be named in Core Earth News: account of the handler closed");
        jdbc.update("UPDATE torg_user_profile SET purge_after = now() - interval '1 day' WHERE id = ?",
                handler.profileId());
        assertThat(lifecycle.purge(handler.profileId())).isTrue();
        assertThat(jdbc.queryForObject("SELECT delete_after > now() + interval '3 years' FROM dcis_news_consent_evidence"
                + " WHERE operative_id = ?", Boolean.class, id)).as("the evidence outlives the profile").isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_id = ? AND legal"
                + " AND creator_profile_id IS NULL", Integer.class, id)).as("only the creator goes").isEqualTo(2);
        assertThat(repeat.repeat(id)).as("not due yet").isFalse();
        jdbc.update("UPDATE dcis_news_consent_repeat SET next_at = now() - interval '1 minute',"
                + " changed_at = now() - interval '2 hours' WHERE operative_id = ?", id);
        assertThat(repeat.findDue()).contains(id);
        assertThat(repeat.repeat(id)).isTrue();
        assertThat(repeat.repeat(id)).isFalse();
        jdbc.update("DELETE FROM dcis_news_consent_evidence WHERE operative_id = ?", id);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", id);
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", id);
    }

    private void failLegalEntries() {
        doThrow(new IllegalStateException("synthetic failure")).when(history).append(argThat(HistoryEntry::isLegal));
    }

    private static void assertNotWritten(final org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(LegalEntryNotWrittenException.class);
    }

    private boolean consentOf(final UUID operative) {
        return operativeQuery.findById(operative).orElseThrow().hasNewsConsent();
    }

    private int evidencesOf(final UUID operative) {
        return jdbc.queryForObject("SELECT count(*) FROM dcis_news_consent_evidence WHERE operative_id = ?",
                Integer.class, operative);
    }

    private String stateOf(final UUID operative) {
        return jdbc.queryForObject("SELECT version || '|' || name || '|' || owner_profile_id || '|' || news_consent_since"
                + " FROM dcis_operative WHERE id = ?", String.class, operative);
    }
}

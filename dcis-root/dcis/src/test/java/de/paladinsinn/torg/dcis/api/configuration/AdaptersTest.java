/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.application.image.ImageService;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryEntries;
import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.application.service.PendingHistory;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdaptersTest {
    /** The id of the synthetic user profile of alice. */
    private static final UUID ALICE = UUID.fromString("90000000-0000-4000-8000-000000000001");
    /** The image queries of the tests that only delete images. */
    private static final ImageQuery QUERY = mock(ImageQuery.class);
    @Test
    void catalogDefaultsToTheDelphiCouncilAndCoreEarth() {
        FactionPersistencePort factions = mock(FactionPersistencePort.class);
        Faction seed = Faction.builder().id(UUID.randomUUID()).slug("delphi-council").name("Delphi Council").build();
        when(factions.findAllActive()).thenReturn(List.of(seed));
        when(factions.findBySlug("delphi-council")).thenReturn(Optional.of(seed));
        CatalogProperties properties = new CatalogProperties();
        PersistedCatalogReferenceAdapter catalog = new PersistedCatalogReferenceAdapter(factions, properties);

        assertThat(properties.getDefaultFaction()).isEqualTo("delphi-council");
        assertThat(catalog.factions()).containsExactly("delphi-council");
        assertThat(catalog.cosms()).containsExactly("core-earth");
        assertThat(catalog.isKnownFaction("delphi-council")).isTrue();
        assertThat(catalog.isKnownCosm("tharkold")).isFalse();
        // the cosms of the Torg Codex, in the order of the selection, with their Codex IDs
        assertThat(catalog.cosmIds()).containsExactly(
                java.util.Map.entry("core-earth", java.util.UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da")),
                java.util.Map.entry("aysle", java.util.UUID.fromString("6cf031c3-ab0a-4d12-9173-91d74f7c809f")),
                java.util.Map.entry("cyberpapacy", java.util.UUID.fromString("68e5839e-7687-4b9e-881f-efeb0a8aeed8")),
                java.util.Map.entry("living-land", java.util.UUID.fromString("07efcfee-4fb5-4b74-bb30-bf71c927e691")),
                java.util.Map.entry("nile-empire", java.util.UUID.fromString("db0a4833-3c91-46e3-b952-dca689018840")),
                java.util.Map.entry("orrorsh", java.util.UUID.fromString("af5b89f6-755a-4c5d-bc4b-f0d72251cdd1")),
                java.util.Map.entry("pan-pacifica", java.util.UUID.fromString("ac0f5890-cfe3-4a06-8b92-3b46d630544d")),
                java.util.Map.entry("tharkold", java.util.UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff")));
        assertThat(catalog.cosmId("tharkold")).contains(java.util.UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff"));
        assertThat(catalog.cosmId("universal")).isEmpty();
    }

    @Test
    void catalogIsConfigurable() {
        FactionPersistencePort factions = mock(FactionPersistencePort.class);
        when(factions.findAllActive()).thenReturn(List.of(
                Faction.builder().id(UUID.randomUUID()).slug("a").build(),
                Faction.builder().id(UUID.randomUUID()).slug("b").build()));
        CatalogProperties properties = new CatalogProperties();
        properties.setCosms(List.of("x"));
        PersistedCatalogReferenceAdapter catalog = new PersistedCatalogReferenceAdapter(factions, properties);

        assertThat(catalog.factions()).containsExactly("a", "b");
        assertThat(catalog.isKnownCosm("x")).isTrue();
    }

    @Test
    void catalogNamesTheFactionsByTheirStoredName() {
        FactionPersistencePort factions = mock(FactionPersistencePort.class);
        when(factions.findAllActive()).thenReturn(List.of(
                Faction.builder().id(UUID.randomUUID()).slug("a").name("Alpha Faction").build(),
                Faction.builder().id(UUID.randomUUID()).slug("b").name("Beta Faction").build()));
        PersistedCatalogReferenceAdapter catalog =
                new PersistedCatalogReferenceAdapter(factions, new CatalogProperties());

        assertThat(catalog.factionNames()).containsExactly(
                java.util.Map.entry("a", "Alpha Faction"), java.util.Map.entry("b", "Beta Faction"));
    }

    @Test
    void catalogKnowsOnlyTheFactionsOfTheTableThatAreNotDeleted() {
        FactionPersistencePort factions = mock(FactionPersistencePort.class);
        when(factions.findBySlug("syn-deleted")).thenReturn(Optional.of(Faction.builder().id(UUID.randomUUID())
                .slug("syn-deleted").deleted(java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC)).build()));
        when(factions.findBySlug("syn-unknown")).thenReturn(Optional.empty());
        PersistedCatalogReferenceAdapter catalog =
                new PersistedCatalogReferenceAdapter(factions, new CatalogProperties());

        assertThat(catalog.isKnownFaction("syn-deleted")).isFalse();
        assertThat(catalog.isKnownFaction("syn-unknown")).isFalse();
        assertThat(catalog.isKnownFaction(null)).isFalse();
    }

    @Test
    void catalogRequiresItsCollaborators() {
        FactionPersistencePort factions = mock(FactionPersistencePort.class);
        CatalogProperties properties = new CatalogProperties();

        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new PersistedCatalogReferenceAdapter(null, properties));
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new PersistedCatalogReferenceAdapter(factions, null));
    }

    @Test
    void historyTextsAreEnglishWhateverTheLanguageOfTheRequest() {
        EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter();

        for (Locale locale : List.of(Locale.GERMAN, Locale.UK, Locale.FRENCH, Locale.forLanguageTag("es-ES"))) {
            LocaleContextHolder.setLocale(locale);
            try {
                assertThat(texts.text("history.default.created", texts.text("history.owner.operative")))
                        .as(locale.toLanguageTag()).isEqualTo("Created operative");
                assertThat(texts.text("history.default.retired", texts.text("history.owner.operative")))
                        .as(locale.toLanguageTag()).isEqualTo("Retired operative");
            } finally {
                LocaleContextHolder.resetLocaleContext();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en-GB", "de", "de-DE", "fr", "es-ES", "it"})
    void theDefaultTextsOfTheHistoryServiceAreEnglishForEveryLanguageOfTheRequest(final String tag) {
        HistoryService service = new HistoryService(
                mock(HistoryPersistencePort.class), new EnglishHistoryTextAdapter(), Clock.systemUTC());

        LocaleContextHolder.setLocale(Locale.forLanguageTag(tag));
        try {
            assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.CREATED))
                    .isEqualTo("Created operative");
            assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.MODIFIED))
                    .isEqualTo("Modified operative");
            assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.DELETED))
                    .isEqualTo("Deleted operative");
            assertThat(service.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.RETIRED))
                    .isEqualTo("Retired operative");
            assertThat(service.defaultText(HistoryOwnerType.FACTION, HistoryAction.CREATED))
                    .isEqualTo("Created faction");
            assertThat(service.defaultText(HistoryOwnerType.FACTION, HistoryAction.MODIFIED))
                    .isEqualTo("Modified faction");
            assertThat(service.defaultText(HistoryOwnerType.FACTION, HistoryAction.DELETED))
                    .isEqualTo("Deleted faction");
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }
    }

    @ParameterizedTest
    @EnumSource(value = HistoryOwnerType.class,
            names = {"OPERATIVE", "FACTION", "MISSION", "BRIEFING", "DEBRIEF", "REPORT", "NOTE_TO_OPERATIVE"})
    void everyOwnerTypeWithCodeHasADisplayName(final HistoryOwnerType type) {
        EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter();
        String key = "history.owner." + type.getSlug();

        assertThat(texts.text(key)).as(key).isNotEqualTo(key).isNotBlank();
    }

    @ParameterizedTest
    @EnumSource(HistoryAction.class)
    void everyActionHasADefaultText(final HistoryAction action) {
        EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter();

        assertThat(texts.text(action.key(), "thing", "id")).as(action.key())
                .isNotEqualTo(action.key()).isNotBlank();
    }

    /** The entries of the event, stored as after the commit of its use case. */
    private static List<HistoryEntry> recorded(final HistoryRecorder recorder, final HistoryEvent event) {
        PendingHistory pending = recorder.record(event);
        return pending.store(pending.occurredAt());
    }

    @Test
    void theDefaultTextsOfTheCampaignObjectsNameTheTypeOrTheOperative() {
        HistoryService service = new HistoryService(
                mock(HistoryPersistencePort.class), new EnglishHistoryTextAdapter(), Clock.systemUTC());
        UUID operative = UUID.fromString("00000000-0000-0000-0000-000000000042");
        UUID commander = UUID.fromString("90000000-0000-4000-8000-000000000003");
        OperativeCaller caller = new OperativeCaller("commander1", Set.of("COMMANDER"), commander);
        HistoryOwner briefing = new HistoryOwner(HistoryOwnerType.BRIEFING, UUID.randomUUID(), commander);
        HistoryPersistencePort entries = mock(HistoryPersistencePort.class);
        org.mockito.Mockito.when(entries.append(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(call -> call.getArgument(0));
        HistoryRecorder recorder = new HistoryRecorder(entries, entry -> entry, new EnglishHistoryTextAdapter(),
                Clock.systemUTC());

        assertThat(service.defaultText(HistoryOwnerType.MISSION, HistoryAction.CREATED)).isEqualTo("Created mission");
        assertThat(service.defaultText(HistoryOwnerType.BRIEFING, HistoryAction.MODIFIED))
                .isEqualTo("Modified briefing");
        assertThat(service.defaultText(HistoryOwnerType.DEBRIEF, HistoryAction.DELETED)).isEqualTo("Deleted debrief");
        assertThat(service.defaultText(HistoryOwnerType.REPORT, HistoryAction.RESTORED)).isEqualTo("Restored report");
        assertThat(service.defaultText(HistoryOwnerType.NOTE_TO_OPERATIVE, HistoryAction.CREATED))
                .isEqualTo("Created note to operatives");
        assertThat(List.of(HistoryAction.REGISTERED, HistoryAction.CONFIRMED, HistoryAction.DECLINED,
                HistoryAction.UNREGISTERED, HistoryAction.DEBRIEFED).stream()
                .map(action -> recorded(recorder, new BriefingEvent(DcisChange.REGISTRATION_CHANGED,
                        Briefing.builder().id(briefing.id()).build(), EventHistory.of(caller.profileId(), null,
                                HistoryEntries.participation(briefing, action, operative)))).getFirst().getData()))
                .containsExactly(
                        "Registered operative " + operative,
                        "Confirmed operative " + operative,
                        "Declined operative " + operative,
                        "Unregistered operative " + operative,
                        "Debriefed operative " + operative);
    }

    @Test
    void theChangesOfTheDcisDataOfAProfileKeepTheirEnglishTexts() {
        UUID profile = UUID.fromString("90000000-0000-4000-8000-000000000004");
        HistoryRecorder recorder = new HistoryRecorder(mock(HistoryPersistencePort.class), entry -> entry,
                new EnglishHistoryTextAdapter(), Clock.systemUTC());
        de.paladinsinn.torg.dcis.domain.model.UserProfile changed =
                de.paladinsinn.torg.dcis.domain.model.UserProfile.builder().id(profile).build();

        assertThat(recorded(recorder, new UserProfileDataEvent(DcisChange.UPDATED, changed, EventHistory.of(profile,
                null, HistoryEntries.commanderFactions(profile, new java.util.TreeSet<>(Set.of("syn-beta",
                        "syn-alpha")), Set.of())))).getFirst().getData())
                .isEqualTo("Changed commander factions: added [syn-alpha, syn-beta]; removed []");
        assertThat(recorded(recorder, new UserProfileDataEvent(DcisChange.UPDATED, changed, EventHistory.of(profile,
                null, HistoryEntries.change(new HistoryOwner(HistoryOwnerType.USER_PROFILE, profile, profile),
                        HistoryAction.MODIFIED)))).getFirst().getData())
                .isEqualTo("Modified user profile");
    }

    @Test
    void historyTextsDoNotDependOnTheLocaleOfTheServer() {
        Locale server = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter();

            assertThat(texts.text("history.default.deleted", texts.text("history.owner.faction")))
                    .isEqualTo("Deleted faction");
        } finally {
            Locale.setDefault(server);
        }
    }

    @Test
    void aTranslatedFileNextToTheHistoryTextsIsNeverRead() {
        Locale server = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        LocaleContextHolder.setLocale(Locale.GERMAN);
        try {
            EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter("history-fixture/texts");

            assertThat(texts.text("history.default.created", "thing")).isEqualTo("Created thing");
        } finally {
            LocaleContextHolder.resetLocaleContext();
            Locale.setDefault(server);
        }
    }

    @Test
    void historyTextsFillThePlaceholdersLikeTheUiTexts() {
        EnglishHistoryTextAdapter texts = new EnglishHistoryTextAdapter("history-fixture/texts");

        assertThat(texts.text("history.default.created")).isEqualTo("Created ");
        assertThat(texts.text("history.default.created", (Object) null)).isEqualTo("Created ");
        assertThat(texts.text("history.default.created", "a $1 \\ b", "unused")).isEqualTo("Created a $1 \\ b");
        assertThat(texts.text("history.fixture.two", "a", "b")).isEqualTo("b and a, b");
        assertThat(texts.text("history.fixture.plain", "unused")).isEqualTo("No placeholder");
    }

    @Test
    void anUnknownHistoryTextIsItsKey() {
        assertThat(new EnglishHistoryTextAdapter().text("history.owner.unknown-type")).isEqualTo(
                "history.owner.unknown-type");
    }

    @Test
    void historyTextsRequireTheirFile() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new EnglishHistoryTextAdapter("history-fixture/none"))
                .isInstanceOf(MissingResourceException.class);
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new EnglishHistoryTextAdapter(null));
    }

    @Test
    void anUploadedImageBelongsOnlyToTheUserWhoUploadedIt() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        UUID own = UUID.randomUUID();
        UUID foreign = UUID.randomUUID();
        when(persistence.findById(own)).thenReturn(Optional.of(imageOf(own, "alice")));
        when(persistence.findById(foreign)).thenReturn(Optional.of(imageOf(foreign, "bob")));
        var service = imageService(persistence);
        ImageBackedPortraitAdapter adapter = new ImageBackedPortraitAdapter(service, profiles(), service);

        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("/images/" + own, ALICE)).isTrue();
        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("/images/" + foreign, ALICE)).isFalse();
        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("/images/" + UUID.randomUUID(), ALICE))
                .as("a missing image belongs to nobody").isFalse();
        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("https://example.org/a.png", ALICE)).isFalse();
        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("/images/" + own, null)).isFalse();
        org.assertj.core.api.Assertions.assertThat(adapter.isUploadedBy("/images/" + own,
                UUID.fromString("90000000-0000-4000-8000-0000000000ff"))).as("no profile owns nothing").isFalse();
    }

    @Test
    void uploadedPortraitsOfTheOwnerAreDeleted() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(imageOf(id, "alice")));

        new ImageBackedPortraitAdapter(imageService(persistence), profiles(), QUERY).delete("/images/" + id, ALICE);

        verify(persistence).deleteById(id);
    }

    @Test
    void foreignImagesEnteredAsPortraitAreNotDeleted() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(imageOf(id, "bob")));

        new ImageBackedPortraitAdapter(imageService(persistence), profiles(), QUERY).delete("/images/" + id, ALICE);

        verify(persistence, never()).deleteById(any());
    }

    @Test
    void portraitsAreDeletedAsTheUnprivilegedOwner() {
        ImageCommand images = mock(ImageCommand.class);
        UUID id = UUID.randomUUID();

        new ImageBackedPortraitAdapter(images, profiles(), QUERY).delete("/images/" + id, ALICE);

        // The user profile owns the image; the user name is transitional (ADR-042, ADR-056).
        verify(images).delete(id, new ImageCaller(ALICE.toString(), "alice", false));
    }

    @Test
    void aRefusedDeletionOfAForeignImageIsSwallowed() {
        ImageCommand images = mock(ImageCommand.class);
        UUID id = UUID.randomUUID();
        org.mockito.Mockito.doThrow(new ImageAccessDeniedException("synthetic: foreign image")).when(images).delete(any(), any());

        org.assertj.core.api.Assertions.assertThatNoException().isThrownBy(
                () -> new ImageBackedPortraitAdapter(images, profiles(), QUERY).delete("/images/" + id, ALICE));

        verify(images).delete(id, new ImageCaller(ALICE.toString(), "alice", false));
    }

    @Test
    void portraitsOfOperativesWithoutOwnerOrWithoutProfileAreNotDeleted() {
        ImageCommand images = mock(ImageCommand.class);
        UserProfilePersistencePort profiles = profiles();
        UUID id = UUID.randomUUID();
        ImageBackedPortraitAdapter adapter = new ImageBackedPortraitAdapter(images, profiles, QUERY);

        // An operative of the organisation has no owner.
        adapter.delete("/images/" + id, null);
        // The owner has no profile (any more).
        adapter.delete("/images/" + id, UUID.fromString("90000000-0000-4000-8000-0000000000ff"));

        verifyNoInteractions(images);
        verify(profiles, never()).findById(null);
    }

    @Test
    void externalPortraitsAreNotOurs() {
        ImageCommand images = mock(ImageCommand.class);
        UserProfilePersistencePort profiles = profiles();

        new ImageBackedPortraitAdapter(images, profiles, QUERY).delete("https://example.org/a.png", ALICE);

        verifyNoInteractions(images);
        verify(profiles, never()).findById(any());
    }

    @Test
    void thePortraitAdapterNeedsBothPorts() {
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new ImageBackedPortraitAdapter(null, profiles(), QUERY));
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new ImageBackedPortraitAdapter(mock(ImageCommand.class), null, QUERY));
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new ImageBackedPortraitAdapter(mock(ImageCommand.class), profiles(), null));
    }

    /** The persistence of the user profiles with the profile of alice only. */
    private static UserProfilePersistencePort profiles() {
        UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
        when(profiles.findById(any())).thenReturn(Optional.empty());
        when(profiles.findById(ALICE)).thenReturn(Optional.of(UserProfile.builder().id(ALICE).userName("alice")
                .name("Alice").build()));
        return profiles;
    }

    private static ImageService imageService(final ImagePersistencePort persistence) {
        return new ImageService(persistence, new ImagePolicy(), Clock.systemUTC());
    }

    private static Image imageOf(final UUID id, final String owner) {
        return Image.builder().id(id).owner(owner).build();
    }
}

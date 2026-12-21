/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.application.image.ImageService;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdaptersTest {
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
    void uploadedPortraitsOfTheOwnerAreDeleted() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(imageOf(id, "alice")));

        new ImageBackedPortraitAdapter(imageService(persistence)).delete("/images/" + id, "alice");

        verify(persistence).deleteById(id);
    }

    @Test
    void foreignImagesEnteredAsPortraitAreNotDeleted() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        UUID id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(imageOf(id, "bob")));

        new ImageBackedPortraitAdapter(imageService(persistence)).delete("/images/" + id, "alice");

        verify(persistence, never()).deleteById(any());
    }

    @Test
    void portraitsAreDeletedAsTheUnprivilegedOwner() {
        ImageCommand images = mock(ImageCommand.class);
        UUID id = UUID.randomUUID();

        new ImageBackedPortraitAdapter(images).delete("/images/" + id, "alice");

        verify(images).delete(id, new ImageCaller("alice", false));
    }

    @Test
    void externalPortraitsAreNotOurs() {
        ImageCommand images = mock(ImageCommand.class);

        new ImageBackedPortraitAdapter(images).delete("https://example.org/a.png", "alice");

        verifyNoInteractions(images);
    }

    private static ImageService imageService(final ImagePersistencePort persistence) {
        return new ImageService(persistence, new ImagePolicy(), Clock.systemUTC());
    }

    private static Image imageOf(final UUID id, final String owner) {
        return Image.builder().id(id).owner(owner).build();
    }
}

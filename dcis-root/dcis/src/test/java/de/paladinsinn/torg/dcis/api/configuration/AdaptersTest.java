/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.support.TestLocalizer;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.application.image.ImageService;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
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
        ConfiguredCatalogReferenceAdapter catalog = new ConfiguredCatalogReferenceAdapter();

        assertThat(catalog.getDefaultFaction()).isEqualTo("delphi-council");
        assertThat(catalog.factions()).containsExactly("delphi-council");
        assertThat(catalog.cosms()).containsExactly("core-earth");
        assertThat(catalog.isKnownFaction("delphi-council")).isTrue();
        assertThat(catalog.isKnownCosm("tharkold")).isFalse();
    }

    @Test
    void catalogIsConfigurable() {
        ConfiguredCatalogReferenceAdapter catalog = new ConfiguredCatalogReferenceAdapter();
        catalog.setFactions(List.of("a", "b"));
        catalog.setCosms(List.of("x"));

        assertThat(catalog.factions()).containsExactly("a", "b");
        assertThat(catalog.isKnownCosm("x")).isTrue();
    }

    @Test
    void historyTextsComeFromTheBundlesInTheLanguageOfTheRequest() {
        LocalizedHistoryTextAdapter texts = new LocalizedHistoryTextAdapter(TestLocalizer.create());

        org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.GERMAN);
        try {
            assertThat(texts.text("history.default.created", texts.text("history.owner.operative")))
                    .isEqualTo("Operator erstellt");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.resetLocaleContext();
        }
        org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.UK);
        try {
            assertThat(texts.text("history.default.retired", texts.text("history.owner.operative")))
                    .isEqualTo("Retired operative");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.resetLocaleContext();
        }
        org.assertj.core.api.Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new LocalizedHistoryTextAdapter(null));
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

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.application.port.in.CodexCosmCommand;
import de.paladinsinn.torg.dcis.application.port.in.CodexFactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.domain.model.CodexFaction;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** The received events of the Torg Codex (ADR-003, ADR-043): the JSON of the event catalogue, the mapping, the images. */
class CodexCatalogEventListenerTest {
    private static final UUID ID = UUID.fromString("5e000000-0012-4000-8000-000000000001");
    private static final String BASE = "https://codex.example/images/";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FACTION = """
            {"id":"5e000000-0012-4000-8000-000000000001","revision":3,"deleted":null,"slug":"syn","name":"SYN",
             "restricted":false,"cosm":"aysle","systemName":"SYN system","description":"Uses <perk:negation>.",
             "publications":["core-rulebook"],"logoUrl":"https://codex.example/images/1","faviconUrl":null,
             "iconUrl":"https://codex.example/images/3"}""";

    private final CodexFactionCommand factions = mock(CodexFactionCommand.class);
    private final CodexCosmCommand cosms = mock(CodexCosmCommand.class);
    private final FactionImageCommand images = mock(FactionImageCommand.class);
    private final CodexCatalogEventListener listener = new CodexCatalogEventListener(factions, cosms, images);

    private static FactionImage image(final String source) {
        return new FactionImage(UUID.randomUUID(), source, null);
    }

    @Test
    void aFactionIsHandedOverWithoutTheMarkupOfTheTorgCodexAndWithItsNewImages() {
        when(factions.takeOver(any())).thenReturn(Optional.of(Faction.builder().id(ID).logo(image(BASE + "1"))
                .favicon(image(BASE + "2")).build()));

        listener.on(JSON.readValue(FACTION, FactionUpdatedV1.class));

        verify(factions).takeOver(new CodexFaction(ID, 3, false, false, "syn", "SYN", "aysle", "SYN system",
                "Uses Negation."));
        // the logo is unchanged, the favicon is gone, the symbol image is new
        verify(images).changeImages(ID, List.of(FactionImageChange.remove(FactionImageKind.FAVICON)), null,
                CodexCatalogEventListener.CALLER);
        verify(images).changeImages(ID, List.of(FactionImageChange.importFrom(FactionImageKind.SYMBOL, BASE + "3", null)),
                null, CodexCatalogEventListener.CALLER);
        verifyNoMoreInteractions(images);
    }

    @Test
    void anImageThatCannotBeLoadedDoesNotStopTheOthers() {
        when(factions.takeOver(any())).thenReturn(Optional.of(Faction.builder().id(ID).logo(image(BASE + "0")).build()));
        when(images.changeImages(eq(ID), eq(List.of(FactionImageChange.importFrom(FactionImageKind.LOGO, BASE + "1", null))),
                any(), any())).thenThrow(InvalidFactionException.of(List.of(
                        Violation.of("logo", Violation.IMAGE_IMPORT_FAILED, BASE + "1"))));

        listener.on(JSON.readValue(FACTION, FactionCreatedV1.class));

        verify(images).changeImages(ID, List.of(FactionImageChange.importFrom(FactionImageKind.SYMBOL, BASE + "3", null)),
                null, CodexCatalogEventListener.CALLER);
    }

    @Test
    void aRefusedOrDeletedFactionGetsNoImages() {
        when(factions.takeOver(any())).thenReturn(Optional.empty());

        listener.on(JSON.readValue(FACTION, FactionDeletedV1.class));

        verify(factions).takeOver(new CodexFaction(ID, 3, true, false, "syn", "SYN", "aysle", "SYN system",
                "Uses Negation."));
        verifyNoInteractions(images);
    }

    @Test
    void aCosmIsHandedOverWithItsDeletion() {
        String json = "{\"id\":\"" + ID + "\",\"revision\":2,\"slug\":\"syn\",\"name\":\"SYN\"}";
        Cosm cosm = new Cosm(ID, "syn", "SYN", null, 2L);

        listener.on(JSON.readValue(json, CosmCreatedV1.class));
        listener.on(JSON.readValue(json, CosmUpdatedV1.class));
        listener.on(JSON.readValue(json, CosmDeletedV1.class));

        verify(cosms, times(2)).takeOver(cosm, false);
        verify(cosms).takeOver(cosm, true);
    }

    @ParameterizedTest
    @CsvSource({"Faction, Created", "Faction, Updated", "Faction, Deleted", "Cosm, Created", "Cosm, Updated",
            "Cosm, Deleted"})
    void everyEventHasTheNamesOfTheCatalogue(final String area, final String change) throws Exception {
        Class<?> type = Class.forName(FactionData.class.getPackageName() + "." + area + change + "V1");
        String name = area.toLowerCase(java.util.Locale.ROOT) + "." + change.toLowerCase(java.util.Locale.ROOT);

        assertThat(type.getAnnotation(CloudEventType.class)).returns("torg-codex." + name, CloudEventType::routingKey)
                .returns("de.paladinsinn.torg.codex." + name + ".v1", CloudEventType::value);
    }
}

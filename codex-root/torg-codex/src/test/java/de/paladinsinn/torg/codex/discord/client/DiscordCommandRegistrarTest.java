/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.discord.client;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class DiscordCommandRegistrarTest {

    @Test
    void commandStructure() {
        List<Map<String, Object>> commands = DiscordCommandRegistrar.commands();

        assertThat(commands).hasSize(1);
        Map<String, Object> codex = commands.getFirst();
        assertThat(codex).containsEntry("name", "codex").containsEntry("type", 1);
        List<Map<String, Object>> subs = (List<Map<String, Object>>) codex.get("options");
        assertThat(subs).extracting(s -> s.get("name")).containsExactly("help", "register", "logout", "list", "show",
                "link");
        assertThat(subs).allMatch(s -> Integer.valueOf(1).equals(s.get("type")));
        assertThat((List<?>) subs.get(0).get("options")).isEmpty();

        Map<String, Object> list = subs.get(3);
        List<Map<String, Object>> listOpts = (List<Map<String, Object>>) list.get("options");
        assertThat(listOpts).extracting(o -> o.get("name")).containsExactly("area", "subarea", "cosm", "search");
        assertThat(listOpts.get(0)).containsEntry("required", true).containsKey("choices");
        assertThat(listOpts.get(1)).containsEntry("required", false);

        Map<String, Object> show = subs.get(4);
        List<Map<String, Object>> showOpts = (List<Map<String, Object>>) show.get("options");
        assertThat(showOpts).extracting(o -> o.get("name")).containsExactly("area", "entry");
        assertThat(showOpts.get(1)).containsEntry("autocomplete", true);
        assertThat(showOpts.get(0)).doesNotContainKey("autocomplete");

        // The persistent profile link (ADR-064): /codex link <code>.
        List<Map<String, Object>> linkOpts = (List<Map<String, Object>>) subs.get(5).get("options");
        assertThat(linkOpts).singleElement().satisfies(code -> assertThat(code)
                .containsEntry("name", DiscordCommandRegistrar.OPTION_CODE).containsEntry("required", true));

        List<Map<String, Object>> choices = (List<Map<String, Object>>) showOpts.get(0).get("choices");
        assertThat(choices).hasSize(CatalogArea.values().length);
        for (CatalogArea area : CatalogArea.values()) {
            assertThat(choices).contains(Map.of("name", area.displayName(), "value", area.slug()));
        }
    }

    @Test
    void listOffersAnOptionalAutocompletedSubarea() {
        List<Map<String, Object>> subs = (List<Map<String, Object>>) DiscordCommandRegistrar.commands().getFirst()
                .get("options");
        List<Map<String, Object>> listOpts = (List<Map<String, Object>>) subs.get(3).get("options");

        assertThat(listOpts.get(1))
                .containsEntry("name", DiscordCommandRegistrar.OPTION_SUBAREA)
                .containsEntry("type", 3)
                .containsEntry("required", false)
                .containsEntry("autocomplete", true)
                .containsEntry("description", "List or group of a list area (e.g. Cantrips)");
        assertThat(listOpts.get(0)).doesNotContainKey("autocomplete");
    }

    @Test
    void registersOnStartup() {
        DiscordMessagingPort port = mock(DiscordMessagingPort.class);

        new DiscordCommandRegistrar(port).registerOnStartup();

        ArgumentCaptor<List<Map<String, Object>>> captor = ArgumentCaptor.forClass(List.class);
        verify(port).registerCommands(captor.capture());
        assertThat(captor.getValue()).isEqualTo(DiscordCommandRegistrar.commands());
    }

    @Test
    void registrationFailureIsSwallowed() {
        DiscordMessagingPort port = mock(DiscordMessagingPort.class);
        doThrow(new RestClientException("boom")).when(port).registerCommands(anyList());

        new DiscordCommandRegistrar(port).registerOnStartup();

        verify(port).registerCommands(anyList());
    }
}

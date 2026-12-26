/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.client;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registers the {@code /codex} slash command with Discord once the application is ready (ADR-038).
 */
@Slf4j
@RequiredArgsConstructor
public class DiscordCommandRegistrar {

    /** Name of the slash command. */
    public static final String COMMAND = "codex";
    /** Option name of the catalog area. */
    public static final String OPTION_AREA = "area";
    /** Option name of the entry. */
    public static final String OPTION_ENTRY = "entry";
    /** Option name of the list or group of a list area. */
    public static final String OPTION_SUBAREA = "subarea";
    /** Option name of the cosm filter. */
    public static final String OPTION_COSM = "cosm";
    /** Option name of the name filter. */
    public static final String OPTION_SEARCH = "search";
    /** Option name of the one-time code of {@code /codex link} (ADR-064). */
    public static final String OPTION_CODE = "code";

    private static final int CHAT_INPUT = 1;
    private static final int SUB_COMMAND = 1;
    private static final int STRING = 3;

    private final DiscordMessagingPort messaging;

    /** Registers the commands; a failure is logged and does not stop the application (RE02). */
    @EventListener(ApplicationReadyEvent.class)
    public void registerOnStartup() {
        try {
            messaging.registerCommands(commands());
            log.atInfo().addKeyValue("event.action", "discord-commands-registered").log("Discord commands registered");
        } catch (RestClientException failure) {
            log.atWarn()
                    .addKeyValue("event.action", "discord-commands-registration-failed")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord command registration failed; the bot keeps its previous commands");
        }
    }

    /**
     * Returns the command definitions sent to Discord.
     *
     * @return list with the {@code /codex} command
     */
    public static List<Map<String, Object>> commands() {
        List<Map<String, Object>> areaChoices = Arrays.stream(CatalogArea.values())
                .map(area -> Map.<String, Object>of("name", area.displayName(), "value", area.slug()))
                .toList();
        Map<String, Object> area = option(OPTION_AREA, "Catalog area", true);
        area.put("choices", areaChoices);
        Map<String, Object> listArea = new LinkedHashMap<>(area);
        Map<String, Object> entry = option(OPTION_ENTRY, "Name of the entry", true);
        entry.put("autocomplete", true);
        Map<String, Object> subarea = option(OPTION_SUBAREA, "List or group of a list area (e.g. Cantrips)", false);
        subarea.put("autocomplete", true);

        Map<String, Object> command = new LinkedHashMap<>();
        command.put("name", COMMAND);
        command.put("type", CHAT_INPUT);
        command.put("description", "Look up Torg Eternity entries in the Torg Codex");
        command.put("integration_types", List.of(0, 1));
        command.put("contexts", List.of(0, 1, 2));
        command.put("options", List.of(
                subCommand("help", "Explains the bot and its commands", List.of()),
                subCommand("register", "Registers your DriveThruRPG API key (opens a private form)", List.of()),
                subCommand("logout", "Forgets your registration", List.of()),
                subCommand("list", "Lists the entries of an area you may read", List.of(
                        listArea,
                        subarea,
                        option(OPTION_COSM, "Only entries of this cosm (slug, e.g. aysle)", false),
                        option(OPTION_SEARCH, "Only entries whose name contains this text", false))),
                subCommand("show", "Shows an entry as a card", List.of(area, entry)),
                subCommand("link", "Links your Discord account to your Torg Codex profile", List.of(
                        option(OPTION_CODE, "The one-time code of your profile page", true)))));
        return List.of(command);
    }

    private static Map<String, Object> subCommand(final String name, final String description,
                                                  final List<Map<String, Object>> options) {
        Map<String, Object> sub = new LinkedHashMap<>();
        sub.put("name", name);
        sub.put("type", SUB_COMMAND);
        sub.put("description", description);
        sub.put("options", options);
        return sub;
    }

    private static Map<String, Object> option(final String name, final String description, final boolean required) {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("name", name);
        option.put("type", STRING);
        option.put("description", description);
        option.put("required", required);
        return option;
    }
}

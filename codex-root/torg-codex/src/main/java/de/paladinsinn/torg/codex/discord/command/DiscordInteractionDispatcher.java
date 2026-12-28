/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.card.DiscordCard;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordInteraction;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.*;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.catalog.FilterFacetDescriptor;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static de.paladinsinn.torg.codex.discord.command.DiscordCommandDefinitions.*;

/**
 * Answers Discord interactions (ADR-038).
 *
 * <p>Fast answers (help, logout, the registration form, autocomplete) are returned directly. Slow work (library
 * load, catalog reads) is acknowledged with a deferred response within Discord's 3 second limit and completed on
 * the bounded Discord worker executor via the messaging port.</p>
 */
@Slf4j
public class DiscordInteractionDispatcher implements DiscordCommands {

    /** Modal id of the registration form. */
    public static final String REGISTER_MODAL = "codex-register";
    /** Text input id of the API key in the registration form. */
    public static final String API_KEY_INPUT = "api-key";

    static final String METRIC = "torg.codex.discord.interactions";
    static final String FOLLOW_UP_METRIC = "torg.codex.discord.followups";

    /** Known sub-commands; anything else is reported as {@code unknown} to keep metric tags bounded. */
    private static final Set<String> SUB_COMMANDS = Set.of("help", "register", "logout", "link", "list", "show");

    /** Display names of the areas whose entries are lists or groups with members, for the {@code subarea} hint. */
    private static final String LIST_AREAS = Arrays.stream(CatalogArea.values())
            .filter(area -> area.memberArea().isPresent())
            .map(CatalogArea::displayName)
            .collect(Collectors.joining(", "));

    private static final String UNREGISTERED_HINT =
            "You are not registered, so only free content is shown. Use `/codex register` to unlock your library.";

    /** Shortest DriveThruRPG API key the registration form accepts. */
    private static final int API_KEY_MIN_LENGTH = 8;
    /** Longest DriveThruRPG API key the registration form accepts. */
    private static final int API_KEY_MAX_LENGTH = 128;

    private final Settings settings;
    private final DiscordHelpResponder help;
    private final DiscordRegistrationService registration;
    private final DiscordCatalogService catalog;
    private final DiscordSessionRegistry sessions;
    private final DiscordRateLimiter rateLimiter;
    private final DiscordMessagingPort messaging;
    private final TaskExecutor executor;
    private final MeterRegistry meters;
    /** The persistent link of Discord users to user profiles; {@code null} without torg-security (ADR-064). */
    private DiscordProfileLinks profileLinks;

    /**
     * Behaviour switches of the dispatcher.
     *
     * @param publicChannelCards whether the front side of a card is posted publicly in guild channels
     */
    public record Settings(boolean publicChannelCards) {
    }

    /**
     * Collaborators of the dispatcher.
     *
     * @param help         answers {@code /codex help}
     * @param registration registers and removes the DriveThruRPG API key of a Discord user
     * @param catalog      answers the catalog commands
     * @param sessions     holds the registrations of the Discord users
     * @param rateLimiter  limits the commands per Discord user and minute
     * @param messaging    sends the deferred answers to Discord
     * @param executor     processes the deferred interactions
     * @param meters       records the interaction metrics
     */
    public record Collaborators(DiscordHelpResponder help, DiscordRegistrationService registration,
                                DiscordCatalogService catalog, DiscordSessionRegistry sessions,
                                DiscordRateLimiter rateLimiter, DiscordMessagingPort messaging,
                                TaskExecutor executor, MeterRegistry meters) {
    }

    /**
     * @param settings      behaviour switches
     * @param collaborators collaborators
     */
    // Explicit constructor: the fields are taken from the collaborators record, which Lombok cannot express.
    public DiscordInteractionDispatcher(final Settings settings, final Collaborators collaborators) {
        this.settings = settings;
        this.help = collaborators.help();
        this.registration = collaborators.registration();
        this.catalog = collaborators.catalog();
        this.sessions = collaborators.sessions();
        this.rateLimiter = collaborators.rateLimiter();
        this.messaging = collaborators.messaging();
        this.executor = collaborators.executor();
        this.meters = collaborators.meters();
    }

    /**
     * Switches on the persistent link of Discord users to user profiles (ADR-064): {@code /codex link} with a one-time
     * code and the registration of the DriveThruRPG key stored in a linked profile.
     *
     * @param links the profile links; {@code null} keeps them off
     */
    public void setProfileLinks(final DiscordProfileLinks links) {
        this.profileLinks = links;
    }

    /**
     * Answers an authentic interaction.
     *
     * @param interaction verified interaction
     * @return the immediate response
     */
    @Override
    public InteractionResponse dispatch(final DiscordInteraction interaction) {
        Timer.Sample sample = Timer.start(meters);
        Result result = switch (interaction.type()) {
            case DiscordInteraction.PING -> new Result("ping", "success", InteractionResponse.pong());
            case DiscordInteraction.APPLICATION_COMMAND -> command(interaction);
            case DiscordInteraction.APPLICATION_COMMAND_AUTOCOMPLETE -> autocomplete(interaction);
            case DiscordInteraction.MODAL_SUBMIT -> modalSubmit(interaction);
            default -> new Result("unknown", "unsupported", ephemeral("This interaction is not supported."));
        };
        sample.stop(meters.timer(METRIC, "command", result.command(), "outcome", result.outcome()));
        return result.response();
    }

    @Override
    public List<Map<String, Object>> definitions() {
        return commands();
    }

    private Result command(final DiscordInteraction interaction) {
        Optional<String> user = interaction.invoker().map(DiscordInteraction.User::id);
        String sub = interaction.subCommand().map(DiscordInteraction.Option::name)
                .filter(SUB_COMMANDS::contains).orElse("unknown");
        if (user.isEmpty() || interaction.data() == null || !COMMAND.equals(interaction.data().name())) {
            return new Result("unknown", "unsupported", ephemeral("This command is not supported."));
        }
        String userId = user.get();
        if (!rateLimiter.tryAcquire(userId)) {
            return new Result(sub, "rate-limited", ephemeral("Too many requests. Please wait a minute."));
        }
        return switch (sub) {
            case "help" -> new Result(sub, "success", InteractionResponse.message(help.help(true)));
            case "register" -> new Result(sub, "success", InteractionResponse.modal(registrationForm()));
            case "logout" -> logout(userId);
            case "link" -> link(interaction, userId);
            case "list" -> list(interaction, userId);
            case "show" -> show(interaction, userId);
            default -> new Result("unknown", "unsupported", ephemeral("This command is not supported."));
        };
    }

    private Result logout(final String userId) {
        boolean removed = sessions.remove(userId);
        catalog.forget(userId);
        String text = removed ? "Your registration has been removed." : "You were not registered.";
        if (profileLinks != null && profileLinks.linked(userId)) {
            text += " Your Discord account stays linked to your Torg Codex profile; remove the link on your profile page.";
        }
        return new Result("logout", "success", ephemeral(text));
    }

    private Result link(final DiscordInteraction interaction, final String userId) {
        Optional<String> code = interaction.optionValue(OPTION_CODE);
        if (profileLinks == null) {
            return new Result("link", "unsupported", ephemeral("Linking a profile is not available."));
        }
        if (code.isEmpty()) {
            return new Result("link", "invalid", ephemeral("Please enter the code of your profile page."));
        }
        return deferred("link", interaction, true, () -> {
            DiscordProfileLinks.Outcome outcome = profileLinks.link(userId, code.get());
            catalog.forget(userId);
            String text = switch (outcome) {
                case LINKED -> "Your Discord account is linked to your Torg Codex profile. If your profile holds your "
                        + "DriveThruRPG API key, your publications are unlocked.";
                case INVALID_CODE -> "This code is unknown or expired. Please create a new code on your profile page.";
                case TAKEN -> "This Discord account is already linked to another profile.";
                case UNAVAILABLE -> "The Torg Codex is currently not reachable. Please try again later.";
            };
            messaging.editOriginal(interaction.token(), Message.text(text, true));
        });
    }

    /** Registers the key of a linked profile before a catalog answer; runs in the worker thread. */
    private void prepare(final String userId) {
        if (profileLinks != null) {
            profileLinks.ensureRegistered(userId);
        }
    }

    private Result list(final DiscordInteraction interaction, final String userId) {
        Optional<CatalogArea> area = area(interaction);
        if (area.isEmpty()) {
            return new Result("list", "invalid", ephemeral("Unknown catalog area."));
        }
        String cosm = interaction.optionValue(OPTION_COSM).orElse(null);
        String search = interaction.optionValue(OPTION_SEARCH).orElse(null);
        Optional<String> subarea = interaction.optionValue(OPTION_SUBAREA);
        if (subarea.isPresent()) {
            return memberList(interaction, userId, area.get(), new ListFilter(subarea.get(), cosm, search));
        }
        return deferred("list", interaction, true, () -> {
            prepare(userId);
            Embed list = catalog.list(userId, area.get(), cosm, search);
            messaging.editOriginal(interaction.token(), Message.embeds(hint(userId), List.of(list), true));
        });
    }

    /** Lists the members of one list or group of a list area, for example the spells of a spell list. */
    private Result memberList(final DiscordInteraction interaction, final String userId, final CatalogArea area,
                              final ListFilter filter) {
        Optional<CatalogArea> memberArea = area.memberArea();
        if (memberArea.isEmpty()) {
            return new Result("list", "invalid", ephemeral(area.displayName()
                    + " have no lists or groups. The option `subarea` works with these areas: " + LIST_AREAS + "."));
        }
        if (filter.cosm() != null && !hasCosmFacet(memberArea.get())) {
            return new Result("list", "invalid", ephemeral(memberArea.get().displayName()
                    + " have no cosm. Leave out the option `cosm` when you use `subarea`."));
        }
        return deferred("list", interaction, true, () -> {
            prepare(userId);
            Embed list = catalog.list(userId, area, filter.subarea(), filter.cosm(), filter.search());
            messaging.editOriginal(interaction.token(), Message.embeds(hint(userId), List.of(list), true));
        });
    }

    private static boolean hasCosmFacet(final CatalogArea area) {
        return CatalogCategoryRegistry.forArea(area).facets().stream().anyMatch(FilterFacetDescriptor::cosmFacet);
    }

    private Result show(final DiscordInteraction interaction, final String userId) {
        Optional<CatalogArea> area = area(interaction);
        Optional<String> entry = interaction.optionValue(OPTION_ENTRY);
        if (area.isEmpty() || entry.isEmpty()) {
            return new Result("show", "invalid", ephemeral("Please choose an area and an entry."));
        }
        boolean publicPost = interaction.inGuild() && settings.publicChannelCards();
        boolean ephemeral = interaction.inGuild() && !publicPost;
        return deferred("show", interaction, ephemeral, () -> {
            prepare(userId);
            DiscordCard card = catalog.show(userId, area.get(), entry.get());
            if (publicPost) {
                String requester = "Requested by <@" + userId + ">";
                messaging.editOriginal(interaction.token(), Message.embeds(requester, card.front(), false));
                if (card.kind() == DiscordCard.Kind.ENTRY) {
                    messaging.followUp(interaction.token(), Message.embeds(hint(userId), card.full(), true));
                }
            } else {
                messaging.editOriginal(interaction.token(), Message.embeds(hint(userId), card.full(), ephemeral));
            }
        });
    }

    private Result autocomplete(final DiscordInteraction interaction) {
        Optional<String> user = interaction.invoker().map(DiscordInteraction.User::id);
        Optional<CatalogArea> area = area(interaction);
        if (user.isEmpty() || area.isEmpty()) {
            return new Result("autocomplete", "invalid", InteractionResponse.autocomplete(List.of()));
        }
        boolean subarea = interaction.focusedOption().map(DiscordInteraction.Option::name)
                .filter(OPTION_SUBAREA::equals).isPresent();
        if (subarea && area.get().memberArea().isEmpty()) {
            return new Result("autocomplete", "invalid", InteractionResponse.autocomplete(List.of()));
        }
        String typed = interaction.focusedOption().map(DiscordInteraction.Option::value).orElse("");
        try {
            return new Result("autocomplete", "success",
                    InteractionResponse.autocomplete(catalog.autocomplete(user.get(), area.get(), typed)));
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-autocomplete")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord autocomplete failed");
            return new Result("autocomplete", "error", InteractionResponse.autocomplete(List.of()));
        }
    }

    private Result modalSubmit(final DiscordInteraction interaction) {
        Optional<String> user = interaction.invoker().map(DiscordInteraction.User::id);
        Optional<String> apiKey = interaction.modalValue(API_KEY_INPUT);
        if (user.isEmpty() || apiKey.isEmpty() || !REGISTER_MODAL.equals(interaction.data().customId())) {
            return new Result("register", "invalid", ephemeral("The registration form was empty."));
        }
        String userId = user.get();
        return deferred("register", interaction, true, () -> {
            DiscordRegistrationService.Outcome outcome = registration.register(userId, apiKey.get());
            catalog.forget(userId);
            String text = switch (outcome) {
                case DiscordRegistrationService.Outcome.Registered registered -> "You are registered. "
                        + registered.ownedPublications() + " publications of the Torg Codex are unlocked for you "
                        + "for the next 12 hours.";
                case DiscordRegistrationService.Outcome.InvalidKey ignored ->
                        "DriveThruRPG rejected this API key. Please check it and try `/codex register` again.";
                case DiscordRegistrationService.Outcome.Unavailable ignored ->
                        "DriveThruRPG is currently not reachable. Please try again later.";
            };
            messaging.editOriginal(interaction.token(), Message.text(text, true));
        });
    }

    private Result deferred(final String command, final DiscordInteraction interaction, final boolean ephemeral,
                            final Runnable work) {
        try {
            executor.execute(() -> runFollowUp(command, interaction, work));
            return new Result(command, "deferred", InteractionResponse.deferred(ephemeral));
        } catch (TaskRejectedException busy) {
            return new Result(command, "busy", ephemeral("The bot is busy. Please try again in a moment."));
        }
    }

    private void runFollowUp(final String command, final DiscordInteraction interaction, final Runnable work) {
        try {
            work.run();
            meters.counter(FOLLOW_UP_METRIC, "command", command, "outcome", "success").increment();
        } catch (RuntimeException failure) {
            meters.counter(FOLLOW_UP_METRIC, "command", command, "outcome", "error").increment();
            log.atWarn().addKeyValue("event.action", "discord-follow-up")
                    .addKeyValue("discordCommand", command)
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Discord follow-up failed");
            try {
                messaging.editOriginal(interaction.token(),
                        Message.text("Something went wrong. Please try again later.", true));
            } catch (RuntimeException ignored) {
                log.atDebug().log("Discord error message could not be delivered");
            }
        }
    }

    private String hint(final String userId) {
        return sessions.find(userId).isPresent() ? null : UNREGISTERED_HINT;
    }

    private static Optional<CatalogArea> area(final DiscordInteraction interaction) {
        return interaction.optionValue(OPTION_AREA).flatMap(CatalogArea::fromPathSegment);
    }

    private static Modal registrationForm() {
        return new Modal(REGISTER_MODAL, "Register your DriveThruRPG API key", List.of(ModalRow.of(
                TextInput.shortText(API_KEY_INPUT, "DriveThruRPG API key", "Paste your API key here",
                        API_KEY_MIN_LENGTH, API_KEY_MAX_LENGTH))));
    }

    private static InteractionResponse ephemeral(final String text) {
        return InteractionResponse.message(Message.text(text, true));
    }

    private record Result(String command, String outcome, InteractionResponse response) {
    }

    /**
     * Options of {@code /codex list} with a {@code subarea}.
     *
     * @param subarea the subarea to list
     * @param cosm    the cosm to filter by
     * @param search  the search text
     */
    private record ListFilter(String subarea, String cosm, String search) {
    }
}

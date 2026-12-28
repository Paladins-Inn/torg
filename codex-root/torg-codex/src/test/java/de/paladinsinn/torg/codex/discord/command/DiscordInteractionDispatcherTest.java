/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.discord.card.DiscordCard;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordInteraction;
import de.paladinsinn.torg.core.security.discord.DiscordInteraction.*;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.*;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher.API_KEY_INPUT;
import static de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher.REGISTER_MODAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Behaviour of the Discord interaction dispatcher (ADR-038): immediate answers, deferred follow-ups, the channel
 * visibility rule (SE08), rate limiting (TR-005) and failure handling.
 */
@ExtendWith(MockitoExtension.class)
class DiscordInteractionDispatcherTest {

    private static final String USER = "1001";
    private static final String GUILD = "2002";
    private static final String TOKEN = "interaction-token";

    @Mock
    private DiscordRegistrationService registration;

    @Mock
    private DiscordCatalogService catalog;

    @Mock
    private DiscordMessagingPort messaging;

    private final DiscordSessionRegistry sessions = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<Runnable> rejected = new ArrayList<>();

    private DiscordInteractionDispatcher dispatcher(final boolean publicChannelCards, final int commandsPerMinute,
                                                    final TaskExecutor executor) {
        return new DiscordInteractionDispatcher(new DiscordInteractionDispatcher.Settings(publicChannelCards),
                new DiscordInteractionDispatcher.Collaborators(new DiscordHelpResponder(""), registration, catalog,
                        sessions, new DiscordRateLimiter(commandsPerMinute, Clock.systemUTC()), messaging, executor, meters));
    }

    private DiscordInteractionDispatcher dispatcher() {
        return dispatcher(true, 100, Runnable::run);
    }

    @Test
    void answersPingWithPong() {
        InteractionResponse response = dispatcher().dispatch(
                new DiscordInteraction("1", DiscordInteraction.PING, TOKEN, "app", null, null, null, null, null));

        assertThat(response.type()).isEqualTo(InteractionResponse.PONG_TYPE);
        assertThat(count("ping", "success")).isEqualTo(1);
    }

    @Test
    void rejectsUnsupportedInteractionsAndCommands() {
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertEphemeralText(dispatcher.dispatch(new DiscordInteraction("1", DiscordInteraction.MESSAGE_COMPONENT,
                TOKEN, "app", null, null, null, new User(USER, "u"), null)), "not supported");
        assertEphemeralText(dispatcher.dispatch(new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND,
                TOKEN, "app", null, null, null, null, new Data("codex", List.of(), null, List.of()))), "not supported");
        assertEphemeralText(dispatcher.dispatch(new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND,
                TOKEN, "app", null, null, null, new User(USER, "u"), null)), "not supported");
        assertEphemeralText(dispatcher.dispatch(new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND,
                TOKEN, "app", null, null, null, new User(USER, "u"), new Data("other", List.of(), null, List.of()))),
                "not supported");
        assertEphemeralText(dispatcher.dispatch(command(null, "frobnicate")), "not supported");
        assertEphemeralText(dispatcher.dispatch(new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND,
                TOKEN, "app", null, null, null, new User(USER, "u"), new Data("codex", null, null, null))),
                "not supported");
        assertThat(meters.find(DiscordInteractionDispatcher.METRIC).tag("command", "frobnicate").timer())
                .as("unknown sub-commands never become metric tags").isNull();
    }

    @Test
    void theOnlyDefinedCommandIsCodex() {
        assertThat(dispatcher().definitions()).isEqualTo(DiscordCommandDefinitions.commands());
    }

    @Test
    void limitsCommandsPerUser() {
        InteractionResponse response = dispatcher(true, 0, Runnable::run).dispatch(command(null, "help"));

        assertEphemeralText(response, "Too many requests");
        assertThat(count("help", "rate-limited")).isEqualTo(1);
    }

    @Test
    void helpExplainsTheBotPrivately() {
        InteractionResponse response = dispatcher().dispatch(command(GUILD, "help"));

        Message message = (Message) response.data();
        assertThat(message.ephemeral()).isTrue();
        assertThat(message.embeds()).singleElement().satisfies(embed ->
                assertThat(embed.fields()).extracting(field -> field.name()).contains("/codex register"));
    }

    @Test
    void registerOpensThePrivateKeyForm() {
        InteractionResponse response = dispatcher().dispatch(command(GUILD, "register"));

        assertThat(response.type()).isEqualTo(InteractionResponse.MODAL_TYPE);
        Modal modal = (Modal) response.data();
        assertThat(modal.customId()).isEqualTo(REGISTER_MODAL);
        assertThat(modal.components().getFirst().components().getFirst().customId()).isEqualTo(API_KEY_INPUT);
    }

    @Test
    void logoutForgetsTheRegistration() {
        sessions.register(USER, new TestingAuthenticationToken("alice", null));
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertEphemeralText(dispatcher.dispatch(command(null, "logout")), "has been removed");
        assertEphemeralText(dispatcher.dispatch(command(null, "logout")), "were not registered");
        assertThat(sessions.find(USER)).isEmpty();
        verify(catalog, times(2)).forget(USER);
    }

    @Test
    void linkWithoutProfilesIsNotAvailable() {
        assertEphemeralText(dispatcher().dispatch(command(null, "link", option("code", "ABCD"))), "not available");
    }

    @Test
    void linkConfirmsTheCodeAndReportsEachOutcome() {
        DiscordProfileLinks links = mock(DiscordProfileLinks.class);
        DiscordInteractionDispatcher dispatcher = dispatcher();
        dispatcher.setProfileLinks(links);
        when(links.link(USER, "ABCD")).thenReturn(DiscordProfileLinks.Outcome.LINKED,
                DiscordProfileLinks.Outcome.INVALID_CODE, DiscordProfileLinks.Outcome.TAKEN,
                DiscordProfileLinks.Outcome.UNAVAILABLE);

        for (String expected : List.of("is linked", "unknown or expired", "already linked", "not reachable")) {
            InteractionResponse response = dispatcher.dispatch(command(null, "link", option("code", "ABCD")));
            assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
            assertThat(editedOriginal().content()).contains(expected);
        }
        verify(catalog, times(4)).forget(USER);
        assertEphemeralText(dispatcher.dispatch(command(null, "link")), "enter the code");
        assertEphemeralText(dispatcher.dispatch(command(null, "link", option("code", " "))), "enter the code");
    }

    @Test
    void linkedUsersGetTheKeyOfTheProfileBeforeACatalogAnswerAndKeepTheLinkAtLogout() {
        DiscordProfileLinks links = mock(DiscordProfileLinks.class);
        DiscordInteractionDispatcher dispatcher = dispatcher();
        dispatcher.setProfileLinks(links);
        when(catalog.list(USER, CatalogArea.SPELL, null, null)).thenReturn(new Embed("x", null, null, null, null, null));
        when(links.linked(USER)).thenReturn(true);

        dispatcher.dispatch(command(null, "list", option("area", "spells")));
        verify(links).ensureRegistered(USER);

        assertEphemeralText(dispatcher.dispatch(command(null, "logout")), "stays linked");
        when(links.linked(USER)).thenReturn(false);
        assertThat(((Message) dispatcher.dispatch(command(null, "logout")).data()).content())
                .doesNotContain("stays linked");
    }

    @Test
    void listIsDeferredPrivatelyAndCompletedWithAHintForUnregisteredUsers() {
        Embed list = new Embed("Spells (0)", null, "No entries.", null, null, null);
        when(catalog.list(USER, CatalogArea.SPELL, "aysle", "fire")).thenReturn(list);

        InteractionResponse response = dispatcher().dispatch(command(GUILD, "list",
                option("area", "spells"), option("cosm", "aysle"), option("search", "fire")));

        assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
        assertThat(((Message) response.data()).ephemeral()).isTrue();
        Message edited = editedOriginal();
        assertThat(edited.embeds()).containsExactly(list);
        assertThat(edited.content()).contains("/codex register");
        assertThat(meters.counter(DiscordInteractionDispatcher.FOLLOW_UP_METRIC, "command", "list", "outcome",
                "success").count()).isEqualTo(1);
    }

    @Test
    void listForRegisteredUsersHasNoHintAndRejectsUnknownAreas() {
        sessions.register(USER, new TestingAuthenticationToken("alice", null));
        when(catalog.list(USER, CatalogArea.SPELL, null, null)).thenReturn(new Embed("x", null, null, null, null, null));
        DiscordInteractionDispatcher dispatcher = dispatcher();

        dispatcher.dispatch(command(null, "list", option("area", "spells")));
        assertThat(editedOriginal().content()).isNull();

        assertEphemeralText(dispatcher.dispatch(command(null, "list", option("area", "unicorns"))),
                "Unknown catalog area");
        assertEphemeralText(dispatcher.dispatch(command(null, "list")), "Unknown catalog area");
    }

    @Test
    void showInAGuildPostsOnlyTheFrontSidePubliclyAndTheFullCardPrivately() {
        Embed front = new Embed("Fireball", null, "*Spell*", null, null, null);
        Embed prose = new Embed("Effect", null, "SECRET-PROSE", null, null, null);
        when(catalog.show(USER, CatalogArea.SPELL, "fireball"))
                .thenReturn(new DiscordCard(DiscordCard.Kind.ENTRY, List.of(front), List.of(front, prose)));

        InteractionResponse response = dispatcher().dispatch(command(GUILD, "show",
                option("area", "spells"), option("entry", "fireball")));

        assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
        assertThat(((Message) response.data()).ephemeral()).as("the deferred answer is public").isFalse();
        Message publicPost = editedOriginal();
        assertThat(publicPost.embeds()).containsExactly(front);
        assertThat(publicPost.toString()).doesNotContain("SECRET-PROSE");
        assertThat(publicPost.content()).isEqualTo("Requested by <@" + USER + ">");
        assertThat(publicPost.allowedMentions().parse()).as("mentions render without pinging").isEmpty();
        ArgumentCaptor<Message> privateCard = ArgumentCaptor.forClass(Message.class);
        verify(messaging).followUp(eq(TOKEN), privateCard.capture());
        assertThat(privateCard.getValue().ephemeral()).isTrue();
        assertThat(privateCard.getValue().embeds()).containsExactly(front, prose);
    }

    @Test
    void showOfATeaserInAGuildSendsNoPrivateCard() {
        Embed teaser = new Embed("Fireball", null, "part of a publication", null, null, null);
        when(catalog.show(USER, CatalogArea.SPELL, "fireball"))
                .thenReturn(DiscordCard.single(DiscordCard.Kind.TEASER, teaser));

        dispatcher().dispatch(command(GUILD, "show", option("area", "spells"), option("entry", "fireball")));

        assertThat(editedOriginal().embeds()).containsExactly(teaser);
        verify(messaging, never()).followUp(anyString(), any());
    }

    @Test
    void showWithPublicChannelCardsDisabledAnswersOnlyTheRequester() {
        Embed front = new Embed("Fireball", null, null, null, null, null);
        Embed prose = new Embed("Effect", null, "text", null, null, null);
        when(catalog.show(USER, CatalogArea.SPELL, "fireball"))
                .thenReturn(new DiscordCard(DiscordCard.Kind.ENTRY, List.of(front), List.of(front, prose)));

        InteractionResponse response = dispatcher(false, 100, Runnable::run).dispatch(command(GUILD, "show",
                option("area", "spells"), option("entry", "fireball")));

        assertThat(((Message) response.data()).ephemeral()).isTrue();
        Message edited = editedOriginal();
        assertThat(edited.ephemeral()).isTrue();
        assertThat(edited.embeds()).containsExactly(front, prose);
        verify(messaging, never()).followUp(anyString(), any());
    }

    @Test
    void showInADirectMessageSendsTheFullCard() {
        Embed front = new Embed("Fireball", null, null, null, null, null);
        Embed prose = new Embed("Effect", null, "text", null, null, null);
        when(catalog.show(USER, CatalogArea.SPELL, "fireball"))
                .thenReturn(new DiscordCard(DiscordCard.Kind.ENTRY, List.of(front), List.of(front, prose)));

        InteractionResponse response = dispatcher().dispatch(command(null, "show",
                option("area", "spells"), option("entry", "fireball")));

        assertThat(((Message) response.data()).ephemeral()).isFalse();
        Message edited = editedOriginal();
        assertThat(edited.ephemeral()).isFalse();
        assertThat(edited.embeds()).containsExactly(front, prose);
    }

    @Test
    void showNeedsAreaAndEntry() {
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertEphemeralText(dispatcher.dispatch(command(null, "show", option("area", "spells"))), "choose an area");
        assertEphemeralText(dispatcher.dispatch(command(null, "show", option("area", "unicorns"),
                option("entry", "x"))), "choose an area");
        verifyNoInteractions(catalog);
    }

    @Test
    void deferredCommandsAreRefusedWhileTheWorkerQueueIsFull() {
        TaskExecutor full = task -> {
            rejected.add(task);
            throw new TaskRejectedException("queue full");
        };

        InteractionResponse response = dispatcher(true, 100, full).dispatch(command(null, "list",
                option("area", "spells")));

        assertEphemeralText(response, "busy");
        assertThat(count("list", "busy")).isEqualTo(1);
    }

    @Test
    void failedFollowUpsTellTheUserAndAreCounted() {
        when(catalog.list(any(), any(), any(), any())).thenThrow(new IllegalStateException("database down"));

        dispatcher().dispatch(command(null, "list", option("area", "spells")));

        assertThat(editedOriginal().content()).contains("Something went wrong");
        assertThat(meters.counter(DiscordInteractionDispatcher.FOLLOW_UP_METRIC, "command", "list", "outcome",
                "error").count()).isEqualTo(1);
    }

    @Test
    void failedErrorDeliveryIsSwallowed() {
        when(catalog.list(any(), any(), any(), any())).thenThrow(new IllegalStateException("database down"));
        doThrow(new RestClientException("discord down")).when(messaging).editOriginal(anyString(), any());

        InteractionResponse response = dispatcher().dispatch(command(null, "list", option("area", "spells")));

        assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
    }

    @Test
    void autocompleteSuggestsEntriesOfTheChosenArea() {
        List<Choice> choices = List.of(new Choice("Fireball", "fireball"));
        when(catalog.autocomplete(USER, CatalogArea.SPELL, "fir")).thenReturn(choices);

        InteractionResponse response = dispatcher().dispatch(autocomplete(USER, "spells",
                new Option("entry", 3, "fir", true, null)));

        assertThat(response.type()).isEqualTo(InteractionResponse.AUTOCOMPLETE_RESULT);
        assertThat(((Autocomplete) response.data()).choices()).isEqualTo(choices);
    }

    @Test
    void autocompleteWithoutFocusUsesAnEmptyFilter() {
        when(catalog.autocomplete(USER, CatalogArea.SPELL, "")).thenReturn(List.of());

        dispatcher().dispatch(autocomplete(USER, "spells", new Option("entry", 3, "fir", false, null)));

        verify(catalog).autocomplete(USER, CatalogArea.SPELL, "");
    }

    @Test
    void autocompleteDegradesToNoChoices() {
        when(catalog.autocomplete(any(), any(), any())).thenThrow(new IllegalStateException("database down"));
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertNoChoices(dispatcher.dispatch(autocomplete(USER, "spells", new Option("entry", 3, "x", true, null))));
        assertNoChoices(dispatcher.dispatch(autocomplete(USER, "unicorns", new Option("entry", 3, "x", true, null))));
        assertNoChoices(dispatcher.dispatch(autocomplete(null, "spells", new Option("entry", 3, "x", true, null))));
        assertThat(count("autocomplete", "error")).isEqualTo(1);
        assertThat(count("autocomplete", "invalid")).isEqualTo(2);
    }

    @Test
    void modalSubmissionRegistersTheKeyAndReportsEachOutcome() {
        when(registration.register(USER, "key-1")).thenReturn(new DiscordRegistrationService.Outcome.Registered(3));
        when(registration.register(USER, "key-2")).thenReturn(new DiscordRegistrationService.Outcome.InvalidKey());
        when(registration.register(USER, "key-3")).thenReturn(new DiscordRegistrationService.Outcome.Unavailable());
        DiscordInteractionDispatcher dispatcher = dispatcher();

        InteractionResponse response = dispatcher.dispatch(modal(USER, REGISTER_MODAL, "key-1"));
        dispatcher.dispatch(modal(USER, REGISTER_MODAL, "key-2"));
        dispatcher.dispatch(modal(USER, REGISTER_MODAL, "key-3"));

        assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
        assertThat(((Message) response.data()).ephemeral()).isTrue();
        ArgumentCaptor<Message> messages = ArgumentCaptor.forClass(Message.class);
        verify(messaging, times(3)).editOriginal(eq(TOKEN), messages.capture());
        assertThat(messages.getAllValues()).extracting(Message::content).satisfiesExactly(
                registered -> assertThat(registered).contains("3 publications"),
                invalid -> assertThat(invalid).contains("rejected this API key"),
                unavailable -> assertThat(unavailable).contains("not reachable"));
        assertThat(messages.getAllValues()).allMatch(Message::ephemeral);
        verify(catalog, times(3)).forget(USER);
    }

    @Test
    void incompleteModalSubmissionsAreRejected() {
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertEphemeralText(dispatcher.dispatch(modal(null, REGISTER_MODAL, "key")), "form was empty");
        assertEphemeralText(dispatcher.dispatch(modal(USER, REGISTER_MODAL, " ")), "form was empty");
        assertEphemeralText(dispatcher.dispatch(modal(USER, "other-form", "key")), "form was empty");
        verifyNoInteractions(registration);
    }

    @Test
    void listWithSubareaListsTheMembersOfOneListPrivately() {
        Embed members = new Embed("Spell List: Cantrips (1)", null, "• Light", null, null, null);
        when(catalog.list(USER, CatalogArea.SPELL_LIST, "cantrips", null, "li")).thenReturn(members);

        InteractionResponse response = dispatcher().dispatch(command(GUILD, "list",
                option("area", "spell-lists"), option("subarea", "cantrips"), option("search", "li")));

        assertThat(response.type()).isEqualTo(InteractionResponse.DEFERRED_MESSAGE);
        assertThat(((Message) response.data()).ephemeral()).isTrue();
        Message edited = editedOriginal();
        assertThat(edited.embeds()).containsExactly(members);
        assertThat(edited.ephemeral()).isTrue();
        assertThat(edited.content()).contains("/codex register");
        verify(catalog, never()).list(anyString(), any(), any(), any());
        assertThat(count("list", "deferred")).isEqualTo(1);
    }

    @Test
    void listWithSubareaPassesTheCosmWhenTheMemberAreaHasCosms() {
        sessions.register(USER, new TestingAuthenticationToken("alice", null));
        Embed members = new Embed("Perk Group: Combat (0)", null, "No entries.", null, null, null);
        when(catalog.list(USER, CatalogArea.PERK_GROUP, "combat", "aysle", null)).thenReturn(members);

        dispatcher().dispatch(command(null, "list",
                option("area", "groups"), option("subarea", "combat"), option("cosm", "aysle")));

        assertThat(editedOriginal().embeds()).containsExactly(members);
        assertThat(editedOriginal().content()).isNull();
    }

    @Test
    void listWithSubareaOfAnAreaWithoutListsAnswersWithAHint() {
        InteractionResponse response = dispatcher().dispatch(command(GUILD, "list",
                option("area", "spells"), option("subarea", "cantrips")));

        assertEphemeralText(response, "Spells have no lists or groups");
        assertThat(((Message) response.data()).content())
                .contains("Perk Groups, Spell Lists, Miracle Lists, Power Lists");
        assertThat(count("list", "invalid")).isEqualTo(1);
        verifyNoInteractions(catalog, messaging);
    }

    @Test
    void listWithSubareaAndCosmOfAMemberAreaWithoutCosmsAnswersWithAHint() {
        DiscordInteractionDispatcher dispatcher = dispatcher();

        assertEphemeralText(dispatcher.dispatch(command(null, "list", option("area", "spell-lists"),
                option("subarea", "cantrips"), option("cosm", "aysle"))), "Spells have no cosm");
        assertEphemeralText(dispatcher.dispatch(command(null, "list", option("area", "miracle-lists"),
                option("subarea", "x"), option("cosm", "aysle"))), "Miracles have no cosm");
        assertEphemeralText(dispatcher.dispatch(command(null, "list", option("area", "power-lists"),
                option("subarea", "x"), option("cosm", "aysle"))), "Psionics have no cosm");
        assertThat(count("list", "invalid")).isEqualTo(3);
        verifyNoInteractions(catalog, messaging);
    }

    @Test
    void autocompleteOfSubareaSuggestsTheListsOfAListArea() {
        List<Choice> choices = List.of(new Choice("Cantrips", "cantrips"));
        when(catalog.autocomplete(USER, CatalogArea.SPELL_LIST, "can")).thenReturn(choices);

        InteractionResponse response = dispatcher().dispatch(autocomplete(USER, "spell-lists",
                new Option("subarea", 3, "can", true, null)));

        assertThat(((Autocomplete) response.data()).choices()).isEqualTo(choices);
        assertThat(count("autocomplete", "success")).isEqualTo(1);
    }

    @Test
    void autocompleteOfSubareaOffersNothingForAnAreaWithoutLists() {
        InteractionResponse response = dispatcher().dispatch(autocomplete(USER, "spells",
                new Option("subarea", 3, "can", true, null)));

        assertNoChoices(response);
        assertThat(count("autocomplete", "invalid")).isEqualTo(1);
        verifyNoInteractions(catalog);
    }

    private Message editedOriginal() {
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(messaging, org.mockito.Mockito.atLeastOnce()).editOriginal(eq(TOKEN), message.capture());
        return message.getValue();
    }

    private long count(final String command, final String outcome) {
        return meters.timer(DiscordInteractionDispatcher.METRIC, "command", command, "outcome", outcome).count();
    }

    private static void assertEphemeralText(final InteractionResponse response, final String expected) {
        assertThat(response.type()).isEqualTo(InteractionResponse.MESSAGE_TYPE);
        Message message = (Message) response.data();
        assertThat(message.ephemeral()).isTrue();
        assertThat(message.content()).contains(expected);
    }

    private static void assertNoChoices(final InteractionResponse response) {
        assertThat(response.type()).isEqualTo(InteractionResponse.AUTOCOMPLETE_RESULT);
        assertThat(((Autocomplete) response.data()).choices()).isEmpty();
    }

    private static Option option(final String name, final String value) {
        return new Option(name, 3, value, false, null);
    }

    private static DiscordInteraction command(final String guildId, final String sub, final Option... options) {
        Data data = new Data("codex", List.of(new Option(sub, 1, null, false, List.of(options))), null, null);
        return guildId == null
                ? new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND, TOKEN, "app", null, null, null,
                        new User(USER, "alice"), data)
                : new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND, TOKEN, "app", null, guildId,
                        new Member(new User(USER, "alice")), null, data);
    }

    private static DiscordInteraction autocomplete(final String userId, final String area, final Option focused) {
        Data data = new Data("codex", List.of(new Option("show", 1, null, false,
                List.of(option("area", area), focused))), null, null);
        return new DiscordInteraction("1", DiscordInteraction.APPLICATION_COMMAND_AUTOCOMPLETE, TOKEN, "app", null, null,
                null, userId == null ? null : new User(userId, "alice"), data);
    }

    private static DiscordInteraction modal(final String userId, final String customId, final String key) {
        Data data = new Data(null, null, customId, List.of(new ActionRow(List.of(new Component(API_KEY_INPUT, key)))));
        return new DiscordInteraction("1", DiscordInteraction.MODAL_SUBMIT, TOKEN, "app", null, null, null,
                userId == null ? null : new User(userId, "alice"), data);
    }
}

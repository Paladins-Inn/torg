/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The records of the API check their values and hide personal data. All values are synthetic. */
class ApiModelTest {
    private static final Locale EN = Locale.forLanguageTag("en-GB");
    private static final TemplateModel MODEL = new TemplateModel() {
    };

    @Test
    void aRequestNeedsTenantTemplateModelAndRecipientAndFindsItsOptions() {
        var recipient = Recipient.person(EN, EmailDestination.of("operative@example.org"));
        var mail = new MailOptions(Optional.empty(), List.of());
        var request = NotificationRequest.of("faction-a", "welcome", MODEL, recipient, mail);

        assertThat(request.id()).isNotNull();
        assertThat(request.option(MailOptions.class)).contains(mail);
        assertThat(request.option(DiscordOptions.class)).isEmpty();
        assertThat(new NotificationRequest(UUID.randomUUID(), "t", "x", MODEL, recipient, null).options()).isEmpty();
        assertThatThrownBy(() -> NotificationRequest.of(" ", "welcome", MODEL, recipient))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("tenant");
        assertThatThrownBy(() -> NotificationRequest.of("t", null, MODEL, recipient))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("templateId");
        assertThat(new NotificationRequested(request).request()).isSameAs(request);
        assertThat(new DeliveryReceipt(request.id()).notificationId()).isEqualTo(request.id());
    }

    @Test
    void aRecipientNeedsDestinationsAndDefaultsToTheDirectMessageFirst() {
        var dm = new DiscordUserDestination("100000000000000001");
        assertThat(new Recipient(EN, List.of(dm), null).policy()).isEqualTo(DeliveryPolicy.DIRECT_MESSAGE_FIRST);
        assertThat(Recipient.group(EN, dm).policy()).isEqualTo(DeliveryPolicy.ALL);
        assertThatThrownBy(() -> new Recipient(EN, List.of(), DeliveryPolicy.ALL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void destinationsCheckTheirValuesAndHidePersonalData() {
        var email = new EmailDestination("operative@example.org", "Operative A");
        assertThat(email).hasToString("EmailDestination[hidden]");
        assertThat(new DiscordUserDestination("100000000000000001")).hasToString("DiscordUserDestination[hidden]");
        assertThat(new DiscordChannelDestination("200000000000000002", "300000000000000003").channelId())
                .isEqualTo("300000000000000003");
        assertThatThrownBy(() -> new EmailDestination("a@example.org\r\nBcc: b@example.org", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EmailDestination("a@example.org", "A\nB"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DiscordUserDestination(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DiscordUserDestination("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DiscordUserDestination("12a")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DiscordUserDestination("12/")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void optionsHaveDefaultsAndCheckMentions() {
        var mail = new MailOptions(null, null);
        assertThat(mail.replyTo()).isEmpty();
        assertThat(mail.attachments()).isEmpty();
        var withReply = new MailOptions(Optional.of(EmailDestination.of("reply@example.org")), List.of());
        assertThat(withReply.replyTo()).isPresent();
        assertThat(new DiscordOptions(true, false, null).mentionUserIds()).isEmpty();
        assertThat(new DiscordOptions(false, true, Set.of("100000000000000001")).mentionUserIds()).hasSize(1);
        assertThatThrownBy(() -> new DiscordOptions(false, false, Set.of("@everyone")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void attachmentsCopyTheirBytesAndRejectPaths() {
        var bytes = new byte[]{1, 2, 3};
        var attachment = new Attachment("report.pdf", "application/pdf", bytes);
        bytes[0] = 9;
        assertThat(attachment.content()).containsExactly(1, 2, 3);
        attachment.content()[1] = 9;
        assertThat(attachment.content()).containsExactly(1, 2, 3);
        assertThat(attachment).hasToString("Attachment[report.pdf, application/pdf, 3 bytes]");
        assertThat(attachment).isEqualTo(new Attachment("report.pdf", "application/pdf", new byte[]{1, 2, 3}))
                .hasSameHashCodeAs(new Attachment("report.pdf", "application/pdf", new byte[]{1, 2, 3}))
                .isNotEqualTo(new Attachment("other.pdf", "application/pdf", new byte[]{1, 2, 3}))
                .isNotEqualTo(new Attachment("report.pdf", "text/plain", new byte[]{1, 2, 3}))
                .isNotEqualTo(new Attachment("report.pdf", "application/pdf", new byte[]{1}))
                .isNotEqualTo("report.pdf");
        assertThatThrownBy(() -> new Attachment("../x", "text/plain", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Attachment("a\\x", "text/plain", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Attachment("x", "text/plain\r\nX: y", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void renderedNotificationsFindTheirBodies() {
        var rendered = new RenderedNotification(OutputFormat.DISCORD, EN, "Subject", List.of(
                new RenderedBody(BodyType.DISCORD_MARKDOWN, "one"), new RenderedBody(BodyType.DISCORD_MARKDOWN, "two")));
        assertThat(rendered.bodies(BodyType.DISCORD_MARKDOWN)).containsExactly("one", "two");
        assertThat(rendered.body(BodyType.DISCORD_MARKDOWN)).contains("one");
        assertThat(rendered.body(BodyType.HTML)).isEmpty();
    }

    @Test
    void resultsAndOutcomesNeedTheirCodes() {
        assertThat(new RetryLater(Duration.ofSeconds(1), "smtp-4xx").reasonCode()).isEqualTo("smtp-4xx");
        assertThat(new Rejected("discord-50007").reasonCode()).isEqualTo("discord-50007");
        assertThat(new Delivered()).isEqualTo(new Delivered());
        assertThatThrownBy(() -> new Rejected("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetryLater(Duration.ZERO, null)).isInstanceOf(IllegalArgumentException.class);
        var outcome = new NotificationOutcome(UUID.randomUUID(), "t", "x", NotificationOutcome.NO_CHANNEL,
                NotificationOutcome.Outcome.FAILED, "unknown-tenant", 0);
        assertThat(outcome.channel()).isEqualTo("none");
    }

    @Test
    void senderProfilesHaveDefaultsAndCheckTheirValues() {
        var minimal = new SenderProfile("faction-a", "Faction A", null, null, null, null, null, null, null, null);
        assertThat(minimal.accentColour()).isEqualTo("#1f4e79");
        assertThat(minimal.inviteMaxAge()).isEqualTo(Duration.ofDays(1));
        assertThat(minimal.discordChannels()).isEmpty();
        assertThat(minimal.inviteRoleIds()).isEmpty();
        assertThat(minimal.discordChannel("welcome")).isEmpty();

        var full = new SenderProfile("faction-a", "Faction A", "noreply@example.org", "orga@example.org", "#AA00ff",
                "Footer", "200000000000000002", Map.of("welcome", "300000000000000003"),
                List.of("400000000000000004"), SenderProfile.MAX_INVITE_AGE);
        assertThat(full.discordChannel("welcome")).contains("300000000000000003");

        assertThatThrownBy(() -> profile("red", null, Duration.ofHours(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> profile(null, "guild", Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> profile(null, null, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> profile(null, null, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> profile(null, null, SenderProfile.MAX_INVITE_AGE.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SenderProfile("t", "Name\r\nBcc: x", null, null, null, null, null, null, null,
                null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static SenderProfile profile(String colour, String guildId, Duration maxAge) {
        return new SenderProfile("t", "Name", null, null, colour, null, guildId, null, null, maxAge);
    }

    @Test
    void linksAllowOnlyAbsoluteHttpsUrls() {
        assertThat(new NotificationLink("https://example.org/a?b=c")).hasToString("https://example.org/a?b=c");
        assertThat(new NotificationLink("HTTPS://example.org/").url()).isEqualTo("HTTPS://example.org/");
        for (var invalid : List.of("javascript:alert(1)", "http://example.org/", "/relative", "https:/no-host",
                "https://exa mple.org/")) {
            assertThatThrownBy(() -> new NotificationLink(invalid)).as(invalid)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void headerTextRemovesControlCharactersAndLimitsTheLength() {
        assertThat(HeaderText.clean(null, 10)).isEmpty();
        assertThat(HeaderText.clean("  Hello\r\nBcc: x@example.org\t ", 100)).isEqualTo("Hello Bcc: x@example.org");
        assertThat(HeaderText.clean("A\u202Eb\u0000c", 100)).isEqualTo("A b c");
        assertThat(HeaderText.clean("abcdefghij", 10)).isEqualTo("abcdefghij");
        assertThat(HeaderText.clean("abcdef ghijk", 8)).isEqualTo("abcdef…");
        assertThat(HeaderText.clean("😀😀😀", 2)).isEqualTo("😀…");
        assertThatThrownBy(() -> HeaderText.clean("x", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void textChecksAcceptValidValues() {
        assertThat(Texts.requireNoControl(null, "x")).isNull();
        assertThat(Texts.requireSnowflake("0123456789", "x")).isEqualTo("0123456789");
        assertThat(new ArrayList<>(List.of(Texts.requireText("a", "x")))).containsExactly("a");
    }
}

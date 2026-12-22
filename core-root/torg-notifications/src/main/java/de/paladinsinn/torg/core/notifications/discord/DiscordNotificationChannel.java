/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.ChannelOptions;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordChannelDestination;
import de.paladinsinn.torg.core.notifications.api.DiscordOptions;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.HeaderText;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.http.HttpStatus;
import java.util.stream.Collectors;

/**
 * The Discord delivery channel (D2, ADR-055): DMs and messages to Discord channels of the tenant's server through the
 * bot REST API. A Discord channel destination MUST name the server of the tenant and one of the Discord channels of
 * its sender profile; other channels are rejected. Every message disables mention parsing ({@code allowed_mentions} with an empty {@code parse}
 * list); only the users of {@link DiscordOptions#mentionUserIds()} are pinged. Link previews are suppressed unless the
 * options ask for them.
 * <p>
 * Errors: {@code 429} waits for {@code retry_after}; {@code 5xx} and unreachable API are retried; other {@code 4xx}
 * answers, such as {@code 50007} for a user who cannot get DMs, are rejected. A {@code 401} stops the delivery
 * channel until the application restarts with a valid token.
 */
@Slf4j
public class DiscordNotificationChannel implements NotificationChannel {
    /** The name of the delivery channel. */
    public static final String NAME = "discord";
    /** The message flag {@code SUPPRESS_EMBEDS}. */
    static final int SUPPRESS_EMBEDS = 1 << 2;
    /** The longest description of an embed. */
    static final int EMBED_LIMIT = 4096;
    /** The longest title of an embed. */
    static final int TITLE_LIMIT = 256;
    private static final int HEX_RADIX = 16;
    private static final int MESSAGE_LIMIT = 2000;
    private static final DiscordOptions DEFAULTS = new DiscordOptions(false, false, null);

    private final DiscordClient client;
    private final AtomicBoolean stopped = new AtomicBoolean();

    public DiscordNotificationChannel(DiscordClient client) {
        this.client = client;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public OutputFormat format() {
        return OutputFormat.DISCORD;
    }

    @Override
    public boolean accepts(Destination destination) {
        return destination instanceof DiscordUserDestination || destination instanceof DiscordChannelDestination;
    }

    /** @return whether a {@code 401} stopped the delivery channel */
    public boolean stopped() {
        return stopped.get();
    }

    @Override
    public DeliveryResult deliver(RenderedNotification content, Destination destination, SenderProfile sender,
                                  List<ChannelOptions> options) {
        if (stopped.get()) {
            return new Rejected("discord-stopped");
        }
        var discord = options.stream().filter(DiscordOptions.class::isInstance).map(DiscordOptions.class::cast)
                .findFirst().orElse(DEFAULTS);
        String channelId;
        if (destination instanceof DiscordChannelDestination channel) {
            // The target comes only from the trusted configuration of the tenant, never from the caller alone.
            if (!channel.guildId().equals(sender.guildId())) {
                return new Rejected("discord-foreign-guild");
            }
            if (!sender.discordChannels().containsValue(channel.channelId())) {
                return new Rejected("discord-unknown-channel");
            }
            channelId = channel.channelId();
        } else {
            var dm = client.openDirectMessage(((DiscordUserDestination) destination).userId());
            if (!dm.ok()) {
                return classify(dm);
            }
            var id = dm.field("id");
            if (id.isEmpty()) {
                return new Rejected("discord-invalid-response");
            }
            channelId = id.get();
        }
        for (var message : messages(content, sender, discord)) {
            var response = client.sendMessage(channelId, message);
            if (!response.ok()) {
                return classify(response);
            }
        }
        return new Delivered();
    }

    /** @return the messages: one embed if asked for and short enough, else the parts as content */
    List<Map<String, Object>> messages(RenderedNotification content, SenderProfile sender, DiscordOptions options) {
        var mentions = options.mentionUserIds().stream().sorted().map(id -> "<@" + id + ">")
                .collect(Collectors.joining(" "));
        var messages = new ArrayList<Map<String, Object>>();
        var embed = content.body(BodyType.DISCORD_EMBED).orElse("");
        if (options.embed() && embed.length() <= EMBED_LIMIT) {
            var message = base(options, false);
            if (!mentions.isEmpty()) {
                message.put("content", mentions);
            }
            var rich = new LinkedHashMap<String, Object>();
            rich.put("title", HeaderText.clean(content.subject(), TITLE_LIMIT));
            rich.put("description", embed);
            rich.put("color", Integer.parseInt(sender.accentColour().substring(1), HEX_RADIX));
            message.put("embeds", List.of(rich));
            messages.add(message);
            return messages;
        }
        var parts = new ArrayList<>(content.bodies(BodyType.DISCORD_MARKDOWN));
        if (!mentions.isEmpty()) {
            if (!parts.isEmpty() && mentions.length() + 1 + parts.getFirst().length() <= MESSAGE_LIMIT) {
                parts.set(0, mentions + "\n" + parts.getFirst());
            } else {
                parts.addFirst(mentions);
            }
        }
        for (var part : parts) {
            var message = base(options, !options.linkPreviews());
            message.put("content", part);
            messages.add(message);
        }
        return messages;
    }

    private static Map<String, Object> base(DiscordOptions options, boolean suppressEmbeds) {
        var allowed = new LinkedHashMap<String, Object>();
        allowed.put("parse", List.of());
        allowed.put("users", options.mentionUserIds().stream().sorted().toList());
        var message = new LinkedHashMap<String, Object>();
        message.put("allowed_mentions", allowed);
        if (suppressEmbeds) {
            message.put("flags", SUPPRESS_EMBEDS);
        }
        return message;
    }

    /** @return the classification of a failed request */
    DeliveryResult classify(DiscordResponse response) {
        var status = response.status();
        if (status == DiscordResponse.UNREACHABLE) {
            return new RetryLater(Duration.ZERO, "discord-unreachable");
        }
        if (status == HttpStatus.TOO_MANY_REQUESTS.value()) {
            return new RetryLater(response.retryAfter(), "discord-429");
        }
        if (status == HttpStatus.UNAUTHORIZED.value()) {
            stopped.set(true);
            log.error("Discord rejected the bot token; the Discord delivery channel stops until a restart");
            return new Rejected("discord-401");
        }
        if (status >= HttpStatus.INTERNAL_SERVER_ERROR.value()) {
            return new RetryLater(Duration.ZERO, "discord-5xx");
        }
        return new Rejected("discord-" + response.field("code").orElse(String.valueOf(status)));
    }
}

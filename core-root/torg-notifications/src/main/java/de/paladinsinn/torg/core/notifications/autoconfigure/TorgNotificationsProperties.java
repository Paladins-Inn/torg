/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration of the notification delivery ({@code torg.notifications}, ADR-055). The SMTP connection uses
 * {@code spring.mail.*}. Credentials, such as the bot token and the SMTP password, come from mounted configuration
 * trees (ADR-027), never from the image. A native build fixes the {@code enabled} switches at build time (ADR-051).
 */
@Getter
@Setter
@ConfigurationProperties("torg.notifications")
public class TorgNotificationsProperties {
    /**
     * Requires at least one delivery channel: if it is {@code true} and neither
     * {@code torg.notifications.mail.enabled} nor {@code torg.notifications.discord.enabled} is {@code true}, the
     * application start fails.
     */
    private boolean requireChannel;
    /** The email delivery channel. */
    private Mail mail = new Mail();
    /** The Discord delivery channel and the invitations. */
    private Discord discord = new Discord();
    /** The message templates. */
    private Templates templates = new Templates();
    /** The asynchronous delivery and its retry. */
    private Delivery delivery = new Delivery();
    /** The sender profiles by tenant. */
    private Map<String, Tenant> tenants = new LinkedHashMap<>();

    /** The email delivery channel ({@code torg.notifications.mail}). */
    @Getter
    @Setter
    public static class Mail {
        /** Enables the email delivery channel; it needs the {@code JavaMailSender} of {@code spring.mail.*}. */
        private boolean enabled;
    }

    /** The Discord delivery channel ({@code torg.notifications.discord}). */
    @Getter
    @Setter
    public static class Discord {
        private static final long DEFAULT_TIMEOUT_SECONDS = 10;
        private static final int DEFAULT_INVITES_PER_CALLER = 10;

        /** Enables the Discord delivery channel and the invitations. */
        private boolean enabled;
        /** The base URL of the Discord bot REST API. */
        private String baseUrl = "https://discord.com/api/v10";
        /** The bot token, from a configuration tree; never logged. */
        private String token = "";
        /** The connect and read timeout of a request. */
        private Duration timeout = Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS);
        /** The invitations a caller MAY create per tenant within {@link #inviteWindow}. */
        private int invitesPerCaller = DEFAULT_INVITES_PER_CALLER;
        /** The window of the invitation limit. */
        private Duration inviteWindow = Duration.ofHours(1);
    }

    /** The message templates ({@code torg.notifications.templates}). */
    @Getter
    @Setter
    public static class Templates {
        /**
         * Uses the message templates that the application precompiled with {@code ContentType.Plain}; the native build
         * needs it. Without it, the templates are compiled at runtime from the class path (development and tests).
         */
        private boolean precompiled = true;
        /** The package of the precompiled message templates. */
        private String packageName = "gg.jte.generated.notifications";
        /** The class path root of the message templates for the runtime compilation. */
        private String sourceRoot = "notifications-jte";
        /** The directory for the classes of the runtime compilation. */
        private String classDirectory = "target/jte-notifications";
        /** The hosts that links MAY point to; empty allows every {@code https} host. */
        private List<String> linkHosts = new ArrayList<>();
    }

    /** The asynchronous delivery ({@code torg.notifications.delivery}). */
    @Getter
    @Setter
    public static class Delivery {
        private static final int DEFAULT_MAX_ATTEMPTS = 5;
        private static final long DEFAULT_INITIAL_BACKOFF_SECONDS = 10;
        private static final long DEFAULT_MAX_BACKOFF_MINUTES = 10;

        /** The threads of the delivery executor. */
        private int threads = 2;
        /** The attempts per destination. */
        private int maxAttempts = DEFAULT_MAX_ATTEMPTS;
        /** The wait before the second attempt. */
        private Duration initialBackoff = Duration.ofSeconds(DEFAULT_INITIAL_BACKOFF_SECONDS);
        /** The factor of each further wait. */
        private double multiplier = 2.0;
        /** The longest wait from the backoff. */
        private Duration maxBackoff = Duration.ofMinutes(DEFAULT_MAX_BACKOFF_MINUTES);
    }

    /** The sender profile of one tenant ({@code torg.notifications.tenants.<tenant>}). */
    @Getter
    @Setter
    public static class Tenant {
        /** The sender name and brand name. */
        private String displayName;
        /** The sender address of the emails. */
        private String emailAddress;
        /** The reply address of the emails. */
        private String replyTo;
        /** The accent colour of the email frame as {@code #rrggbb}. */
        private String accentColour;
        /** A footer line of the emails. */
        private String footer;
        /** The id of the Discord server of the tenant. */
        private String guildId;
        /** The Discord channel ids by purpose, such as {@code welcome}. */
        private Map<String, String> discordChannels = new LinkedHashMap<>();
        /** The Discord role ids that invitations MAY grant. */
        private List<String> inviteRoleIds = new ArrayList<>();
        /** The validity of invitations, at most 604800 s. */
        private Duration inviteMaxAge = Duration.ofDays(1);
    }
}

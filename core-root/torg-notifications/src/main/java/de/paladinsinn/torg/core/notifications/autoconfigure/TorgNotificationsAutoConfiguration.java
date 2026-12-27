/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationCommand;
import de.paladinsinn.torg.core.notifications.api.NotificationObserver;
import de.paladinsinn.torg.core.notifications.api.SenderProfiles;
import de.paladinsinn.torg.core.notifications.api.TemplateRenderer;
import de.paladinsinn.torg.core.notifications.api.UserContactResolver;
import de.paladinsinn.torg.core.notifications.discord.DiscordClient;
import de.paladinsinn.torg.core.notifications.discord.DiscordInviteCommand;
import de.paladinsinn.torg.core.notifications.discord.DiscordInviteService;
import de.paladinsinn.torg.core.notifications.discord.DiscordNotificationChannel;
import de.paladinsinn.torg.core.notifications.discord.InviteRateLimiter;
import de.paladinsinn.torg.core.notifications.mail.MailNotificationChannel;
import de.paladinsinn.torg.core.notifications.service.DeliverySettings;
import de.paladinsinn.torg.core.notifications.service.NotificationService;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import de.paladinsinn.torg.core.notifications.templates.JteTemplateRenderer;
import de.paladinsinn.torg.core.notifications.templates.LinkPolicy;
import de.paladinsinn.torg.core.notifications.templates.MailHtmlRenderer;
import de.paladinsinn.torg.core.notifications.templates.NotificationTemplateEngines;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Set;

/**
 * Wires the notification delivery of ADR-055: the service, the templating, and each enabled delivery channel. The
 * delivery channels are selected by {@code torg.notifications.mail.enabled} and
 * {@code torg.notifications.discord.enabled}; a native build fixes them at build time (ADR-051). An application may
 * replace the {@link TemplateRenderer}, the {@link SenderProfiles}, or the {@link MessageLocalizer} with its own bean.
 */
@AutoConfiguration(afterName = {
        "de.paladinsinn.torg.core.i18n.TorgI18nAutoConfiguration",
        "org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration",
        "org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration"})
@EnableConfigurationProperties({TorgNotificationsProperties.class, TorgI18nProperties.class})
public class TorgNotificationsAutoConfiguration {
    private final TorgNotificationsProperties properties;

    TorgNotificationsAutoConfiguration(TorgNotificationsProperties properties) {
        this.properties = properties;
    }

    /** The localizer outside servlet applications, where {@code TorgI18nAutoConfiguration} does not run. */
    @Bean
    @ConditionalOnMissingBean
    MessageLocalizer notificationMessageLocalizer(MessageSource messageSource, TorgI18nProperties i18n) {
        return new MessageLocalizer(messageSource, i18n);
    }

    @Bean
    @ConditionalOnMissingBean
    SenderProfiles notificationSenderProfiles() {
        return new PropertySenderProfiles(properties.getTenants());
    }

    @Bean
    @ConditionalOnMissingBean
    NotificationTemplateEngines notificationTemplateEngines() {
        return new NotificationTemplateEngines(TorgNotificationsAutoConfiguration.class.getClassLoader());
    }

    @Bean
    @ConditionalOnMissingBean
    TemplateRenderer notificationTemplateRenderer(MessageLocalizer localizer, NotificationTemplateEngines engines) {
        var templates = properties.getTemplates();
        var engine = templates.isPrecompiled()
                ? engines.precompiled(templates.getPackageName())
                : engines.runtime(templates.getSourceRoot(), Path.of(templates.getClassDirectory()));
        return new JteTemplateRenderer(engine, localizer, new LinkPolicy(Set.copyOf(templates.getLinkHosts())),
                new MailHtmlRenderer(engines.frames()));
    }

    /**
     * Fails the start when {@code torg.notifications.require-channel} is set and no delivery channel exists. The
     * check reads the beans of the context at startup and has no condition, so a native build runs it as well; the
     * channels in the context are those that the build fixed (ADR-051).
     */
    @Bean
    NotificationChannelRequirement notificationChannelRequirement(ObjectProvider<NotificationChannel> channels) {
        return new NotificationChannelRequirement(properties.isRequireChannel(), channels.stream().count());
    }

    @Bean
    NotificationExecutor notificationExecutor() {
        return new NotificationExecutor(properties.getDelivery().getThreads());
    }

    @Bean
    @ConditionalOnMissingBean(NotificationCommand.class)
    NotificationService notificationService(ObjectProvider<NotificationChannel> channels, TemplateRenderer renderer,
                                            SenderProfiles profiles, NotificationExecutor executor,
                                            ApplicationEventPublisher events,
                                            ObjectProvider<NotificationObserver> observers) {
        var delivery = properties.getDelivery();
        return new NotificationService(channels.orderedStream().toList(), renderer, profiles, executor.scheduler(),
                Clock.systemUTC(), new DeliverySettings(delivery.getMaxAttempts(), delivery.getInitialBackoff(),
                delivery.getMultiplier(), delivery.getMaxBackoff()), events, observers.orderedStream().toList());
    }

    /**
     * The central listener of the notifications to users; only an application that knows its users, through a
     * {@link UserContactResolver}, gets it.
     *
     * @param contacts the contacts of the user profiles of the application.
     * @param events   the publisher of the notification requests.
     * @param i18n     the languages; the default language is the language of a user without one.
     * @return the listener of {@code UserNotificationRequested}.
     */
    @Bean
    @ConditionalOnBean(UserContactResolver.class)
    @ConditionalOnMissingBean
    UserNotificationListener userNotificationListener(UserContactResolver contacts, ApplicationEventPublisher events,
                                                      TorgI18nProperties i18n) {
        return new UserNotificationListener(contacts, events, i18n.getDefaultLocale());
    }

    /** The email delivery channel (M1). */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.notifications.mail", name = "enabled", havingValue = "true")
    static class MailChannelConfiguration {
        @Bean
        MailNotificationChannel mailNotificationChannel(ObjectProvider<JavaMailSender> sender) {
            var available = sender.getIfAvailable();
            if (available == null) {
                throw new MailSenderMissingException();
            }
            return new MailNotificationChannel(available);
        }
    }

    /** The Discord delivery channel (D2) and the invitations (I2). */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.notifications.discord", name = "enabled", havingValue = "true")
    static class DiscordChannelConfiguration {
        @Bean
        DiscordClient notificationDiscordClient(TorgNotificationsProperties properties,
                                                ObjectProvider<RestClient.Builder> builder) {
            var discord = properties.getDiscord();
            if (!StringUtils.hasText(discord.getToken())) {
                throw new IllegalStateException("torg.notifications.discord.token is missing");
            }
            return new DiscordClient(DiscordClient.restClient(builder.getIfAvailable(RestClient::builder),
                    discord.getBaseUrl(), discord.getToken(), discord.getTimeout()));
        }

        @Bean
        DiscordNotificationChannel discordNotificationChannel(DiscordClient client) {
            return new DiscordNotificationChannel(client);
        }

        @Bean
        @ConditionalOnMissingBean
        DiscordInviteCommand discordInviteCommand(DiscordClient client, SenderProfiles profiles,
                                                  TorgNotificationsProperties properties,
                                                  ApplicationEventPublisher events) {
            var discord = properties.getDiscord();
            var clock = Clock.systemUTC();
            return new DiscordInviteService(client, profiles,
                    new InviteRateLimiter(discord.getInvitesPerCaller(), discord.getInviteWindow(), clock),
                    events::publishEvent, clock);
        }
    }
}

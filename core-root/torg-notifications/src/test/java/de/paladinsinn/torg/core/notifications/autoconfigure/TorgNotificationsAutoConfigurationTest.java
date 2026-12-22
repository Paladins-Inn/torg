/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.notifications.api.ChannelOptions;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationCommand;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.NotificationObserver;
import de.paladinsinn.torg.core.notifications.api.NotificationOutcome;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Recipient;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.SenderProfiles;
import de.paladinsinn.torg.core.notifications.api.TemplateRenderer;
import de.paladinsinn.torg.core.notifications.discord.DiscordInviteCommand;
import de.paladinsinn.torg.core.notifications.discord.DiscordNotificationChannel;
import de.paladinsinn.torg.core.notifications.mail.MailNotificationChannel;
import de.paladinsinn.torg.core.notifications.service.NotificationService;
import de.paladinsinn.torg.core.notifications.templates.TestModels;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The wiring of the module: defaults, channel switches, sender profiles, and one delivery end to end. */
class TorgNotificationsAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class));

    @Test
    void providesTheServiceWithoutDeliveryChannelsByDefault() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(NotificationService.class).hasSingleBean(TemplateRenderer.class)
                    .hasSingleBean(SenderProfiles.class).hasSingleBean(MessageLocalizer.class)
                    .hasSingleBean(NotificationExecutor.class).doesNotHaveBean(NotificationChannel.class)
                    .doesNotHaveBean(DiscordInviteCommand.class);
            var defaults = context.getBean(TorgNotificationsProperties.class);
            assertThat(defaults.getMail().isEnabled()).isFalse();
            assertThat(defaults.getDiscord().getBaseUrl()).isEqualTo("https://discord.com/api/v10");
            assertThat(defaults.getDelivery().getMaxAttempts()).isEqualTo(5);
            assertThat(defaults.getTemplates().isPrecompiled()).isTrue();
        });
    }

    @Test
    void keepsTheBeansOfTheApplication() {
        var localizer = new MessageLocalizer(new ResourceBundleMessageSource(), new TorgI18nProperties());
        NotificationCommand command = request -> null;
        runner.withBean(MessageLocalizer.class, () -> localizer).withBean(NotificationCommand.class, () -> command)
                .run(context -> {
                    assertThat(context.getBean(MessageLocalizer.class)).isSameAs(localizer);
                    assertThat(context).doesNotHaveBean(NotificationService.class);
                });
    }

    @Test
    void theMailSwitchAddsTheEmailChannel() {
        runner.withPropertyValues("torg.notifications.mail.enabled=true")
                .withBean(JavaMailSender.class, JavaMailSenderImpl::new)
                .run(context -> assertThat(context).hasSingleBean(MailNotificationChannel.class));
    }

    @Test
    void theDiscordSwitchAddsTheDiscordChannelAndTheInvitationsAndNeedsAToken() {
        runner.withPropertyValues("torg.notifications.discord.enabled=true",
                        "torg.notifications.discord.token=synthetic-test-token")
                .run(context -> assertThat(context).hasSingleBean(DiscordNotificationChannel.class)
                        .hasSingleBean(DiscordInviteCommand.class));
        runner.withPropertyValues("torg.notifications.discord.enabled=true",
                        "torg.notifications.discord.token=synthetic-test-token")
                .withBean(RestClient.Builder.class, RestClient::builder)
                .run(context -> assertThat(context).hasSingleBean(DiscordNotificationChannel.class));
        runner.withPropertyValues("torg.notifications.discord.enabled=true")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasRootCauseInstanceOf(IllegalStateException.class));
    }

    @Test
    void readsTheSenderProfilesOfTheTenants() {
        runner.withPropertyValues(
                        "torg.notifications.tenants.faction-a.display-name=Faction A",
                        "torg.notifications.tenants.faction-a.email-address=noreply@example.org",
                        "torg.notifications.tenants.faction-a.reply-to=orga@example.org",
                        "torg.notifications.tenants.faction-a.accent-colour=#336699",
                        "torg.notifications.tenants.faction-a.footer=Synthetic footer",
                        "torg.notifications.tenants.faction-a.guild-id=200000000000000002",
                        "torg.notifications.tenants.faction-a.discord-channels.welcome=300000000000000003",
                        "torg.notifications.tenants.faction-a.invite-role-ids[0]=400000000000000004",
                        "torg.notifications.tenants.faction-a.invite-max-age=2h")
                .run(context -> {
                    var profiles = context.getBean(SenderProfiles.class);
                    assertThat(profiles.find("faction-a")).contains(new SenderProfile("faction-a", "Faction A",
                            "noreply@example.org", "orga@example.org", "#336699", "Synthetic footer",
                            "200000000000000002", java.util.Map.of("welcome", "300000000000000003"),
                            List.of("400000000000000004"), Duration.ofHours(2)));
                    assertThat(profiles.find("faction-b")).isEmpty();
                });
    }

    @Test
    void deliversANotificationEndToEnd() throws Exception {
        var delivered = new CopyOnWriteArrayList<RenderedNotification>();
        var outcomes = new CopyOnWriteArrayList<NotificationOutcome>();
        var done = new CountDownLatch(1);
        NotificationChannel channel = new NotificationChannel() {
            @Override
            public String name() {
                return "test";
            }

            @Override
            public OutputFormat format() {
                return OutputFormat.EMAIL;
            }

            @Override
            public boolean accepts(Destination destination) {
                return destination instanceof EmailDestination;
            }

            @Override
            public DeliveryResult deliver(RenderedNotification content, Destination destination,
                                          SenderProfile sender, List<ChannelOptions> options) {
                delivered.add(content);
                return new Delivered();
            }
        };
        NotificationObserver observer = outcome -> {
            outcomes.add(outcome);
            done.countDown();
        };
        runner.withPropertyValues(
                        "torg.notifications.templates.precompiled=false",
                        "torg.notifications.templates.class-directory=target/jte-autoconfig",
                        "torg.notifications.templates.link-hosts=dcis.example.org",
                        "torg.notifications.delivery.threads=1",
                        "torg.notifications.tenants.faction-a.display-name=Faction A")
                .withBean("messageSource", MessageSource.class, () -> {
                    var messages = new ResourceBundleMessageSource();
                    messages.setBasename("i18n/notifications-test");
                    messages.setDefaultEncoding("UTF-8");
                    messages.setFallbackToSystemLocale(false);
                    return messages;
                })
                .withBean(NotificationChannel.class, () -> channel)
                .withBean(NotificationObserver.class, () -> observer)
                .run(context -> {
                    context.getBean(NotificationCommand.class).send(NotificationRequest.of("faction-a",
                            "test/welcome", new TestModels.Welcome("Jane Doe", "Faction A", 1,
                                    new NotificationLink("https://dcis.example.org/files/1")),
                            Recipient.person(Locale.GERMAN, EmailDestination.of("operative@example.org"))));
                    assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
                });

        assertThat(delivered).singleElement().extracting(RenderedNotification::subject)
                .isEqualTo("Willkommen bei Faction A");
        assertThat(outcomes).singleElement().extracting(NotificationOutcome::outcome)
                .isEqualTo(NotificationOutcome.Outcome.DELIVERED);
    }
}

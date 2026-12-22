/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.mail;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import de.paladinsinn.torg.core.notifications.api.Attachment;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DiscordOptions;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.MailOptions;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedBody;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The email delivery channel against GreenMail on a dynamic port: MIME structure, headers, header injection, and
 * error classification (ADR-055). All addresses are synthetic ({@code example.org}).
 */
class MailNotificationChannelTest {
    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort());

    private static final SenderProfile PROFILE = new SenderProfile("faction-a", "Faction A", "noreply@example.org",
            "orga@example.org", null, null, null, null, null, null);
    private static final EmailDestination TO = new EmailDestination("operative@example.org", "Jane Doe");

    private static RenderedNotification email(String subject) {
        return new RenderedNotification(OutputFormat.EMAIL, Locale.GERMAN, subject, List.of(
                new RenderedBody(BodyType.PLAIN_TEXT, "Hallo Jane"),
                new RenderedBody(BodyType.HTML, "<html><body><p>Hallo Jane</p></body></html>")));
    }

    private static JavaMailSenderImpl smtp(int port) {
        var sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(port);
        var properties = new Properties();
        properties.put("mail.smtp.connectiontimeout", "2000");
        properties.put("mail.smtp.timeout", "2000");
        sender.setJavaMailProperties(properties);
        return sender;
    }

    private MailNotificationChannel channel;

    @org.junit.jupiter.api.BeforeEach
    void createChannel() {
        channel = new MailNotificationChannel(smtp(SMTP.getSmtp().getPort()));
    }

    @Test
    void describesItself() {
        assertThat(channel.name()).isEqualTo("mail");
        assertThat(channel.format()).isEqualTo(OutputFormat.EMAIL);
        assertThat(channel.accepts(TO)).isTrue();
        assertThat(channel.accepts(new DiscordUserDestination("100000000000000001"))).isFalse();
    }

    @Test
    void sendsMultipartAlternativeWithThePlainTextFirst() throws Exception {
        var result = channel.deliver(email("Willkommen bei Faction A"), TO, PROFILE,
                List.of(new DiscordOptions(true, false, null)));

        assertThat(result).isEqualTo(new Delivered());
        var received = SMTP.getReceivedMessages();
        assertThat(received).hasSize(1);
        var message = received[0];
        assertThat(message.getSubject()).isEqualTo("Willkommen bei Faction A");
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo("noreply@example.org");
        assertThat(((InternetAddress) message.getFrom()[0]).getPersonal()).isEqualTo("Faction A");
        assertThat(((InternetAddress) message.getRecipients(MimeMessage.RecipientType.TO)[0]).getPersonal())
                .isEqualTo("Jane Doe");
        assertThat(((InternetAddress) message.getReplyTo()[0]).getAddress()).isEqualTo("orga@example.org");
        assertThat(message.getHeader("Content-Language")).containsExactly("de");
        assertThat(message.getContentType()).startsWith("multipart/alternative");
        var parts = (Multipart) message.getContent();
        assertThat(parts.getCount()).isEqualTo(2);
        assertThat(parts.getBodyPart(0).getContentType()).startsWith("text/plain; charset=UTF-8");
        assertThat(parts.getBodyPart(1).getContentType()).startsWith("text/html; charset=UTF-8");
        assertThat(parts.getBodyPart(0).getContent()).isEqualTo("Hallo Jane");
    }

    @Test
    void attachmentsFollowTheAlternativeInAMixedMessageAndTheOptionsReplyAddressWins() throws Exception {
        var options = new MailOptions(Optional.of(new EmailDestination("reply@example.org", null)),
                List.of(new Attachment("bericht-ä.txt", "text/plain", "synthetic".getBytes())));
        channel.deliver(email("Bericht"), EmailDestination.of("second@example.org"), PROFILE, List.of(options));

        var message = SMTP.getReceivedMessages()[0];
        assertThat(((InternetAddress) message.getReplyTo()[0]).getAddress()).isEqualTo("reply@example.org");
        assertThat(((InternetAddress) message.getRecipients(MimeMessage.RecipientType.TO)[0]).getPersonal()).isNull();
        assertThat(message.getContentType()).startsWith("multipart/mixed");
        var mixed = (Multipart) message.getContent();
        assertThat(mixed.getBodyPart(0).getContentType()).startsWith("multipart/alternative");
        assertThat(jakarta.mail.internet.MimeUtility.decodeText(mixed.getBodyPart(1).getFileName()))
                .isEqualTo("bericht-ä.txt");
        assertThat(mixed.getBodyPart(1).getDisposition()).isEqualTo("attachment");
    }

    @Test
    void withoutAReplyAddressTheMessageHasNone() throws Exception {
        var profile = new SenderProfile("faction-a", "Faction A", "noreply@example.org", null, null, null, null, null,
                null, null);
        channel.deliver(email("Ohne Antwort"), TO, profile, List.of());

        var message = SMTP.getReceivedMessages()[0];
        assertThat(message.getHeader("Reply-To")).isNull();
    }

    @Test
    void headerInjectionIsNotPossible() throws Exception {
        channel.deliver(email("Subject\r\nBcc: victim@example.org\r\n\r\nbody"), TO, PROFILE, List.of());

        var message = SMTP.getReceivedMessages()[0];
        assertThat(message.getSubject()).isEqualTo("Subject Bcc: victim@example.org body");
        assertThat(message.getRecipients(MimeMessage.RecipientType.BCC)).isNull();
        assertThat(SMTP.getReceivedMessages()).hasSize(1);
    }

    @Test
    void addressesAreParsedStrictly() {
        for (var invalid : List.of("a@example.org, b@example.org", "Eve <eve@example.org>", "not an address",
                "group: a@example.org;", "(comment) a@example.org", "<a@example.org>")) {
            assertThat(channel.deliver(email("S"), EmailDestination.of(invalid), PROFILE, List.of())).as(invalid)
                    .isEqualTo(new Rejected("mail-invalid-address"));
        }
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    @Test
    void aTenantWithoutSenderAddressCannotSendEmail() {
        var profile = new SenderProfile("faction-a", "Faction A", null, null, null, null, null, null, null, null);
        assertThat(channel.deliver(email("S"), TO, profile, List.of())).isEqualTo(new Rejected("mail-no-sender"));
    }

    @Test
    void anUnreachableServerIsRetried() throws IOException {
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        var unreachable = new MailNotificationChannel(smtp(port));
        assertThat(unreachable.deliver(email("S"), TO, PROFILE, List.of()))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
    }

    @Test
    void replyCodesAndExceptionsAreClassified() throws Exception {
        var address = new InternetAddress("operative@example.org");
        var none = new Address[0];
        assertThat(classify(new SMTPSendFailedException("DATA", 552, "full", null, none, none, none)))
                .isEqualTo(new Rejected("smtp-5xx"));
        assertThat(classify(new MessagingException("wrapped",
                new SMTPAddressFailedException(address, "RCPT", 450, "greylisted"))))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-4xx"));
        assertThat(classify(new SMTPAddressFailedException(address, "RCPT", 250, "odd")))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
        assertThat(classify(new SendFailedException("invalid", null, none, none, new Address[]{address})))
                .isEqualTo(new Rejected("mail-invalid-address"));
        assertThat(classify(new SendFailedException("empty", null, none, none, none)))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
        assertThat(classify(new SendFailedException("unknown")))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
        assertThat(MailNotificationChannel.classify(new MailSendException("no messages")))
                .isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
        assertThat(MailNotificationChannel.classify(new org.springframework.mail.MailException("other") {
        })).isEqualTo(new RetryLater(java.time.Duration.ZERO, "smtp-connection"));
        assertThat(MailNotificationChannel.classify(new MailAuthenticationException("535")))
                .isEqualTo(new Rejected("smtp-auth"));
        assertThat(MailNotificationChannel.classify(new MailParseException("bad")))
                .isEqualTo(new Rejected("mail-invalid-message"));
        assertThat(MailNotificationChannel.classify(new org.springframework.mail.MailPreparationException("bad")))
                .isEqualTo(new Rejected("mail-invalid-message"));
    }

    @Test
    void aFailingSenderIsClassified() {
        var sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        doThrow(new MailAuthenticationException("535")).when(sender).send(any(MimeMessage.class));
        assertThat(new MailNotificationChannel(sender).deliver(email("S"), TO, PROFILE, List.of()))
                .isEqualTo(new Rejected("smtp-auth"));
    }

    private static Object classify(Exception cause) {
        var message = new MimeMessage((Session) null);
        return MailNotificationChannel.classify(new MailSendException(Map.of(message, cause)));
    }
}

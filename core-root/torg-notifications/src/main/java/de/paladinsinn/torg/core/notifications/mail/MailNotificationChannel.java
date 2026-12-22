/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.mail;

import de.paladinsinn.torg.core.notifications.api.Attachment;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.ChannelOptions;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.HeaderText;
import de.paladinsinn.torg.core.notifications.api.MailOptions;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import jakarta.activation.DataHandler;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * The email delivery channel (M1, ADR-055): {@code multipart/alternative} with the plain-text part first and the HTML
 * part last, sent with {@link JavaMailSender} over SMTP. Addresses are parsed strictly; subjects and display names
 * carry no control characters. Errors are classified: connection errors, timeouts, and SMTP {@code 4xx} replies are
 * retried; SMTP {@code 5xx} replies and invalid addresses are rejected. Logs contain no addresses and no content.
 */
@Slf4j
public class MailNotificationChannel implements NotificationChannel {
    private static final int SMTP_PERMANENT_FAILURE = 500;
    private static final int SMTP_TRANSIENT_FAILURE = 400;
    /** The name of the delivery channel. */
    public static final String NAME = "mail";
    /** The longest subject. */
    static final int SUBJECT_LENGTH = 200;
    /** The longest display name. */
    static final int NAME_LENGTH = 100;

    private final JavaMailSender sender;

    public MailNotificationChannel(JavaMailSender sender) {
        this.sender = sender;
    }

    @Override
    public String name() {
        return NAME;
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
    public DeliveryResult deliver(RenderedNotification content, Destination destination, SenderProfile profile,
                                  List<ChannelOptions> options) {
        if (profile.emailAddress() == null) {
            return new Rejected("mail-no-sender");
        }
        var mailOptions = options.stream().filter(MailOptions.class::isInstance).map(MailOptions.class::cast)
                .findFirst();
        MimeMessage message;
        try {
            message = build(content, (EmailDestination) destination, profile, mailOptions);
        } catch (MessagingException | UnsupportedEncodingException invalid) {
            return new Rejected("mail-invalid-address");
        }
        try {
            sender.send(message);
            return new Delivered();
        } catch (MailException failure) {
            return classify(failure);
        }
    }

    private MimeMessage build(RenderedNotification content, EmailDestination to, SenderProfile profile,
                              Optional<MailOptions> options) throws MessagingException, UnsupportedEncodingException {
        var message = sender.createMimeMessage();
        message.setFrom(address(profile.emailAddress(), profile.displayName()));
        message.setRecipient(MimeMessage.RecipientType.TO, address(to.address(), to.displayName()));
        var replyTo = options.flatMap(MailOptions::replyTo)
                .map(reply -> new String[]{reply.address(), reply.displayName()})
                .or(() -> Optional.ofNullable(profile.replyTo()).map(reply -> new String[]{reply, null}));
        if (replyTo.isPresent()) {
            message.setReplyTo(new Address[]{address(replyTo.get()[0], replyTo.get()[1])});
        }
        message.setSubject(HeaderText.clean(content.subject(), SUBJECT_LENGTH), StandardCharsets.UTF_8.name());
        message.setHeader("Content-Language", content.locale().toLanguageTag());

        var alternative = new MimeMultipart("alternative");
        alternative.addBodyPart(text(content.body(BodyType.PLAIN_TEXT).orElse(""), "plain"));
        alternative.addBodyPart(text(content.body(BodyType.HTML).orElse(""), "html"));
        var attachments = options.map(MailOptions::attachments).orElse(List.of());
        if (attachments.isEmpty()) {
            message.setContent(alternative);
        } else {
            var mixed = new MimeMultipart("mixed");
            var body = new MimeBodyPart();
            body.setContent(alternative);
            mixed.addBodyPart(body);
            for (var attachment : attachments) {
                mixed.addBodyPart(attachment(attachment));
            }
            message.setContent(mixed);
        }
        message.saveChanges();
        return message;
    }

    /**
     * @return the address, parsed strictly: exactly one bare address without a display name, group, or comment
     */
    static InternetAddress address(String value, String displayName)
            throws AddressException, UnsupportedEncodingException {
        var parsed = InternetAddress.parse(value, true);
        if (parsed.length != 1 || parsed[0].getPersonal() != null || parsed[0].isGroup()
                || !value.strip().equals(parsed[0].getAddress())) {
            throw new AddressException("Not a single bare address");
        }
        parsed[0].validate();
        var name = HeaderText.clean(displayName, NAME_LENGTH);
        if (!name.isEmpty()) {
            parsed[0].setPersonal(name, StandardCharsets.UTF_8.name());
        }
        return parsed[0];
    }

    private static MimeBodyPart text(String text, String subtype) throws MessagingException {
        var part = new MimeBodyPart();
        part.setText(text, StandardCharsets.UTF_8.name(), subtype);
        return part;
    }

    private static MimeBodyPart attachment(Attachment attachment)
            throws MessagingException, UnsupportedEncodingException {
        var part = new MimeBodyPart();
        part.setDataHandler(new DataHandler(new ByteArrayDataSource(attachment.content(), attachment.contentType())));
        part.setFileName(MimeUtility.encodeText(attachment.filename(), StandardCharsets.UTF_8.name(), null));
        part.setDisposition(Part.ATTACHMENT);
        return part;
    }

    /** @return the classification of a failed send */
    static DeliveryResult classify(MailException failure) {
        if (failure instanceof MailAuthenticationException) {
            log.error("SMTP authentication failed; check the mail credentials");
            return new Rejected("smtp-auth");
        }
        if (failure instanceof MailPreparationException || failure instanceof MailParseException) {
            return new Rejected("mail-invalid-message");
        }
        if (failure instanceof MailSendException send) {
            for (var cause : send.getFailedMessages().values()) {
                var code = returnCode(cause);
                if (code >= SMTP_PERMANENT_FAILURE) {
                    return new Rejected("smtp-5xx");
                }
                if (code >= SMTP_TRANSIENT_FAILURE) {
                    return new RetryLater(Duration.ZERO, "smtp-4xx");
                }
                if (cause instanceof SendFailedException sendFailed && sendFailed.getInvalidAddresses() != null
                        && sendFailed.getInvalidAddresses().length > 0) {
                    return new Rejected("mail-invalid-address");
                }
            }
        }
        return new RetryLater(Duration.ZERO, "smtp-connection");
    }

    /** @return the SMTP reply code in the cause chain, {@code 0} if there is none */
    private static int returnCode(Throwable failure) {
        // MessagingException.getCause() returns the next exception of the chain.
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SMTPSendFailedException sent) {
                return sent.getReturnCode();
            }
            if (cause instanceof SMTPAddressFailedException address) {
                return address.getReturnCode();
            }
        }
        return 0;
    }
}

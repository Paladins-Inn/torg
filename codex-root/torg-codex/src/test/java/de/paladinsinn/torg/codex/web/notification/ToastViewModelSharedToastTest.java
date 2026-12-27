/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.core.content.message.ToastSeverity;
import de.paladinsinn.torg.core.content.message.ToastView;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** A notification of the Torg Codex becomes the shared toast of {@code torg-content} (ADR-024). */
class ToastViewModelSharedToastTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000be");

    private static ToastView toast(final NotificationSeverity severity, final NotificationAction action) {
        return new ToastViewModelMapperImpl().toViewModel(new UserNotification(ID, severity, "Title", "Message",
                Instant.EPOCH, action)).view();
    }

    @Test
    void theToastKeepsTheIdTheTextsAndTheSeverity() {
        for (NotificationSeverity severity : NotificationSeverity.values()) {
            ToastView toast = toast(severity, null);

            assertThat(toast.severity().name()).isEqualTo(severity.name());
            assertThat(toast.id()).isEqualTo("toast-" + ID);
            assertThat(toast.notificationId()).isEqualTo(ID.toString());
            assertThat(toast.title()).isEqualTo("Title");
            assertThat(toast.text()).isEqualTo("Message");
            assertThat(toast.action()).isNull();
            assertThat(toast.visible()).isTrue();
        }
    }

    @Test
    void anActionReloadsThePageOrLeadsToItsTarget() {
        ToastView reload = toast(NotificationSeverity.SUCCESS, NotificationAction.reloadCurrentPage("Reload"));
        ToastView link = toast(NotificationSeverity.INFO, NotificationAction.navigateUrl("Open", "/admin"));

        assertThat(reload.severity()).isEqualTo(ToastSeverity.SUCCESS);
        assertThat(reload.action().href()).isNull();
        assertThat(reload.autoHide()).isFalse();
        assertThat(link.action().href()).isEqualTo("/admin");
        assertThat(link.action().icon()).isNull();
    }
}

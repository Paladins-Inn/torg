/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.in.UserNotificationQuery;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Request-scoped toasts of any severity, for example the confirmation after a change of the system information. */
class WebNotificationSupportRequestToastTest {
    private final ToastViewModelMapper toastMapper = mock(ToastViewModelMapper.class);
    private final WebNotificationSupport support = new WebNotificationSupport(mock(UserNotificationQuery.class),
            mock(UserNotificationStorePort.class), toastMapper, mock(SseNotificationBroadcaster.class));

    @Test
    void aRequestToastKeepsItsSeverityAndNeedsNoSession() {
        support.addRequestToast(null, NotificationSeverity.SUCCESS, "ignored", "ignored");
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(toastMapper.toViewModel(any())).thenReturn(new ToastViewModel(null, null, null));

        support.addRequestToast(request, NotificationSeverity.SUCCESS, "System information", "Saved.");
        support.addRequestToast(request, NotificationSeverity.ERROR, "System information", "Changed meanwhile.");
        ToastRegionViewModel region = support.buildAdminToastRegion(request);

        ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
        verify(toastMapper, times(2)).toViewModel(captor.capture());
        assertThat(captor.getAllValues()).extracting(UserNotification::severity, UserNotification::title,
                        UserNotification::message)
                .containsExactly(
                        tuple(NotificationSeverity.SUCCESS, "System information", "Saved."),
                        tuple(NotificationSeverity.ERROR, "System information", "Changed meanwhile."));
        assertThat(region.initialToasts()).hasSize(2);
        assertThat(request.getSession(false)).isNull();
    }
}

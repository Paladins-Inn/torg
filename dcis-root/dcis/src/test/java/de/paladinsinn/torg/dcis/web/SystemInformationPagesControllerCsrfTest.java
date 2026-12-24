/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationViews;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.SystemInformationPageView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The pages of the system information with and without a CSRF token in the frame: the token is handed to the views
 * when it exists, and the pages work without one (ADR-059). The old and the current message use the matching back link.
 */
class SystemInformationPagesControllerCsrfTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000a501");

    private final SystemInformationQuery query = mock(SystemInformationQuery.class);
    private final SystemInformationViews views = mock(SystemInformationViews.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper frames = mock(DcisViewMapper.class);
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/system-information");
    private final SystemInformationPagesController controller = new SystemInformationPagesController(query,
            mock(SystemInformationCommand.class), views, callers, profiles, selection, frames, mock(UserTime.class),
            TestLocalizer.create());
    private final SystemInformation message = mock(SystemInformation.class);
    private final SystemInformationDetailView detail = mock(SystemInformationDetailView.class);

    private void signedIn(final CsrfViewModel csrf) {
        OperativeCaller admin = new OperativeCaller("test-admin", Set.of("ADMIN"));
        when(callers.from(auth)).thenReturn(admin);
        when(profiles.findOwn(admin)).thenReturn(Optional.empty());
        when(selection.current(request)).thenReturn("f");
        when(frames.frame(eq(request), eq(admin), eq("f"))).thenReturn(new Frame(TestLocalizer.create(), "", "f", null,
                List.of(), List.of(), true, true, "test-admin", csrf, "/admin/system-information", List.of()));
        when(message.getId()).thenReturn(ID);
        when(query.findById(eq(ID), any())).thenReturn(Optional.of(message));
        when(views.detail(any(), any(), any(), any(), any(), any(), any())).thenReturn(detail);
        when(views.formView(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(mock(SystemInformationFormView.class));
    }

    private static Object view(final ConcurrentModel model) {
        return model.getAttribute("view");
    }

    @Test
    void theCurrentMessageAndTheFormsGetTheTokenOnlyIfThereIsOne() {
        CsrfViewModel csrf = new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "syn-token");
        for (CsrfViewModel token : new CsrfViewModel[]{csrf, null}) {
            signedIn(token);
            when(query.findCurrent()).thenReturn(Optional.of(message));
            ConcurrentModel model = new ConcurrentModel();

            controller.current(auth, request, model);
            controller.newForm(auth, request, new ConcurrentModel());
            controller.editForm(ID, auth, request, new ConcurrentModel());

            assertThat(view(model)).isInstanceOf(SystemInformationPageView.class);
            verify(views, org.mockito.Mockito.atLeastOnce()).detail(eq(message), any(),
                    eq("/admin/system-information/" + ID + "/edit"), eq("/admin/system-information/delete"),
                    eq("/admin/system-information"), eq(token == null ? null : "_csrf"),
                    eq(token == null ? null : "syn-token"));
            verify(views, org.mockito.Mockito.atLeastOnce()).formView(any(), any(), any(), any(), any(),
                    eq(token == null ? null : "_csrf"), eq(token == null ? null : "syn-token"));
        }
    }

    @Test
    void anOldMessageLinksBackToTheHistoryAndTheCurrentOneToTheMessage() {
        signedIn(null);
        ConcurrentModel old = new ConcurrentModel();
        ConcurrentModel current = new ConcurrentModel();

        when(message.isCurrent()).thenReturn(false);
        controller.detail(ID, auth, request, old);
        when(message.isCurrent()).thenReturn(true);
        controller.detail(ID, auth, request, current);

        verify(views).detail(any(), any(), any(), any(), eq("/admin/system-information/history"), any(), any());
        verify(views).detail(any(), any(), any(), any(), eq("/admin/system-information"), any(), any());
        assertThat(((SystemInformationPageView) view(old)).active()).isEmpty();
        assertThat(((SystemInformationPageView) view(current)).active()).isEqualTo("current");
    }

    @Test
    void theHistoryListsTheRowsOfTheOldMessages() {
        signedIn(null);
        SystemInformationRow row = mock(SystemInformationRow.class);
        when(query.findHistory(eq(0), eq(SystemInformationPagesController.PAGE_SIZE), any()))
                .thenReturn(new SystemInformationPage(List.of(message), 0, SystemInformationPagesController.PAGE_SIZE,
                        1));
        when(views.row(any(), any(), any(), any())).thenReturn(row);
        ConcurrentModel model = new ConcurrentModel();

        controller.history(0, auth, request, model);

        assertThat(((SystemInformationPageView) view(model)).rows()).containsExactly(row);
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The owner of an operative is a profile id; a missing, blank, or malformed value is no profile, and the use case
 * reports the missing owner at the field (ADR-056).
 */
class OperativeOwnerPagesControllerOwnerIdTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000c0d1");
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-00000000c0d2");

    @Test
    void onlyAWellFormedIdIsHandedToTheUseCase() {
        OperativeQuery operatives = mock(OperativeQuery.class);
        OperativeOwnerCommand owners = mock(OperativeOwnerCommand.class);
        OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
        Authentication auth = mock(Authentication.class);
        OperativeCaller caller = OperativeCaller.anonymous();
        Operative operative = Operative.builder().id(ID).faction("syn-faction").build();
        when(callers.from(auth)).thenReturn(caller);
        when(operatives.findByIdForRequest(ID, null)).thenReturn(Optional.of(operative));
        OperativeOwnerPagesController controller = new OperativeOwnerPagesController(operatives, owners,
                mock(OperativeOwnerQuery.class), callers, mock(DcisViewMapper.class), mock(MessageLocalizer.class));

        for (String owner : new String[]{null, " ", "no-id", " " + OWNER + " "}) {
            controller.assign(ID, null, owner, null, auth, new MockHttpServletRequest(),
                    new MockHttpServletResponse(), new ConcurrentModel());
        }

        verify(owners, org.mockito.Mockito.times(3)).assignOwner(eq("syn-faction"), eq(ID), isNull(), any(),
                eq(caller));
        verify(owners).assignOwner("syn-faction", ID, OWNER, null, caller);
    }
}

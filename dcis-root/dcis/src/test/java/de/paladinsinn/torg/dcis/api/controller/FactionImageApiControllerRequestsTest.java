/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionImageWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.FactionApiMapperImpl;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The requests that change and remove an image of a faction hand the change and the history entry to the use case
 * (ADR-042).
 */
class FactionImageApiControllerRequestsTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000f0b1");
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-00000000f0b2");

    private final FactionImageCommand command = mock(FactionImageCommand.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final Authentication auth = mock(Authentication.class);
    private final OperativeCaller caller = OperativeCaller.anonymous();
    private final FactionImageApiController controller = new FactionImageApiController(command,
            new FactionApiMapperImpl(), callers, TestLocalizer.create());

    @Test
    void putAttachesTheImageAndReturnsTheFaction() {
        Faction faction = Faction.builder().id(ID).slug("syn-faction").name("SYN").cosm("core-earth").build();
        when(callers.from(auth)).thenReturn(caller);
        when(command.changeImages(eq(ID), any(), eq("SYN entry"), eq(caller))).thenReturn(faction);

        FactionDetailDto result = controller.put(ID, "logo", new FactionImageWriteDto(IMAGE, null, "a", "SYN entry"),
                auth);

        assertThat(result.slug()).isEqualTo("syn-faction");
        verify(command).changeImages(ID, List.of(FactionImageChange.attach(FactionImageKind.LOGO, IMAGE, "a")),
                "SYN entry", caller);
    }

    @Test
    void deleteRemovesTheImage() {
        when(callers.from(auth)).thenReturn(caller);

        ResponseEntity<Void> result = controller.delete(ID, "favicon", "SYN gone", auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(command).changeImages(ID, List.of(FactionImageChange.remove(FactionImageKind.FAVICON)), "SYN gone",
                caller);
    }
}

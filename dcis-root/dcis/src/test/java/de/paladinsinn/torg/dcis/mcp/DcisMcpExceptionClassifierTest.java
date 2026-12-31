/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.content.systeminformation.api.InvalidTimestampException;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The exceptions of the DCIS use cases answer stable codes without their messages.
 */
class DcisMcpExceptionClassifierTest {
    private static final UUID ID = UUID.fromString("70000000-0000-4000-8000-0000000000e1");
    private static final List<Violation> VIOLATIONS = List.of(Violation.of("name", Violation.REQUIRED));

    private final DcisMcpExceptionClassifier classifier = new DcisMcpExceptionClassifier();

    private McpToolException classify(final Throwable failure) {
        return classifier.classify(failure).orElseThrow();
    }

    @Test
    void missingObjectsAreNotFoundAndConcurrentChangesConflicts() {
        assertThat(classify(new MissionNotFoundException(null, ID)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classify(new SystemInformationNotFoundException(ID)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classify(new FactionSlugTakenException("syn")).getCode()).isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classify(mock(ConcurrentChangeException.class)).getCode()).isEqualTo(McpErrorCode.CONFLICT);
    }

    @Test
    void refusalsAndUnavailableHistoriesHaveTheirCodes() {
        assertThat(classify(new OperativeAccessDeniedException("caller", ID)).getCode())
                .isEqualTo(McpErrorCode.DENIED);
        assertThat(classify(new SystemInformationAccessDeniedException("no")).getCode())
                .isEqualTo(McpErrorCode.DENIED);
        assertThat(classify(new LegalEntryNotWrittenException(HistoryOwnerType.OPERATIVE, ID,
                new IllegalStateException())).getCode()).isEqualTo(McpErrorCode.UNAVAILABLE);
    }

    @Test
    void invalidDataNamesTheViolations() {
        assertThat(classify(new InvalidMissionException(VIOLATIONS)).getViolations())
                .containsExactly("name:violation.required");
        assertThat(classify(InvalidOperativeException.of(VIOLATIONS)).getViolations())
                .containsExactly("name:violation.required");
        assertThat(classify(InvalidFactionException.of(VIOLATIONS)).getViolations())
                .containsExactly("name:violation.required");
        assertThat(classify(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("texts", "required", "SYN")))).getViolations())
                .containsExactly("texts:required");
        assertThat(classify(new InvalidTimestampException("start", "soon")).getViolations())
                .containsExactly("start:date-time");
        assertThat(classify(new IllegalArgumentException("protected text")).getViolations())
                .containsExactly(DcisMcpExceptionClassifier.ARGUMENT);
    }

    @Test
    void otherExceptionsAreNotOfTheDcis() {
        assertThat(classifier.classify(new IllegalStateException("protected text"))).isEmpty();
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.content.systeminformation.api.InvalidTimestampException;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The exceptions of the CEN use cases become stable codes without the message of the exception.
 */
class CenMcpExceptionClassifierTest {
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-000000000021");

    private final CenMcpExceptionClassifier classifier = new CenMcpExceptionClassifier();

    private McpToolException classify(final Throwable failure) {
        return classifier.classify(failure).orElseThrow();
    }

    @Test
    void missingAndConcurrentObjectsHaveTheirCodes() {
        assertThat(classify(new ArticleNotFoundException(ID)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classify(new SystemInformationNotFoundException(ID)).getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(classify(new ConcurrentArticleChangeException(ID)).getCode()).isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classify(new SystemInformationConflictException("x")).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        assertThat(classify(new SystemInformationAccessDeniedException("x")).getCode())
                .isEqualTo(McpErrorCode.DENIED);
    }

    @Test
    void aBrokenRuleOfAnArticleNamesItsCodeAndTheOperatives() {
        assertThat(classify(new ArticleRuleException(ArticleRuleException.STATE)).getCode())
                .isEqualTo(McpErrorCode.CONFLICT);
        McpToolException consent = classify(new ArticleRuleException(ArticleRuleException.OPERATIVE_CONSENT,
                List.of(new SourceRef(SourceKind.OPERATIVE, ID))));
        assertThat(consent.getCode()).isEqualTo(McpErrorCode.INVALID);
        assertThat(consent.getViolations()).containsExactly("operative-consent", "operative:" + ID);
        assertThat(classify(new ArticleRuleException(ArticleRuleException.INCOMPLETE)).getViolations())
                .containsExactly("incomplete");
    }

    @Test
    void invalidDataAndRefusedImagesAreInvalid() {
        assertThat(classify(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("texts", "required", "SYN")))).getViolations())
                .containsExactly("texts:required");
        assertThat(classify(new InvalidTimestampException("start", "x")).getViolations())
                .containsExactly("start:date-time");
        assertThat(classify(new InvalidImageException(List.of("format"))).getViolations())
                .containsExactly(CenMcpExceptionClassifier.IMAGE);
        assertThat(classify(new RemoteImageImportException(RemoteImageImportException.Reason.TOO_LARGE, "x"))
                .getViolations()).containsExactly("url:too_large");
        assertThat(classify(new IllegalArgumentException("x")).getViolations())
                .containsExactly(CenMcpExceptionClassifier.ARGUMENT);
    }

    @Test
    void otherExceptionsAreNotOfTheApplication() {
        assertThat(classifier.classify(new IllegalStateException("x"))).isEmpty();
    }
}

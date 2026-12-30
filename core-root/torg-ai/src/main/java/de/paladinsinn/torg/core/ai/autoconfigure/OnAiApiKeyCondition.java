/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.autoconfigure;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

/** Matches only if {@code torg.ai.api-key} has a text; an empty value counts as missing (ADR-071). */
class OnAiApiKeyCondition extends SpringBootCondition {
    static final String PROPERTY = "torg.ai.api-key";

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        if (StringUtils.hasText(context.getEnvironment().getProperty(PROPERTY))) {
            return ConditionOutcome.match(PROPERTY + " is set");
        }
        return ConditionOutcome.noMatch(PROPERTY + " is missing or empty");
    }
}

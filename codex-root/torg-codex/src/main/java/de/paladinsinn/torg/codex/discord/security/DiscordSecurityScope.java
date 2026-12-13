/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import org.springframework.core.task.TaskDecorator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Runs Discord work with exactly the authentication of the requesting Discord user (constitution Principle II,
 * async context propagation). Censoring and access decisions then come from the single mechanism of the core,
 * which reads {@code ROLE_<codex-id>} from the {@link SecurityContextHolder}. The context is always cleared
 * afterwards so no worker thread keeps a leaked identity.
 */
public final class DiscordSecurityScope {

    private DiscordSecurityScope() {
    }

    /**
     * Executes {@code work} with the given authentication; an empty authentication means an anonymous free-tier
     * reader.
     *
     * @param authentication authentication of the Discord user, empty for unregistered users
     * @param work           work to execute
     * @param <T>            result type
     * @return the result of {@code work}
     */
    public static <T> T callAs(final Optional<Authentication> authentication, final Supplier<T> work) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        authentication.ifPresent(context::setAuthentication);
        SecurityContextHolder.setContext(context);
        try {
            return work.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /**
     * Task decorator for the Discord worker executor: every task starts and ends with an empty security context.
     *
     * @return the clearing decorator
     */
    public static TaskDecorator clearingTaskDecorator() {
        return runnable -> () -> {
            SecurityContextHolder.clearContext();
            try {
                runnable.run();
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }
}

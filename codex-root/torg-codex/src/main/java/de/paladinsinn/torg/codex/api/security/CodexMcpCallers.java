/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.api.McpCallerClassifier;
import de.paladinsinn.torg.core.mcp.api.McpCallerKind;
import de.paladinsinn.torg.core.mcp.api.McpCallerPolicy;
import org.springframework.security.core.Authentication;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The callers of the MCP server of the Torg Codex (ADR-070): the policies of the tools, which copy the rules of the
 * admin chains ({@link CodexSignIns}), and the kinds of the credentials that torg-mcp does not know.
 */
public final class CodexMcpCallers {
    /** The editorial sign-in: a profile credential with {@code chief-editor} or an {@code editors/<codex-id>}. */
    public static final String EDITORIAL = "codex-editorial";
    /** The role {@code admin} of a profile credential. */
    public static final String ADMIN = "codex-admin";
    /** The role {@code chief-editor} or {@code admin} of a profile credential. */
    public static final String CHIEF_EDITOR_OR_ADMIN = "codex-chief-editor-or-admin";

    private CodexMcpCallers() {
    }

    /**
     * A policy of the tools.
     *
     * @param name the name of the policy in {@code @McpAccess(policies = ...)}.
     * @param rule the rule on the authentication of the caller.
     */
    public record Policy(String name, Predicate<Authentication> rule) implements McpCallerPolicy {
        /**
         * Validates the policy.
         */
        public Policy {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(rule, "rule");
        }

        @Override
        public boolean permits(final McpCaller caller) {
            return caller.authenticated() && rule.test(caller.authentication());
        }
    }

    /**
     * @return the policy {@value #EDITORIAL}.
     */
    public static Policy editorial() {
        return new Policy(EDITORIAL, CodexSignIns::editorial);
    }

    /**
     * @return the policy {@value #ADMIN}.
     */
    public static Policy admin() {
        return new Policy(ADMIN, CodexSignIns::admin);
    }

    /**
     * @return the policy {@value #CHIEF_EDITOR_OR_ADMIN}.
     */
    public static Policy chiefEditorOrAdmin() {
        return new Policy(CHIEF_EDITOR_OR_ADMIN, ProfileCatalogRepeatPermission::permitted);
    }

    /**
     * The kinds of the credentials of the Torg Codex: the DriveThruRPG key in {@code Authorization: ApiKey}, whose rate
     * key is a digest of its customer (never the customer number), and the profile API key with the ownership of its
     * stored key.
     *
     * @return the classifier.
     */
    public static McpCallerClassifier classifier() {
        return CodexMcpCallers::classify;
    }

    private static Optional<McpCaller> classify(final Authentication authentication) {
        if (authentication instanceof CodexMcpReaderAuthentication reader) {
            return Optional.of(new McpCaller(McpCallerKind.API_KEY, reader,
                    "profile:" + reader.key().getPrincipal().profileId()));
        }
        if (CodexSignIns.readerLibrary(authentication)) {
            return Optional.of(new McpCaller(McpCallerKind.DRIVETHRU_KEY, authentication,
                    "drivethru:" + ApiKeyFingerprint.of("customer:" + authentication.getName()).value()));
        }
        return Optional.empty();
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.autoconfigure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The options of the MCP server of an application below {@code torg.mcp} (ADR-070).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = TorgMcpProperties.PREFIX)
public class TorgMcpProperties {
    /** The prefix of the options. */
    public static final String PREFIX = "torg.mcp";

    /** Whether the application offers the MCP server; off by default. */
    private boolean enabled;
    /** The URL for callers with a bearer token, which answers 401 without one. */
    private Sso sso = new Sso();
    /** The values of the header {@code Origin} that a request may carry; a request without the header is allowed. */
    private List<String> allowedOrigins = new ArrayList<>();
    /** The authorisation servers of the protected resource metadata (RFC 9728); empty for the issuer of the tokens. */
    private List<String> authorizationServers = new ArrayList<>();
    /** The scopes of the protected resource metadata (RFC 9728). */
    private List<String> scopes = new ArrayList<>();
    /** The switch of all writing tools. */
    private Writes writes = new Writes();
    /** The switches of the groups of tools, by the group of {@code @McpAccess}. */
    private Map<String, ToolGroup> tools = new LinkedHashMap<>();
    /** The rate limits per caller and replica. */
    private RateLimit rateLimit = new RateLimit();

    /**
     * @param group the group of a tool; empty for no group.
     * @return whether the group is switched on; a group without an entry is on.
     */
    public boolean groupEnabled(final String group) {
        ToolGroup entry = tools.get(group);
        return entry == null || entry.isEnabled();
    }

    /** The URL for callers with a bearer token. */
    @Getter
    @Setter
    public static class Sso {
        /** Whether the URL exists. */
        private boolean enabled = true;
        /** The path of the URL. */
        private String endpoint = "/mcp/sso";
    }

    /** The switch of all writing tools. */
    @Getter
    @Setter
    public static class Writes {
        /** Whether writing tools run. */
        private boolean enabled = true;
    }

    /** The switch of a group of tools. */
    @Getter
    @Setter
    public static class ToolGroup {
        /** Whether the tools of the group run. */
        private boolean enabled = true;
    }

    /** The rate limits per minute, caller, and replica. */
    @Getter
    @Setter
    public static class RateLimit {
        /** The default limit of the requests of an anonymous caller. */
        public static final int ANONYMOUS_PER_MINUTE = 60;
        /** The default limit of the requests of a caller with a credential. */
        public static final int CALLER_PER_MINUTE = 120;
        /** The default limit of the calls of writing tools. */
        public static final int WRITES_PER_MINUTE = 20;

        /** The requests of an anonymous caller, by client address. */
        private int anonymousPerMinute = ANONYMOUS_PER_MINUTE;
        /** The requests of a caller with a user profile or another credential, by profile. */
        private int profilePerMinute = CALLER_PER_MINUTE;
        /** The requests of a caller with a DriveThruRPG key, by the fingerprint of the key. */
        private int drivethruPerMinute = CALLER_PER_MINUTE;
        /** The calls of writing tools of a caller. */
        private int writesPerMinute = WRITES_PER_MINUTE;
    }
}

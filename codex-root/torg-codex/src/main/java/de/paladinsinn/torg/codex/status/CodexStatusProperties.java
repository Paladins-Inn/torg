/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.status;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The configuration of the link to the status page in the footer of the Torg Codex ({@code torg.codex.status-url}).
 *
 * @author klenkes74
 * @since 3.2.0
 */
@Getter
@Setter
@ConfigurationProperties("torg.codex")
public class CodexStatusProperties {
    /** The address of the status page. Empty: the footer shows no link. */
    private String statusUrl = "";

    /**
     * @return the address of the status page without surrounding blanks; {@code null} if none is configured.
     */
    public String link() {
        return statusUrl == null || statusUrl.isBlank() ? null : statusUrl.strip();
    }
}

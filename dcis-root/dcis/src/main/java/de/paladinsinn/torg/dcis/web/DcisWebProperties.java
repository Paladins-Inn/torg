/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The configuration of the layout of the DCIS pages ({@code dcis.status-url}).
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Getter
@Setter
@ConfigurationProperties("dcis")
public class DcisWebProperties {
    /** The address of the status page, which the footer links. Empty: the footer shows no link. */
    private String statusUrl = "";
}

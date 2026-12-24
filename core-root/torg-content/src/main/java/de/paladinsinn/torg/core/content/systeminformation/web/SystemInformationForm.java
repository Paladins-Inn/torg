/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The fields of the admin form of the system information (ADR-059), bound by Spring MVC: the texts as
 * {@code texts[<language>]}, the dates as {@code startDate} and {@code endDate} ({@code yyyy-MM-dd}), and the
 * {@code version} of the changed message. {@link SystemInformationViews} converts it from and to the use cases.
 */
@Getter
@Setter
@NoArgsConstructor
public class SystemInformationForm {
    /** The Markdown texts by language code. */
    private Map<String, String> texts = new LinkedHashMap<>();

    /** The first day of the time window; empty for at once. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** The last day of the time window; empty for until deleted. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** The version of the changed message; empty for a new message. */
    private Long version;
}

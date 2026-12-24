/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;

import java.util.List;

/**
 * One page of old system information messages (ADR-059).
 *
 * @param content       the messages of the page.
 * @param page          the page number, starting at 0.
 * @param size          the page size.
 * @param totalElements the number of old messages.
 */
public record SystemInformationPage(List<SystemInformation> content, int page, int size, long totalElements) {
    /** Copies the content. */
    public SystemInformationPage {
        content = List.copyOf(content);
    }

    /** @return the number of pages, at least 1. */
    public int totalPages() {
        return (int) Math.max(1, (totalElements + size - 1) / size);
    }
}

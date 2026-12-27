/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.admin;

import de.paladinsinn.torg.cen.web.AccountMenus;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.Paging;
import de.paladinsinn.torg.core.content.message.ToastSeverity;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationDetailView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationFormView;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow;

import java.util.List;
import java.util.function.Function;

/**
 * The model of the admin pages of the system information {@code cen/pages/systemInformation.jte} (ADR-059). At most
 * one of {@code detail}, {@code form}, and {@code rows} is filled; without all three, there is no current message.
 *
 * @param frame   the page frame.
 * @param text    the texts of the shared fragments of {@code torg-content}.
 * @param tab     the open entry of the sub menu, or {@code null} for a message that has no entry.
 * @param message the result of the last action, or {@code null}.
 * @param severity the severity of the message; {@code null} without one.
 * @param detail  one message, or {@code null}.
 * @param form    the form of a new or changed message, or {@code null}.
 * @param rows    the old messages of a page of the history, or {@code null}.
 * @param paging  the paging of the history, or {@code null}.
 */
public record SystemInformationPage(CenFrame frame, Function<String, String> text, Tab tab, String message,
                                    ToastSeverity severity,
                                    SystemInformationDetailView detail, SystemInformationFormView form,
                                    List<SystemInformationRow> rows, Paging paging) {
    /** The entries of the sub menu. */
    public enum Tab {
        /** The current message. */
        CURRENT("", "system-information.title.current"),
        /** The old messages. */
        HISTORY("/history", "system-information.action.history"),
        /** The form of a new message. */
        NEW("/new", "system-information.action.new");

        private final String path;
        private final String key;

        Tab(final String path, final String key) {
            this.path = path;
            this.key = key;
        }

        /**
         * @return the path of the page without the context path.
         */
        public String path() {
            return AccountMenus.SYSTEM_INFORMATION + path;
        }

        /**
         * @return the key of the label in the texts of the shared fragments.
         */
        public String key() {
            return key;
        }
    }
}

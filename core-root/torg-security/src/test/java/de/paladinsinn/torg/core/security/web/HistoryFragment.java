/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;

import java.nio.file.Path;

/** Renders the shared history of torg-persistence with the views of the profile pages (ADR-066). */
final class HistoryFragment {
    private static final TemplateEngine ENGINE = TemplateEngine.create(new DirectoryCodeResolver(
            Path.of("..", "torg-persistence", "src", "main", "resources", "torg-jte")),
            Path.of("target", "jte-history-test-classes"), ContentType.Html, HistoryFragment.class.getClassLoader());

    private HistoryFragment() {
    }

    static String render(final HistoryView view) {
        return render(HistoryView.VIEW, view);
    }

    static String render(final ChangesView view) {
        return render(ChangesView.VIEW, view);
    }

    private static String render(final String template, final Object view) {
        var output = new StringOutput();
        ENGINE.render(template + ".jte", view, output);
        return output.toString();
    }
}

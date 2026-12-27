/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * The link pickers of the editing page for its script (ADR-065): the search in the objects that CEN received from the
 * DCIS, and the check of a pasted Torg Codex address. CEN calls neither system.
 */
@Controller
@RequiredArgsConstructor
public class EditorLinkController {
    /** The template of the matches. */
    static final String VIEW = "cen/fragments/linkResults";
    private static final MediaType TEXT = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);

    private final ArticleEditorQuery articles;
    private final EditorCallerFactory callers;
    private final EditorViews views;
    private final MessageLocalizer texts;

    /**
     * @param query          a part of the name.
     * @param authentication the authentication of the editor.
     * @param locale         the language of the page.
     * @param model          the model.
     * @return the template of the matches.
     */
    @GetMapping("/editor/links")
    public String links(@RequestParam(name = "q", defaultValue = "") final String query,
                        final Authentication authentication, final Locale locale, final Model model) {
        model.addAttribute("links", views.links(texts.forLocale(locale), callers.from(authentication), query));
        return VIEW;
    }

    /**
     * @param url    the pasted address.
     * @param text   the text of the link.
     * @param locale the language of the page.
     * @return the Markdown link; 422 with the reason for an address outside the Torg Codex.
     */
    @GetMapping("/editor/codex-link")
    public ResponseEntity<String> codexLink(@RequestParam(name = "url", defaultValue = "") final String url,
                                            @RequestParam(name = "text", defaultValue = "") final String text,
                                            final Locale locale) {
        if (!articles.isCodexLink(url)) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).contentType(TEXT)
                    .body(texts.forLocale(locale).text("editor.error.codex-link"));
        }
        return ResponseEntity.ok().contentType(TEXT).body(MarkdownLinks.link(text, url));
    }
}

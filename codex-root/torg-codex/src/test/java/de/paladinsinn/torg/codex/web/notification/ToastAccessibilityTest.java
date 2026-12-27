/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationAction;
import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Toasts of the Torg Codex (A11Y-15, ADR-024): a toast with an action stays until the user closes it, and a toast has no
 * live role of its own, because notifications.js announces it once through the one live region of the layout.
 */
class ToastAccessibilityTest {
    private final ToastViewModelMapper mapper = new ToastViewModelMapperImpl();

    @Test
    void anInformationWithoutActionClosesItselfAfterItsDelay() {
        ToastPresentation presentation = mapper.toViewModel(notification(NotificationSeverity.INFO, null))
                .presentation();

        assertThat(presentation.autoHide()).isTrue();
        assertThat(presentation.delayMs()).isEqualTo(ToastViewModelMapper.AUTO_DISMISS_DELAY_MS);
    }

    @Test
    void aToastWithAnActionStaysUntilClosed() {
        ToastPresentation presentation = mapper.toViewModel(notification(NotificationSeverity.SUCCESS,
                NotificationAction.reloadCurrentPage("Reload page"))).presentation();

        assertThat(presentation.autoHide()).isFalse();
        assertThat(presentation.delayMs()).isZero();
    }

    @Test
    void anErrorStaysUntilClosed() {
        assertThat(mapper.toPresentation(NotificationSeverity.ERROR, false).autoHide()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"codex/fragments/toasts.jte", "admin/fragments/toasts.jte"})
    void theToastsHaveNoLiveRoleOfTheirOwnAndHideTheirIcons(final String template) {
        List<ToastViewModel> toasts = List.of(
                mapper.toViewModel(notification(NotificationSeverity.ERROR, null)),
                mapper.toViewModel(notification(NotificationSeverity.INFO,
                        NotificationAction.reloadCurrentPage("Reload page"))));

        String html = render(template, Map.of("toasts", toasts));

        assertThat(html).doesNotContain("role=", "aria-live", "aria-atomic")
                .contains("data-bs-autohide=\"false\"", "aria-hidden=\"true\"></i>Reload page")
                .doesNotContain("data-bs-autohide=\"true\"");
    }

    @Test
    void theReaderLayoutHasOneEmptyPoliteLiveRegion() {
        assertOneLiveRegion(render("codex/layout/page.jte", Map.of(
                "nav", de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel.create(null, false),
                "content", (gg.jte.Content) output -> output.writeContent("<p>Body</p>"))));
    }

    @Test
    void theAdminLayoutHasOneEmptyPoliteLiveRegion() {
        assertOneLiveRegion(render("admin/layout/page.jte", Map.of(
                "content", (gg.jte.Content) output -> output.writeContent("<p>Body</p>"))));
    }

    private static void assertOneLiveRegion(final String html) {
        assertThat(html).contains("<div id=\"codex-live\" class=\"visually-hidden\" role=\"status\" aria-live=\"polite\""
                + " aria-atomic=\"true\"></div>");
        assertThat(html.indexOf("id=\"codex-live\"")).isEqualTo(html.lastIndexOf("id=\"codex-live\""));
    }

    private static UserNotification notification(final NotificationSeverity severity, final NotificationAction action) {
        return new UserNotification(UUID.randomUUID(), severity, "Title", "Message", Instant.now(), action);
    }

    private static String render(final String template, final Map<String, Object> params) {
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(template, params, output);
        return output.toString();
    }
}

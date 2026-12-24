/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class SystemInformationViewsTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Function<OffsetDateTime, String> FORMAT = value -> value.atZoneSameInstant(BERLIN)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

    private final SystemInformationViews views = new SystemInformationViews(new ArticleRenderer(),
            new SystemInformationPolicy(List.of("en", "de", "fr"), "en", 50), new DateOnlySystemInformationFormTimes(),
            Clock.fixed(Instant.from(NOW), ZoneOffset.UTC));
    private final UUID id = UUID.randomUUID();

    private SystemInformation message(final SystemInformationStatus status, final OffsetDateTime start,
                                      final OffsetDateTime end) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", "**Maintenance** <img src=x onerror=alert(1)>");
        texts.put("de", "Wartung");
        return SystemInformation.builder().id(id).texts(texts).start(start).end(end).status(status)
                .created(NOW.minusDays(1)).modified(NOW.minusHours(1))
                .archived(status == SystemInformationStatus.ARCHIVED ? NOW : null).version(7L).build();
    }

    @Test
    void buildsARowWithLocalTimes() {
        var row = views.row(message(SystemInformationStatus.ARCHIVED, NOW.minusDays(2), null), FORMAT, "/d", "/e");

        assertThat(row.id()).isEqualTo(id);
        assertThat(row.excerpt()).startsWith("**Maintenance**");
        assertThat(row.start()).isEqualTo("2026-12-22 13:00");
        assertThat(row.end()).isNull();
        assertThat(row.archived()).isEqualTo("2026-12-24 13:00");
        assertThat(row.current()).isFalse();
        assertThat(row.detailUrl()).isEqualTo("/d");
        assertThat(row.editUrl()).isEqualTo("/e");
    }

    @Test
    void buildsTheDetailWithSanitisedTexts() {
        var detail = views.detail(message(SystemInformationStatus.CURRENT, null, NOW.plusDays(1)), FORMAT, "/e",
                "/delete", "/back", "_csrf", "token");

        assertThat(detail.current()).isTrue();
        assertThat(detail.shown()).isTrue();
        assertThat(detail.texts()).extracting(SystemInformationTextBlock::language).containsExactly("en", "de");
        assertThat(detail.texts().getFirst().label()).isEqualTo("English");
        assertThat(detail.texts().get(1).label()).isEqualTo("Deutsch");
        assertThat(detail.texts().getFirst().html()).contains("<strong>Maintenance</strong>").doesNotContain("onerror");
        assertThat(detail.start()).isNull();
        assertThat(detail.end()).isEqualTo("2026-12-25 13:00");
        assertThat(detail.created()).isEqualTo("2026-12-23 13:00");
        assertThat(detail.modified()).isEqualTo("2026-12-24 12:00");
        assertThat(detail.archived()).isNull();
        assertThat(detail.deleteAction()).isEqualTo("/delete");
        assertThat(detail.csrfParameter()).isEqualTo("_csrf");
        assertThat(detail.csrfToken()).isEqualTo("token");
        assertThat(detail.backUrl()).isEqualTo("/back");
        assertThat(detail.editUrl()).isEqualTo("/e");
        assertThat(detail.id()).isEqualTo(id);
    }

    @Test
    void anOldMessageHasNoDeleteButton() {
        var detail = views.detail(message(SystemInformationStatus.ARCHIVED, null, null), FORMAT, "/e", "/delete",
                "/back", null, null);

        assertThat(detail.deleteAction()).isNull();
        assertThat(detail.shown()).isFalse();
    }

    @Test
    void fillsTheFormWithLocalDates() {
        var form = views.form(message(SystemInformationStatus.CURRENT, OffsetDateTime.parse("2026-12-23T23:00:00Z"),
                OffsetDateTime.parse("2026-12-26T22:59:59Z")), BERLIN);

        assertThat(form.getTexts()).containsEntry("de", "Wartung");
        assertThat(form.getStartDate()).isEqualTo(LocalDate.parse("2026-12-24"));
        assertThat(form.getEndDate()).isEqualTo(LocalDate.parse("2026-12-26"));
        assertThat(form.getVersion()).isEqualTo(7L);

        var open = views.form(message(SystemInformationStatus.CURRENT, null, null), BERLIN);
        assertThat(open.getStartDate()).isNull();
        assertThat(open.getEndDate()).isNull();

        var empty = views.form(null, BERLIN);
        assertThat(empty.getTexts()).isEmpty();
        assertThat(empty.getVersion()).isNull();
    }

    @Test
    void convertsTheDatesToTheStartAndEndOfTheLocalDay() {
        var form = new SystemInformationForm();
        form.getTexts().put("en", "Maintenance");
        form.setStartDate(LocalDate.parse("2026-12-24"));
        form.setEndDate(LocalDate.parse("2026-12-26"));

        var draft = views.draft(form, BERLIN, null);

        assertThat(draft.texts()).containsEntry("en", "Maintenance");
        assertThat(draft.start()).isEqualTo(OffsetDateTime.parse("2026-12-24T00:00:00+01:00"));
        assertThat(draft.end()).isEqualTo(OffsetDateTime.parse("2026-12-26T23:59:59+01:00"));

        form.setStartDate(null);
        form.setEndDate(null);
        assertThat(views.draft(form, BERLIN, null).start()).isNull();
        assertThat(views.draft(form, BERLIN, null).end()).isNull();
    }

    @Test
    void anUnchangedDateKeepsTheExactTimestampOfTheMessage() {
        var start = OffsetDateTime.parse("2026-12-24T09:30:00Z");
        var end = OffsetDateTime.parse("2026-12-26T18:15:00Z");
        var original = message(SystemInformationStatus.ARCHIVED, start, end);
        var form = views.form(original, BERLIN);

        var unchanged = views.draft(form, BERLIN, original);
        assertThat(unchanged.start()).isEqualTo(start);
        assertThat(unchanged.end()).isEqualTo(end);

        form.setEndDate(LocalDate.parse("2026-12-27"));
        var moved = views.draft(form, BERLIN, original);
        assertThat(moved.start()).isEqualTo(start);
        assertThat(moved.end()).isEqualTo(OffsetDateTime.parse("2026-12-27T23:59:59+01:00"));

        var withoutWindow = message(SystemInformationStatus.ARCHIVED, null, null);
        assertThat(views.draft(form, BERLIN, withoutWindow).start())
                .isEqualTo(OffsetDateTime.parse("2026-12-24T00:00:00+01:00"));
    }

    @Test
    void theFormViewShowsOneFieldPerLanguageAndTheErrorsAtTheirFields() {
        var form = new SystemInformationForm();
        form.getTexts().put("DE", " Wartung ");
        form.setStartDate(LocalDate.parse("2026-12-26"));
        form.setVersion(2L);
        var violations = List.of(
                new SystemInformationViolation("texts.en", SystemInformationViolation.REQUIRED, "missing"),
                new SystemInformationViolation("texts.en", SystemInformationViolation.LENGTH, "second error"),
                new SystemInformationViolation("texts.xx", SystemInformationViolation.UNKNOWN_LANGUAGE, "unknown"),
                new SystemInformationViolation("start", SystemInformationViolation.DATE_TIME, "start"),
                new SystemInformationViolation("end", SystemInformationViolation.PERIOD, "period"),
                new SystemInformationViolation("version", SystemInformationViolation.REQUIRED, "version"),
                new SystemInformationViolation(null, "violation.other", "none"));
        Function<String, String> text = SystemInformationTexts.forLocale(Locale.ENGLISH);

        var view = views.formView(form, "/save", "/cancel", violations, text, "_csrf", "token");

        assertThat(view.texts()).extracting(SystemInformationTextField::language).containsExactly("en", "de", "fr");
        assertThat(view.texts().getFirst().required()).isTrue();
        assertThat(view.texts().getFirst().error()).isEqualTo("This value is required.");
        assertThat(view.texts().getFirst().id()).isEqualTo("system-information-text-en");
        assertThat(view.texts().get(1).value()).isEqualTo("Wartung");
        assertThat(view.texts().get(1).required()).isFalse();
        assertThat(view.texts().get(2).value()).isEmpty();
        assertThat(view.texts().get(2).label()).isEqualTo("Français");
        assertThat(view.startError()).isEqualTo("The date is not valid.");
        assertThat(view.endError()).isEqualTo("The end must be after the start.");
        assertThat(view.errors()).containsExactlyInAnyOrder("This value is required.", "system-information.violation.other",
                "The language is not configured.");
        assertThat(view.startDate()).isEqualTo("2026-12-26");
        assertThat(view.endDate()).isEmpty();
        assertThat(view.version()).isEqualTo(2L);
        assertThat(view.maxLength()).isEqualTo(50);
        assertThat(view.action()).isEqualTo("/save");
        assertThat(view.cancelUrl()).isEqualTo("/cancel");
        assertThat(view.csrfParameter()).isEqualTo("_csrf");
        assertThat(view.csrfToken()).isEqualTo("token");
    }

    @Test
    void anUnknownLanguageIsLabelledWithItsCode() {
        assertThat(SystemInformationViews.label("qqq")).isEqualTo("qqq");
        assertThat(SystemInformationViews.label("")).isEmpty();
        assertThat(SystemInformationViews.label("es")).isEqualTo("Español");
    }
}

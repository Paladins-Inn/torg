/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistContextQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.AssistRefusedException;
import de.paladinsinn.torg.cen.application.port.out.ArticleWriterException;
import de.paladinsinn.torg.cen.application.port.out.ArticleWriterPort;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import lombok.extern.slf4j.Slf4j;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The AI assistance of the editors (ADR-071). It holds no transaction: it reads with {@link ArticleAssistContextQuery},
 * calls the AI service, and reads the consents again before it answers.
 *
 * <p>Data of an operative goes to the AI service only with a consent of its handler that covers the AI processing
 * ({@link SourceObject#coversAiProcessing()}, ADR-041). An article about an operative without it is refused, a member of a
 * team without it is left out, and a text that links an operative without it is not translated. The operatives appear as
 * placeholders {@code {{opN}}}; the answer gets their links back. An answer that links or shows an address that the request
 * did not hold is refused; a text that is too long is cut at the end of a paragraph.</p>
 */
@Slf4j
public class ArticleAssistantService implements ArticleAssistant {
    private final ArticleAssistContextQuery context;
    private final ArticleWriterPort writer;
    private final LinkPolicy links;

    /**
     * @param context the reads of the assistance.
     * @param writer  the AI service.
     * @param links   the link rules.
     */
    public ArticleAssistantService(final ArticleAssistContextQuery context, final ArticleWriterPort writer,
                                   final LinkPolicy links) {
        this.context = Objects.requireNonNull(context, "context");
        this.writer = Objects.requireNonNull(writer, "writer");
        this.links = Objects.requireNonNull(links, "links");
    }

    @Override
    public boolean isAvailable() {
        return writer.isAvailable();
    }

    @Override
    public Optional<FormulationData> formulationData(final EditorCaller caller, final UUID article) {
        try {
            return context.context(caller, article).filter(found -> usable(found.source()))
                    .map(found -> prepare(found, new OperativePlaceholders()).data());
        } catch (AssistRefusedException noConsent) {
            return Optional.empty();
        }
    }

    @Override
    public Formulation formulate(final EditorCaller caller, final UUID article) {
        requireAvailable();
        ArticleAssistContextQuery.Context found = context.context(caller, article)
                .orElseThrow(() -> new ArticleNotFoundException(article));
        if (!usable(found.source())) {
            throw new AssistRefusedException(AssistRefusedException.NO_SOURCE);
        }
        OperativePlaceholders placeholders = new OperativePlaceholders();
        Prepared prepared = prepare(found, placeholders);
        ArticleWriterPort.WrittenArticle written = call(() -> writer.formulate(prepared.data().text()));
        String title = Objects.toString(written.title(), "").strip();
        String teaser = Objects.toString(written.teaser(), "");
        String text = Objects.toString(written.text(), "");
        if (OperativePlaceholders.hasPlaceholder(title) || !AssistText.linksOnly(teaser + "\n\n" + text, List.of())) {
            log.info("AI answer refused. purpose=formulate article={} reason=links", article);
            throw new AssistRefusedException(AssistRefusedException.INVALID_OUTPUT);
        }
        requireConsents(prepared.operatives());
        String restoredTeaser = restore(placeholders, teaser, true);
        String restoredText = restore(placeholders, text, true);
        String fittedTeaser = AssistText.fit(restoredTeaser, ArticleField.TEASER.maxLength());
        String fittedText = AssistText.fit(restoredText, ArticleField.TEXT.maxLength());
        String fittedTitle = AssistText.fit(title, ArticleField.TITLE.maxLength());
        // The renderer of the pages reads only the links of the operatives from the result.
        requireLinksOnly(fittedTeaser, placeholders.urls());
        requireLinksOnly(fittedText, placeholders.urls());
        boolean shortened = fittedTitle.length() + fittedTeaser.length() + fittedText.length()
                < title.length() + restoredTeaser.length() + restoredText.length();
        return new Formulation(new ArticleVariant(ArticleLanguage.DEFAULT, fittedTitle, fittedTeaser, fittedText, "",
                true), shortened);
    }

    @Override
    public Translation translate(final EditorCaller caller, final UUID article, final ArticleField field,
                                 final String from, final String text, final List<String> targets) {
        requireAvailable();
        Objects.requireNonNull(field, "field");
        String source = Objects.toString(text, "");
        ArticleAssistContextQuery.Context found = context.context(caller, article)
                .orElseThrow(() -> new ArticleNotFoundException(article));
        if (source.isBlank()) {
            throw new AssistRefusedException(AssistRefusedException.EMPTY);
        }
        if (source.length() > field.maxLength()) {
            throw new AssistRefusedException(AssistRefusedException.TOO_LONG);
        }
        Set<SourceRef> linked = named(found, context.linkedOperatives(new ArticleVariant(from, "", "", source)));
        requireConsents(linked);
        OperativePlaceholders placeholders = new OperativePlaceholders();
        String protectedText = placeholders.protect(source);
        List<String> allowed = List.copyOf(AssistText.addresses(protectedText));
        List<String> sourceLinks = context.addresses(source);
        Map<String, String> texts = new LinkedHashMap<>();
        Map<String, String> failures = new LinkedHashMap<>();
        Set<String> shortened = new TreeSet<>();
        for (String target : languages(from, targets)) {
            try {
                String answer = Objects.toString(call(() -> writer.translate(field, from, target, protectedText)), "");
                if (!AssistText.linksOnly(answer, allowed)) {
                    throw new AssistRefusedException(AssistRefusedException.INVALID_OUTPUT);
                }
                String restored = placeholders.restore(field.markdown() ? answer : answer.strip(), field.markdown());
                String fitted = AssistText.fit(restored, field.maxLength());
                // The renderer of the pages reads only links of the source text from the result.
                requireLinksOnly(fitted, sourceLinks);
                if (fitted.length() < restored.length()) {
                    shortened.add(target);
                }
                texts.put(target, fitted);
            } catch (AssistRefusedException failed) {
                failures.put(target, failed.getReason());
            } catch (IllegalArgumentException unknownPlaceholder) {
                failures.put(target, AssistRefusedException.INVALID_OUTPUT);
            }
        }
        if (!texts.isEmpty()) {
            requireConsents(linked);
        }
        log.info("AI translation done. article={} field={} languages={} failures={}", article, field.code(),
                texts.size(), failures.size());
        return new Translation(texts, failures, shortened);
    }

    /**
     * The operatives whose data a text of the article can hold: the linked ones, the operative of an article about an
     * operative, and the members of the team of the source.
     */
    private static Set<SourceRef> named(final ArticleAssistContextQuery.Context found, final Set<SourceRef> linked) {
        Set<SourceRef> named = new LinkedHashSet<>(linked);
        if (found.article().source().kind() == SourceKind.OPERATIVE) {
            named.add(found.article().source());
        }
        if (found.source() != null) {
            found.source().team().stream().map(TeamMember::ref).forEach(named::add);
        }
        return named;
    }

    /** Checks the text with the links of the operatives again: it links only the allowed addresses. */
    private void requireLinksOnly(final String restored, final Collection<String> allowed) {
        if (!allowed.containsAll(context.addresses(restored))) {
            throw new AssistRefusedException(AssistRefusedException.INVALID_OUTPUT);
        }
    }

    private static List<String> languages(final String from, final List<String> targets) {
        Set<String> wanted = new LinkedHashSet<>(targets);
        List<String> languages = new ArrayList<>();
        for (ArticleLanguage language : ArticleLanguage.values()) {
            if (!language.code().equals(from) && wanted.contains(language.code())) {
                languages.add(language.code());
            }
        }
        return languages;
    }

    private void requireAvailable() {
        if (!writer.isAvailable()) {
            throw new AssistRefusedException(AssistRefusedException.UNAVAILABLE);
        }
    }

    private static boolean usable(final SourceObject source) {
        return source != null && !source.isDeleted() && source.isUsable();
    }

    private static String restore(final OperativePlaceholders placeholders, final String answer,
                                  final boolean markdown) {
        try {
            return placeholders.restore(answer, markdown);
        } catch (IllegalArgumentException unknownPlaceholder) {
            throw new AssistRefusedException(AssistRefusedException.INVALID_OUTPUT);
        }
    }

    /** Calls the AI service; its failure becomes a refusal with the same reason. */
    private static <T> T call(final java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (ArticleWriterException failed) {
            throw new AssistRefusedException(failed.getReason());
        }
    }

    /**
     * Reads the consents and refuses if one of the operatives has none that covers the AI processing; a missing copy counts
     * as no consent.
     */
    private void requireConsents(final Collection<SourceRef> operatives) {
        if (operatives.isEmpty()) {
            return;
        }
        Map<SourceRef, SourceObject> copies = context.operatives(operatives);
        Set<SourceRef> missing = operatives.stream()
                .filter(operative -> copies.get(operative) == null || !copies.get(operative).coversAiProcessing())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!missing.isEmpty()) {
            log.info("AI request refused for the consent of operatives. missing={}", missing.size());
            throw new AssistRefusedException(AssistRefusedException.CONSENT, missing);
        }
    }

    /**
     * The data of a formulation with the operatives whose data it holds.
     *
     * @param data       the data.
     * @param operatives the operatives whose data it holds.
     */
    private record Prepared(FormulationData data, Set<SourceRef> operatives) {
    }

    /**
     * Builds the data of a formulation: the fields of the source copy that a news text may use, and for a debrief or report
     * the members of the team whose handlers consent to the AI processing (ADR-065, ADR-071).
     */
    private Prepared prepare(final ArticleAssistContextQuery.Context found, final OperativePlaceholders placeholders) {
        SourceObject source = found.source();
        Set<SourceRef> operatives = new LinkedHashSet<>();
        StringBuilder data = new StringBuilder();
        line(data, "Kind of event", source.ref().kind().area());
        line(data, "Faction of the article", found.article().faction());
        if (source.ref().kind() == SourceKind.OPERATIVE) {
            // The source is the copy of the operative.
            if (!source.coversAiProcessing()) {
                throw new AssistRefusedException(AssistRefusedException.CONSENT, Set.of(source.ref()));
            }
            operatives.add(source.ref());
            line(data, "Operative", placeholders.add(source.ref(), source.name(), links.dcisUrl(source.ref())));
            line(data, "Experience points", source.xp() == null ? null : source.xp().toString());
        } else {
            line(data, "Name", source.name());
        }
        line(data, "Core Earth Date", source.ced() == null ? null : source.ced().toString());
        line(data, "Date of the game", source.happened() == null ? null
                : source.happened().atZone(ZoneOffset.UTC).toLocalDate().toString());
        line(data, "Outcome", source.outcome());
        block(data, "Description", source.summary());
        block(data, "Long text", source.longText());
        int omitted = 0;
        List<String> members = new ArrayList<>();
        for (TeamMember member : source.team()) {
            SourceObject operative = found.operatives().get(member.ref());
            if (operative == null || !operative.coversAiProcessing()) {
                omitted++;
                continue;
            }
            operatives.add(member.ref());
            StringBuilder entry = new StringBuilder("- ")
                    .append(placeholders.add(member.ref(), operative.name(), links.dcisUrl(member.ref())));
            if (member.outcome() != null) {
                entry.append(", personal outcome: ").append(member.outcome());
            }
            if (member.description() != null && !member.description().isBlank()) {
                entry.append("\n  Personal debrief: ").append(member.description().strip().replace("\n", "\n  "));
            }
            members.add(entry.toString());
        }
        if (!members.isEmpty()) {
            data.append("Team:\n").append(String.join("\n", members)).append('\n');
        }
        return new Prepared(new FormulationData(data.toString(), omitted), operatives);
    }

    private static void line(final StringBuilder data, final String name, final String value) {
        if (value != null && !value.isBlank()) {
            data.append(name).append(": ").append(value.strip()).append('\n');
        }
    }

    private static void block(final StringBuilder data, final String name, final String value) {
        if (value != null && !value.isBlank()) {
            data.append(name).append(":\n").append(value.strip()).append('\n');
        }
    }
}

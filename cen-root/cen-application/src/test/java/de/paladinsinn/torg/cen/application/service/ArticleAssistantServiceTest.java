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
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The AI assistance of the editors (ADR-071): the data that goes to the AI service, the consents that it needs before and
 * after the request, the placeholders of the operatives, and the checks of the answer. All data is synthetic.
 */
class ArticleAssistantServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final LinkPolicy LINKS = new LinkPolicy("https://dcis.example.org", "https://codex.example.org");
    private static final EditorCaller EDITOR = new EditorCaller(new UUID(0, 0xe1), false, Set.of("synthetic-faction"));
    private static final EditorCaller STRANGER = new EditorCaller(new UUID(0, 0xe2), false, Set.of("delphi-council"));
    private static final SourceRef DEBRIEF = new SourceRef(SourceKind.DEBRIEF, new UUID(0, 1));
    private static final SourceRef ALLOWED = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa1));
    private static final SourceRef NAMING_ONLY = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa2));
    private static final String ALLOWED_URL = "https://dcis.example.org/operative/" + ALLOWED.id();

    private InMemoryStores.Articles articles;
    private InMemoryStores.Sources sources;
    private FakeWriter writer;
    private ArticleAssistantService service;
    private Article article;
    private Article mission;

    @BeforeEach
    void setUp() {
        articles = new InMemoryStores.Articles();
        sources = new InMemoryStores.Sources();
        writer = new FakeWriter();
        service = new ArticleAssistantService(new ArticleAssistContextService(articles, sources, InMemoryStores.LINKS),
                writer, LINKS);
        operative(ALLOWED, "SYN Allowed", SourceObjectTestDeclarations.AI);
        operative(NAMING_ONLY, "SYN Named", SourceObjectTestDeclarations.NAMING);
        source(SourceObject.builder().ref(DEBRIEF).version(1).name("SYN Mission").summary("SYN description")
                .outcome("GOOD").ced(LocalDate.parse("2026-03-01")).happened(NOW).factions(Set.of("synthetic-faction"))
                .team(List.of(new TeamMember(ALLOWED.id(), "SYN personal\ndebrief", "GOOD"),
                        new TeamMember(NAMING_ONLY.id(), "SYN hidden", "BAD"),
                        new TeamMember(new UUID(0, 0xa3), "SYN unknown", null))).build());
        article = articles.put(Article.draft(new UUID(0, 0x10), "synthetic-faction", DEBRIEF,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        SourceRef missionRef = new SourceRef(SourceKind.MISSION, new UUID(0, 0xd1));
        source(SourceObject.builder().ref(missionRef).version(1).name("SYN Mission").build());
        mission = articles.put(Article.draft(new UUID(0, 0x19), "synthetic-faction", missionRef,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
    }

    /** The declarations of the consents of the synthetic operatives. */
    private static final class SourceObjectTestDeclarations {
        static final String AI = SourceObject.AI_PROCESSING_DECLARATION;
        static final String NAMING = "2026-12-29";
    }

    private void operative(final SourceRef ref, final String name, final String declaration) {
        source(SourceObject.builder().ref(ref).version(1).name(name).summary("SYN operative").xp(5).newsConsent(true)
                .newsConsentDeclaration(declaration).build());
    }

    private void source(final SourceObject object) {
        sources.save(new SourceRecord(object, NOW));
    }

    @Test
    void theDataNamesOnlyOperativesWithAConsentToTheAiProcessing() {
        ArticleAssistant.FormulationData data = service.formulationData(EDITOR, article.id()).orElseThrow();

        assertThat(data.text()).isEqualTo("""
                Kind of event: debrief
                Faction of the article: synthetic-faction
                Name: SYN Mission
                Core Earth Date: 2026-03-01
                Date of the game: 2026-12-31
                Outcome: GOOD
                Description:
                SYN description
                Team:
                - {{op1}}, personal outcome: GOOD
                  Personal debrief: SYN personal
                  debrief
                """);
        assertThat(data.omitted()).isEqualTo(2);
        assertThat(data.text()).doesNotContain("SYN Allowed", "SYN Named", "SYN hidden");
        assertThat(service.formulationData(STRANGER, article.id())).isEmpty();
        assertThat(service.isAvailable()).isTrue();
    }

    @Test
    void aFormulationTurnsThePlaceholdersIntoLinks() {
        writer.article = new ArticleWriterPort.WrittenArticle(" SYN Headline ", "{{op1}} returns.",
                "Text about {{ op1 }}.\n\nMore.");

        ArticleAssistant.Formulation result = service.formulate(EDITOR, article.id());

        assertThat(result.variant()).isEqualTo(new ArticleVariant("en", "SYN Headline",
                "[SYN Allowed](" + ALLOWED_URL + ") returns.", "Text about [SYN Allowed](" + ALLOWED_URL + ").\n\nMore.",
                "", true));
        assertThat(result.shortened()).isFalse();
        assertThat(writer.data).contains("{{op1}}").doesNotContain("SYN Allowed");
    }

    @Test
    void aLongAnswerIsCutAtTheEndOfAParagraph() {
        writer.article = new ArticleWriterPort.WrittenArticle("T".repeat(250), "SYN", "SYN\n\n" + "x".repeat(60000));
        ArticleAssistant.Formulation result = service.formulate(EDITOR, article.id());
        assertThat(result.shortened()).isTrue();
        assertThat(result.variant().text()).isEqualTo("SYN");
        assertThat(result.variant().title()).hasSize(200);

        writer.article = new ArticleWriterPort.WrittenArticle("SYN", "y ".repeat(1500), "SYN");
        assertThat(service.formulate(EDITOR, article.id()).shortened()).isTrue();
        writer.article = new ArticleWriterPort.WrittenArticle("SYN", "SYN", "z".repeat(60000));
        assertThat(service.formulate(EDITOR, article.id()).variant().text()).hasSize(ArticleVariant.MAX_TEXT);
    }

    @Test
    void anAnswerWithALinkOrAnUnknownPlaceholderIsRefused() {
        for (ArticleWriterPort.WrittenArticle answer : List.of(
                new ArticleWriterPort.WrittenArticle("{{op1}} wins", "SYN", "SYN"),
                new ArticleWriterPort.WrittenArticle("SYN", "See https://example.org", "SYN"),
                new ArticleWriterPort.WrittenArticle("SYN", "SYN", "![x](image:00000000-0000-0000-0000-000000000001)"),
                new ArticleWriterPort.WrittenArticle("SYN", "SYN", "{{op9}}"),
                new ArticleWriterPort.WrittenArticle("SYN", "{{op0}}", "SYN"))) {
            writer.article = answer;
            assertThatThrownBy(() -> service.formulate(EDITOR, article.id())).isInstanceOf(AssistRefusedException.class)
                    .extracting("reason").isEqualTo(AssistRefusedException.INVALID_OUTPUT);
        }
        writer.article = new ArticleWriterPort.WrittenArticle(null, null, null);
        assertThat(service.formulate(EDITOR, article.id()).variant().title()).isEmpty();
    }

    @Test
    void aConsentThatEndsDuringTheRequestDiscardsTheAnswer() {
        writer.article = new ArticleWriterPort.WrittenArticle("SYN", "{{op1}}", "SYN");
        writer.during = () -> operative(ALLOWED, "SYN Allowed", SourceObjectTestDeclarations.NAMING);

        assertThatThrownBy(() -> service.formulate(EDITOR, article.id())).isInstanceOf(AssistRefusedException.class)
                .satisfies(refused -> assertThat(((AssistRefusedException) refused).getOperatives())
                        .containsExactly(ALLOWED))
                .extracting("reason").isEqualTo(AssistRefusedException.CONSENT);
    }

    @Test
    void anArticleAboutAnOperativeNeedsItsConsentToTheAiProcessing() {
        Article allowed = articles.put(Article.draft(new UUID(0, 0x11), "synthetic-faction", ALLOWED,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        Article named = articles.put(Article.draft(new UUID(0, 0x12), "synthetic-faction", NAMING_ONLY,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));

        assertThat(service.formulationData(EDITOR, allowed.id()).orElseThrow().text()).isEqualTo("""
                Kind of event: operative
                Faction of the article: synthetic-faction
                Operative: {{op1}}
                Experience points: 5
                Description:
                SYN operative
                """);
        assertThat(service.formulationData(EDITOR, named.id())).isEmpty();
        SourceRef young = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa5));
        source(SourceObject.builder().ref(young).version(1).name("SYN Young").newsConsent(true)
                .newsConsentDeclaration(SourceObjectTestDeclarations.AI).build());
        Article withoutXp = articles.put(Article.draft(new UUID(0, 0x18), "synthetic-faction", young,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        assertThat(service.formulationData(EDITOR, withoutXp.id()).orElseThrow().text())
                .doesNotContain("Experience points");
        assertThatThrownBy(() -> service.formulate(EDITOR, named.id())).isInstanceOf(AssistRefusedException.class)
                .extracting("reason").isEqualTo(AssistRefusedException.CONSENT);
        source(SourceObject.builder().ref(new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa4))).version(1).build());
        Article withoutConsent = articles.put(Article.draft(new UUID(0, 0x13), "synthetic-faction",
                new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa4)), new ArticleVariant("en", "SYN", "SYN", "SYN"),
                NOW));
        assertThat(service.formulationData(EDITOR, withoutConsent.id())).isEmpty();
    }

    @Test
    void anArticleWithoutUsableSourceIsRefused() {
        Article gone = articles.put(Article.draft(new UUID(0, 0x14), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, new UUID(0, 0xb1)), new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        source(SourceObject.builder().ref(new SourceRef(SourceKind.MISSION, new UUID(0, 0xb2))).version(1)
                .deleted(NOW).build());
        Article deleted = articles.put(Article.draft(new UUID(0, 0x15), "synthetic-faction",
                new SourceRef(SourceKind.MISSION, new UUID(0, 0xb2)), new ArticleVariant("en", "SYN", "SYN", "SYN"),
                NOW));

        for (Article refused : List.of(gone, deleted)) {
            assertThat(service.formulationData(EDITOR, refused.id())).isEmpty();
            assertThatThrownBy(() -> service.formulate(EDITOR, refused.id()))
                    .isInstanceOf(AssistRefusedException.class).extracting("reason")
                    .isEqualTo(AssistRefusedException.NO_SOURCE);
        }
        assertThatThrownBy(() -> service.formulate(STRANGER, article.id())).isInstanceOf(ArticleNotFoundException.class);
        assertThatThrownBy(() -> service.translate(STRANGER, article.id(), ArticleField.TITLE, "en", "SYN",
                List.of("de"))).isInstanceOf(ArticleNotFoundException.class);
    }

    @Test
    void aSourceWithoutFieldsSendsItsKindOnly() {
        SourceRef note = new SourceRef(SourceKind.NOTE_TO_OPERATIVES, new UUID(0, 0xc1));
        source(SourceObject.builder().ref(note).version(1).name(" ").summary(" ").build());
        Article empty = articles.put(Article.draft(new UUID(0, 0x16), "synthetic-faction", note,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));

        assertThat(service.formulationData(EDITOR, empty.id()).orElseThrow().text()).isEqualTo("""
                Kind of event: note-to-operatives
                Faction of the article: synthetic-faction
                """);
        SourceRef report = new SourceRef(SourceKind.REPORT, new UUID(0, 0xc2));
        source(SourceObject.builder().ref(report).version(1).longText("SYN long")
                .team(List.of(new TeamMember(ALLOWED.id(), " ", null), new TeamMember(ALLOWED.id(), null, null)))
                .build());
        Article withTeam = articles.put(Article.draft(new UUID(0, 0x17), "synthetic-faction", report,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        assertThat(service.formulationData(EDITOR, withTeam.id()).orElseThrow().text()).endsWith("""
                Long text:
                SYN long
                Team:
                - {{op1}}
                - {{op1}}
                """);
    }

    @Test
    void aTranslationGoesToEveryChosenLanguageAndKeepsTheLinks() {
        String text = "[SYN Allowed](" + ALLOWED_URL + ") meets [the Codex](https://codex.example.org/x) and"
                + " ![SYN](image:00000000-0000-0000-0000-000000000001).";
        writer.translate = request -> request.replace("meets", "trifft");

        ArticleAssistant.Translation result = service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", text,
                List.of("de", "en", "xx", "fr"));

        assertThat(result.texts()).containsOnlyKeys("de", "fr");
        assertThat(result.texts().get("de")).isEqualTo("[SYN Allowed](" + ALLOWED_URL + ") trifft"
                + " [the Codex](https://codex.example.org/x) and ![SYN](image:00000000-0000-0000-0000-000000000001).");
        assertThat(writer.texts).allMatch(sent -> sent.startsWith("{{op1}} meets"));
        assertThat(result.failures()).isEmpty();
        assertThat(result.shortened()).isEmpty();
    }

    @Test
    void aFailedLanguageLeavesTheOthers() {
        writer.translate = request -> {
            String to = writer.targets.getLast();
            return switch (to) {
                case "de" -> throw new ArticleWriterException("timeout", null);
                case "fr" -> "Voir https://evil.example.org";
                case "es" -> "{{op7}}";
                default -> "SYN";
            };
        };

        ArticleAssistant.Translation result = service.translate(EDITOR, mission.id(), ArticleField.TITLE, "en",
                " SYN ", List.of("de", "fr", "es"));

        assertThat(result.texts()).isEmpty();
        assertThat(result.failures()).containsExactlyInAnyOrderEntriesOf(Map.of("de", "timeout",
                "fr", AssistRefusedException.INVALID_OUTPUT, "es", AssistRefusedException.INVALID_OUTPUT));
    }

    @Test
    void aLongTranslationIsCutAndATitleIsStripped() {
        writer.translate = request -> writer.targets.getLast().equals("de") ? " SYN Titel " : "S ".repeat(150);

        ArticleAssistant.Translation result = service.translate(EDITOR, mission.id(), ArticleField.TITLE, "en", "SYN",
                List.of("de", "fr"));

        assertThat(result.texts().get("de")).isEqualTo("SYN Titel");
        assertThat(result.texts().get("fr")).hasSizeLessThanOrEqualTo(ArticleVariant.MAX_TITLE);
        assertThat(result.shortened()).containsExactly("fr");
        writer.translate = request -> null;
        assertThat(service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", "SYN", List.of("de")).texts())
                .containsEntry("de", "");
    }

    @Test
    void aTranslationNeedsTheConsentsOfTheLinkedOperatives() {
        String text = "[SYN Named](https://dcis.example.org/operative/" + NAMING_ONLY.id() + ")";

        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", text, List.of("de")))
                .isInstanceOf(AssistRefusedException.class).extracting("reason")
                .isEqualTo(AssistRefusedException.CONSENT);
        assertThat(writer.texts).isEmpty();
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en",
                "[SYN](https://dcis.example.org/operative/" + new UUID(0, 0xa9) + ")", List.of("de")))
                .isInstanceOf(AssistRefusedException.class).extracting("reason")
                .isEqualTo(AssistRefusedException.CONSENT);

        writer.translate = request -> {
            operative(ALLOWED, "SYN Allowed", SourceObjectTestDeclarations.NAMING);
            return request;
        };
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "de",
                "[SYN Allowed](" + ALLOWED_URL + ")", List.of("en")))
                .isInstanceOf(AssistRefusedException.class).extracting("reason")
                .isEqualTo(AssistRefusedException.CONSENT);
    }

    @Test
    void anEmptyTextOrAMissingServiceIsRefused() {
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", " ", List.of("de")))
                .isInstanceOf(AssistRefusedException.class).extracting("reason")
                .isEqualTo(AssistRefusedException.EMPTY);
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TITLE, "en", "S".repeat(201),
                List.of("de"))).isInstanceOf(AssistRefusedException.class).extracting("reason")
                .isEqualTo(AssistRefusedException.TOO_LONG);
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", null, List.of("de")))
                .isInstanceOf(AssistRefusedException.class);
        writer.available = false;
        assertThat(service.isAvailable()).isFalse();
        assertThatThrownBy(() -> service.formulate(EDITOR, article.id())).isInstanceOf(AssistRefusedException.class)
                .extracting("reason").isEqualTo(AssistRefusedException.UNAVAILABLE);
        assertThatThrownBy(() -> service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en", "SYN",
                List.of("de"))).isInstanceOf(AssistRefusedException.class);
        writer.available = true;
        writer.failure = new ArticleWriterException("refused", null);
        assertThatThrownBy(() -> service.formulate(EDITOR, article.id())).isInstanceOf(AssistRefusedException.class)
                .extracting("reason").isEqualTo("refused");
    }

    @Test
    void aTranslationNeedsTheConsentsOfTheOperativeAndTheTeamOfTheSource() {
        assertThatThrownBy(() -> service.translate(EDITOR, article.id(), ArticleField.TEXT, "en", "SYN",
                List.of("de"))).isInstanceOf(AssistRefusedException.class)
                .satisfies(refused -> assertThat(((AssistRefusedException) refused).getOperatives())
                        .containsExactlyInAnyOrder(NAMING_ONLY, new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa3))));
        Article named = articles.put(Article.draft(new UUID(0, 0x1a), "synthetic-faction", NAMING_ONLY,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        Article gone = articles.put(Article.draft(new UUID(0, 0x1b), "synthetic-faction",
                new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa8)), new ArticleVariant("en", "SYN", "SYN", "SYN"),
                NOW));
        Article allowed = articles.put(Article.draft(new UUID(0, 0x1c), "synthetic-faction", ALLOWED,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        for (Article refused : List.of(named, gone)) {
            assertThatThrownBy(() -> service.translate(EDITOR, refused.id(), ArticleField.TEXT, "en", "SYN",
                    List.of("de"))).isInstanceOf(AssistRefusedException.class).extracting("reason")
                    .isEqualTo(AssistRefusedException.CONSENT);
        }
        assertThat(service.translate(EDITOR, allowed.id(), ArticleField.TEXT, "en", "SYN", List.of("de")).texts())
                .containsKey("de");
        assertThat(writer.texts).containsExactly("SYN");
    }

    @Test
    void anAnswerThatTheRendererReadsOtherwiseIsRefused() {
        writer.translate = request -> "[a](https://codex.example.org/x)";
        assertThat(service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en",
                "[a](<https://codex.example.org/x>)", List.of("de")).failures())
                .containsEntry("de", AssistRefusedException.INVALID_OUTPUT);
        writer.translate = UnaryOperator.identity();
        assertThat(service.translate(EDITOR, mission.id(), ArticleField.TEXT, "en",
                "[SYN Allowed](<" + ALLOWED_URL + ">)", List.of("de")).failures())
                .containsEntry("de", AssistRefusedException.INVALID_OUTPUT);
    }

    @Test
    void aNameFromTheDcisCannotAddALink() {
        SourceRef evil = new SourceRef(SourceKind.OPERATIVE, new UUID(0, 0xa6));
        source(SourceObject.builder().ref(evil).version(1).name("x](https://evil.example.org) [y").summary("SYN")
                .newsConsent(true).newsConsentDeclaration(SourceObjectTestDeclarations.AI).build());
        Article about = articles.put(Article.draft(new UUID(0, 0x1d), "synthetic-faction", evil,
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW));
        writer.article = new ArticleWriterPort.WrittenArticle("SYN", "SYN", "{{op1}}");

        assertThatThrownBy(() -> service.formulate(EDITOR, about.id())).isInstanceOf(AssistRefusedException.class)
                .extracting("reason").isEqualTo(AssistRefusedException.INVALID_OUTPUT);
        assertThat(new OperativePlaceholders()).satisfies(placeholders -> {
            placeholders.add(evil, "a [b]\nc", "https://dcis.example.org/operative/1");
            assertThat(placeholders.restore("{{op1}}", true))
                    .isEqualTo("[a \\[b\\] c](https://dcis.example.org/operative/1)");
            assertThat(placeholders.restore("{{op1}}", false)).isEqualTo("a [b] c");
            assertThat(placeholders.urls()).containsExactly("https://dcis.example.org/operative/1");
        });
    }

    @Test
    void theContextReadsNothingForNoOperatives() {
        ArticleAssistContextQuery context = new ArticleAssistContextService(articles, sources, InMemoryStores.LINKS);

        assertThat(context.operatives(List.of())).isEmpty();
        assertThat(context.operatives(List.of(ALLOWED))).containsOnlyKeys(ALLOWED);
    }

    /** A writer that answers with prepared texts. */
    private static final class FakeWriter implements ArticleWriterPort {
        boolean available = true;
        ArticleWriterException failure;
        WrittenArticle article = new WrittenArticle("SYN", "SYN", "SYN");
        UnaryOperator<String> translate = UnaryOperator.identity();
        Runnable during = () -> {
        };
        String data;
        final List<String> texts = new ArrayList<>();
        final List<String> targets = new ArrayList<>();
        final Map<String, String> fields = new HashMap<>();

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public WrittenArticle formulate(final String request) {
            if (failure != null) {
                throw failure;
            }
            data = request;
            during.run();
            return article;
        }

        @Override
        public String translate(final ArticleField field, final String from, final String to, final String text) {
            texts.add(text);
            targets.add(to);
            fields.put(to, field.code());
            return translate.apply(text);
        }
    }
}

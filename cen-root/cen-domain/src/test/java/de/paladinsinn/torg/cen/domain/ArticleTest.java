/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The state machine of the articles, the notices, the expiry with the exception of decision points, the images, and
 * the choice of the language variant (ADR-065).
 */
class ArticleTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN Title", "SYN teaser", "SYN text");
    private static final UUID IMAGE = UUID.randomUUID();

    private static Article draft(final SourceKind kind) {
        return Article.draft(UUID.randomUUID(), "delphi-council", new SourceRef(kind, UUID.randomUUID()), EN, NOW);
    }

    @Test
    void aDraftIsAnUneditedDraftWithItsVariant() {
        Article draft = draft(SourceKind.MISSION);

        assertThat(draft.state()).isEqualTo(ArticleState.DRAFT);
        assertThat(draft.isUneditedDraft()).isTrue();
        assertThat(draft.version()).isZero();
        assertThat(draft.created()).isEqualTo(NOW);
        assertThat(draft.sortedVariants()).containsExactly(EN);
        assertThat(draft.images()).isEmpty();
        assertThat(Article.builder().id(UUID.randomUUID()).faction("f").source(draft.source())
                .state(ArticleState.DRAFT).build().variants()).isEmpty();
    }

    @Test
    void theMandatoryPartsAreChecked() {
        Article draft = draft(SourceKind.MISSION);

        assertThatThrownBy(() -> draft.toBuilder().id(null).build()).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.toBuilder().faction(null).build()).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.toBuilder().source(null).build()).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.toBuilder().state(null).build()).isInstanceOf(NullPointerException.class);
    }

    @Test
    void editingMovesDraftAndWithdrawnIntoEditAndKeepsReleased() {
        ArticleVariant de = new ArticleVariant("de", "SYN Titel", "SYN Anriss", "SYN Text");
        Article edited = draft(SourceKind.MISSION).withVariant(de, LATER);

        assertThat(edited.state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(edited.edited()).isTrue();
        assertThat(edited.isUneditedDraft()).isFalse();
        assertThat(edited.modified()).isEqualTo(LATER);
        assertThat(edited.sortedVariants()).containsExactly(de, EN);

        Article released = edited.release(LATER);
        assertThat(released.state()).isEqualTo(ArticleState.RELEASED);
        assertThat(released.released()).isEqualTo(LATER);
        assertThat(released.withVariant(EN, LATER).state()).isEqualTo(ArticleState.RELEASED);

        Article withdrawn = released.withdraw(LATER);
        assertThat(withdrawn.state()).isEqualTo(ArticleState.WITHDRAWN);
        assertThat(withdrawn.withdrawn()).isEqualTo(LATER);
        assertThat(withdrawn.attachImage(IMAGE, LATER).state()).isEqualTo(ArticleState.IN_EDIT);
        assertThat(withdrawn.attachImage(IMAGE, LATER).release(LATER).withdrawn()).isNull();
    }

    @Test
    void releasingNeedsTheStateAndACompleteVariant() {
        Article draft = draft(SourceKind.MISSION);

        assertThat(draft.release(NOW).state()).isEqualTo(ArticleState.RELEASED);
        assertThatThrownBy(() -> draft.release(NOW).release(NOW)).isInstanceOf(ArticleRuleException.class)
                .extracting("code").isEqualTo(ArticleRuleException.STATE);
        assertThatThrownBy(() -> draft.release(NOW).withdraw(NOW).release(NOW))
                .isInstanceOf(ArticleRuleException.class);
        Article incomplete = draft.toBuilder().variants(java.util.Map.of("en",
                new ArticleVariant("en", "SYN", " ", "SYN"))).build();
        assertThatThrownBy(() -> incomplete.release(NOW)).isInstanceOf(ArticleRuleException.class)
                .extracting("code").isEqualTo(ArticleRuleException.INCOMPLETE);
        assertThatThrownBy(() -> draft.withdraw(NOW)).isInstanceOf(ArticleRuleException.class);
    }

    @Test
    void imagesAreAttachedOnceAndTheTitleImageMustBeAttached() {
        UUID other = UUID.randomUUID();
        Article article = draft(SourceKind.MISSION).attachImage(IMAGE, NOW).attachImage(IMAGE, NOW)
                .attachImage(other, NOW);

        assertThat(article.images()).containsExactly(IMAGE, other);
        assertThatThrownBy(() -> article.withTitleImage(UUID.randomUUID(), NOW))
                .isInstanceOf(ArticleRuleException.class).extracting("code")
                .isEqualTo(ArticleRuleException.IMAGE_NOT_ATTACHED);

        Article titled = article.withTitleImage(IMAGE, NOW);
        assertThat(titled.titleImage()).isEqualTo(IMAGE);
        assertThat(titled.withTitleImage(null, NOW).titleImage()).isNull();
        assertThat(titled.detachImage(other, NOW).titleImage()).isEqualTo(IMAGE);
        Article detached = titled.detachImage(IMAGE, NOW);
        assertThat(detached.images()).containsExactly(other);
        assertThat(detached.titleImage()).isNull();
    }

    @Test
    void onlyAnAttachedImageIsDetached() {
        Article article = draft(SourceKind.MISSION).attachImage(IMAGE, NOW);

        assertThatThrownBy(() -> article.detachImage(UUID.randomUUID(), NOW))
                .isInstanceOf(ArticleRuleException.class).extracting("code")
                .isEqualTo(ArticleRuleException.IMAGE_NOT_ATTACHED);
        assertThat(article.detachImage(IMAGE, NOW).images()).isEmpty();
    }

    @Test
    void anUneditedDraftIsRegeneratedAndOtherArticlesGetNotices() {
        Article draft = draft(SourceKind.MISSION).noticed(SourceNotice.SOURCE_DELETED, NOW);
        ArticleVariant changed = new ArticleVariant("en", "SYN new", "SYN new", "SYN new");

        Article regenerated = draft.regenerated(changed, LATER);
        assertThat(regenerated.sortedVariants()).containsExactly(changed);
        assertThat(regenerated.notice()).isNull();
        assertThat(regenerated.isUneditedDraft()).isTrue();

        Article edited = draft.withVariant(EN, NOW);
        assertThatThrownBy(() -> edited.regenerated(changed, LATER)).isInstanceOf(ArticleRuleException.class);
        assertThatThrownBy(() -> draft.toBuilder().edited(true).build().regenerated(changed, LATER))
                .isInstanceOf(ArticleRuleException.class);
        Article noticed = edited.noticed(SourceNotice.SOURCE_CHANGED, LATER);
        assertThat(noticed.notice()).isEqualTo(SourceNotice.SOURCE_CHANGED);
        assertThat(noticed.acknowledgeNotice(LATER).notice()).isNull();
    }

    @Test
    void uneditedDraftsExpireExceptDecisionPoints() {
        Duration expiry = Duration.ofDays(30);
        Instant expired = NOW.plus(expiry);

        assertThat(draft(SourceKind.MISSION).isExpired(expired.minusSeconds(1), expiry)).isFalse();
        assertThat(draft(SourceKind.MISSION).isExpired(expired, expiry)).isTrue();
        assertThat(draft(SourceKind.DECISION_POINT).isExpired(expired.plus(expiry), expiry)).isFalse();
        assertThat(draft(SourceKind.MISSION).withVariant(EN, NOW).isExpired(expired, expiry)).isFalse();
    }

    @Test
    void theVariantIsTheRequestedLanguageElseEnglishElseTheFirst() {
        ArticleVariant fr = new ArticleVariant("fr", "SYN", "SYN", "SYN");
        ArticleVariant de = new ArticleVariant("de", "SYN", "SYN", "SYN");
        Article article = draft(SourceKind.MISSION).withVariant(fr, NOW);

        assertThat(article.variantFor("fr")).get().isEqualTo(new Article.ResolvedVariant(fr, false));
        assertThat(article.variantFor("es")).get().isEqualTo(new Article.ResolvedVariant(EN, true));
        assertThat(article.variantFor(null)).get().isEqualTo(new Article.ResolvedVariant(EN, true));
        Article withoutEnglish = article.toBuilder().variants(java.util.Map.of("fr", fr, "de", de)).build();
        assertThat(withoutEnglish.variantFor("es")).get().isEqualTo(new Article.ResolvedVariant(de, true));
        assertThat(withoutEnglish.toBuilder().variants(null).build().variantFor("en")).isEmpty();
    }

    @Test
    void theNoticeAboutARemovedPersonStaysUntilItIsAcknowledged() {
        Article noticed = draft(SourceKind.OPERATIVE).withVariant(EN, NOW)
                .noticed(SourceNotice.SOURCE_DELETED, NOW).noticed(SourceNotice.SOURCE_PSEUDONYMIZED, NOW);
        assertThat(noticed.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);

        Article later = noticed.noticed(SourceNotice.SOURCE_CHANGED, LATER);
        assertThat(later.notice()).isEqualTo(SourceNotice.SOURCE_PSEUDONYMIZED);
        assertThat(later.modified()).isEqualTo(LATER);
        assertThat(later.acknowledgeNotice(LATER).noticed(SourceNotice.SOURCE_CHANGED, LATER).notice())
                .isEqualTo(SourceNotice.SOURCE_CHANGED);
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import lombok.Builder;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * An article of one faction about one source object (ADR-065). The article is immutable; every command returns a new
 * article with the changed state.
 *
 * <p>The states move as follows: a change by an editor turns {@code DRAFT} and {@code WITHDRAWN} into {@code IN_EDIT}
 * and sets {@code edited}, and keeps {@code IN_EDIT} and {@code RELEASED}. Releasing turns {@code DRAFT} or
 * {@code IN_EDIT} into {@code RELEASED} and needs a complete variant. Withdrawing turns {@code RELEASED} into
 * {@code WITHDRAWN}.</p>
 *
 * @param id         the id of the article.
 * @param version    the version for optimistic locking.
 * @param faction    the slug of the faction of the article.
 * @param source     the source object of the article.
 * @param state      the publication state.
 * @param edited     whether an editor changed the article.
 * @param notice     the notice for the editor, or {@code null}.
 * @param created    the time of creation.
 * @param modified   the time of the last change.
 * @param released   the time of the last release, or {@code null}.
 * @param withdrawn  the time of the last withdrawal, or {@code null}.
 * @param titleImage the title image, one of {@code images}, or {@code null}.
 * @param images     the ids of the attached images of the shared image function, in their order.
 * @param variants   the language variants by language code.
 * @param linkedOperatives the operatives that a language variant links to, as readers can follow the links; a name
 *                         without a link is not recognised. The use cases set them whenever a variant changes.
 * @param aiLabelHidden    whether an editor turned the AI label off, taking the editorial responsibility for the text
 *                         (ADR-071).
 * @param authors          the editors who saved a change of the article, in the order of their first change (ADR-071).
 */
@Builder(toBuilder = true)
public record Article(UUID id, int version, String faction, SourceRef source, ArticleState state, boolean edited,
                      SourceNotice notice, Instant created, Instant modified, Instant released, Instant withdrawn,
                      UUID titleImage, List<UUID> images, Map<String, ArticleVariant> variants,
                      Set<SourceRef> linkedOperatives, boolean aiLabelHidden, List<ArticleAuthor> authors) {
    /**
     * Checks the mandatory parts and copies the collections.
     */
    public Article {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(faction, "faction");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(state, "state");
        images = images == null ? List.of() : List.copyOf(images);
        variants = variants == null ? Map.of() : Map.copyOf(variants);
        linkedOperatives = linkedOperatives == null ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(linkedOperatives));
        authors = authors == null ? List.of() : List.copyOf(authors);
    }

    /**
     * @return {@code true} if a language variant holds AI output.
     */
    public boolean isAiAssisted() {
        return variants.values().stream().anyMatch(ArticleVariant::aiAssisted);
    }

    /**
     * @param language the language code of a variant.
     * @return {@code true} if readers of the variant see the AI label: the variant holds AI output, and no editor turned
     *         the label off (ADR-071).
     */
    public boolean showsAiLabel(final String language) {
        ArticleVariant variant = variants.get(language);
        return !aiLabelHidden && variant != null && variant.aiAssisted();
    }

    /**
     * Turns the AI label off or on. The switch changes no text, so the state and the time of the last change stay.
     *
     * @param hidden whether the label is hidden.
     * @return the article with the switch.
     */
    public Article withAiLabelHidden(final boolean hidden) {
        return toBuilder().aiLabelHidden(hidden).build();
    }

    /**
     * Names an editor as author: a new author goes to the end, a known author keeps the place and takes the present
     * display name of the profile.
     *
     * @param profileId the id of the user profile of the editor.
     * @param name      the display name of the profile; blank names no author.
     * @return the article with the author.
     */
    public Article withAuthor(final UUID profileId, final String name) {
        if (profileId == null || name == null || name.isBlank()) {
            return this;
        }
        ArticleAuthor author = new ArticleAuthor(profileId, name);
        List<ArticleAuthor> changed = new ArrayList<>(authors);
        int known = -1;
        for (int i = 0; i < changed.size(); i++) {
            if (profileId.equals(changed.get(i).profileId())) {
                known = i;
            }
        }
        if (known < 0) {
            changed.add(author);
        } else if (changed.get(known).equals(author)) {
            return this;
        } else {
            changed.set(known, author);
        }
        return toBuilder().authors(changed).build();
    }

    /**
     * @param operatives the operatives that the language variants link to.
     * @return the article with these operatives; nothing else changes.
     */
    public Article withLinkedOperatives(final Set<SourceRef> operatives) {
        return toBuilder().linkedOperatives(operatives).build();
    }

    /**
     * @return the operatives whose handlers have to consent before the article is released (ADR-065): the operative
     *         that the article is about, and the operatives that it links to.
     */
    public Set<SourceRef> namedOperatives() {
        Set<SourceRef> named = new LinkedHashSet<>();
        if (source.kind() == SourceKind.OPERATIVE) {
            named.add(source);
        }
        named.addAll(linkedOperatives);
        return named;
    }

    /**
     * Creates the draft of a faction from a generated variant.
     *
     * @param id      the id of the new article.
     * @param faction the slug of the faction.
     * @param source  the source object.
     * @param variant the generated variant.
     * @param now     the current time.
     * @return the new draft.
     */
    public static Article draft(final UUID id, final String faction, final SourceRef source,
                                final ArticleVariant variant, final Instant now) {
        return new Article(id, 0, faction, source, ArticleState.DRAFT, false, null, now, now, null, null, null,
                List.of(), Map.of(variant.language(), variant), Set.of(), false, List.of());
    }

    /**
     * @return {@code true} for a draft that no editor changed.
     */
    public boolean isUneditedDraft() {
        return state == ArticleState.DRAFT && !edited;
    }

    /**
     * @param now    the current time.
     * @param expiry the lifetime of unedited drafts.
     * @return {@code true} if the article is an unedited draft whose lifetime is over; drafts of decision points never
     *         expire.
     */
    public boolean isExpired(final Instant now, final Duration expiry) {
        return expires(expiry).filter(end -> !end.isAfter(now)).isPresent();
    }

    /**
     * @param expiry the lifetime of unedited drafts.
     * @return the time when the unedited draft expires; empty for every other article and for drafts of decision
     *         points, which never expire.
     */
    public Optional<Instant> expires(final Duration expiry) {
        return isUneditedDraft() && !source.kind().isCampaignWide() && modified != null
                ? Optional.of(modified.plus(expiry)) : Optional.empty();
    }

    /**
     * @return the variants sorted by language code.
     */
    public List<ArticleVariant> sortedVariants() {
        return List.copyOf(new TreeMap<>(variants).values());
    }

    /**
     * Picks the variant to show: the requested language, else {@code en}, else the first variant by language code.
     *
     * @param language the requested language code; may be {@code null}.
     * @return the variant with the flag whether it is a fallback; empty if the article has no variant.
     */
    public Optional<ResolvedVariant> variantFor(final String language) {
        return pick(sortedVariants(), language);
    }

    /**
     * Picks the variant for a reader like {@link #variantFor(String)}, but only among the complete variants, so a
     * translation in work never reaches a reader.
     *
     * @param language the requested language code; may be {@code null}.
     * @return the variant with the flag whether it is a fallback; empty if no variant is complete.
     */
    public Optional<ResolvedVariant> readerVariant(final String language) {
        return pick(completeVariants(), language);
    }

    /**
     * @return the variants with title, teaser, and text, sorted by language code.
     */
    public List<ArticleVariant> completeVariants() {
        return sortedVariants().stream().filter(ArticleVariant::isComplete).toList();
    }

    private static Optional<ResolvedVariant> pick(final List<ArticleVariant> candidates, final String language) {
        Optional<ResolvedVariant> requested = of(candidates, language).map(found -> new ResolvedVariant(found, false));
        return requested.or(() -> of(candidates, ArticleLanguage.DEFAULT).or(() -> candidates.stream().findFirst())
                .map(found -> new ResolvedVariant(found, true)));
    }

    private static Optional<ArticleVariant> of(final List<ArticleVariant> candidates, final String language) {
        return candidates.stream().filter(variant -> variant.language().equals(language)).findFirst();
    }

    /**
     * Sets a variant: creates it or replaces the variant of its language. A variant that held AI output keeps the flag
     * (ADR-071).
     *
     * @param variant the variant.
     * @param now     the current time.
     * @return the changed article.
     * @throws ArticleRuleException if a released article would lose its last complete variant.
     */
    public Article withVariant(final ArticleVariant variant, final Instant now) {
        return edit(now).variants(variantsWith(variant)).build();
    }

    private Map<String, ArticleVariant> variantsWith(final ArticleVariant variant) {
        Map<String, ArticleVariant> changed = new TreeMap<>(variants);
        ArticleVariant before = variants.get(variant.language());
        // The AI label stays with a variant that once held AI output (ADR-071).
        changed.put(variant.language(), before != null && before.aiAssisted() ? variant.withAiAssisted(true) : variant);
        if (state == ArticleState.RELEASED && changed.values().stream().noneMatch(ArticleVariant::isComplete)) {
            throw new ArticleRuleException(ArticleRuleException.INCOMPLETE);
        }
        return changed;
    }

    /**
     * Checks whether the variant of a language can be deleted. An article keeps at least one variant, so the generated
     * English text of an unedited draft, which has no other variant, always stays; a released article keeps a complete
     * variant.
     *
     * @param language the language code.
     * @return the code of the violated rule of {@link ArticleRuleException}; empty if the variant can be deleted.
     */
    public Optional<String> deletionProblem(final String language) {
        if (!variants.containsKey(language)) {
            return Optional.of(ArticleRuleException.NO_VARIANT);
        }
        if (variants.size() == 1) {
            return Optional.of(ArticleRuleException.LAST_VARIANT);
        }
        return state == ArticleState.RELEASED
                && completeVariants().stream().allMatch(variant -> variant.language().equals(language))
                ? Optional.of(ArticleRuleException.LAST_COMPLETE) : Optional.empty();
    }

    /**
     * Deletes the variant of a language with its alternative text of the title image. The images and the notice stay.
     *
     * @param language the language code.
     * @param now      the current time.
     * @return the changed article.
     * @throws ArticleRuleException if a rule of {@link #deletionProblem(String)} forbids it.
     */
    public Article withoutVariant(final String language, final Instant now) {
        deletionProblem(language).ifPresent(code -> {
            throw new ArticleRuleException(code);
        });
        Map<String, ArticleVariant> changed = new TreeMap<>(variants);
        changed.remove(language);
        return edit(now).variants(changed).build();
    }

    /**
     * Attaches an image; an image that is already attached stays where it is.
     *
     * @param image the id of an image of the shared image function.
     * @param now   the current time.
     * @return the changed article.
     */
    public Article attachImage(final UUID image, final Instant now) {
        List<UUID> changed = new ArrayList<>(images);
        if (!changed.contains(image)) {
            changed.add(image);
        }
        return edit(now).images(changed).build();
    }

    /**
     * Detaches an image; a detached title image is no title image any more, and its alternative texts go. Only an image
     * of the article can be detached, so a caller that deletes the detached image never deletes an image of another
     * article.
     *
     * @param image the id of the image.
     * @param now   the current time.
     * @return the changed article.
     * @throws ArticleRuleException with {@link ArticleRuleException#IMAGE_NOT_ATTACHED} if the image is not attached.
     */
    public Article detachImage(final UUID image, final Instant now) {
        if (!images.contains(image)) {
            throw new ArticleRuleException(ArticleRuleException.IMAGE_NOT_ATTACHED);
        }
        List<UUID> changed = new ArrayList<>(images);
        changed.remove(image);
        ArticleBuilder edited = edit(now).images(changed);
        return image.equals(titleImage) ? edited.titleImage(null).variants(withoutAlts()).build() : edited.build();
    }

    /**
     * Sets the title image. The alternative texts of another title image go in every language, because they describe
     * the former image.
     *
     * @param image one of the attached images, or {@code null} for no title image.
     * @param now   the current time.
     * @return the changed article.
     * @throws ArticleRuleException if the image is not attached.
     */
    public Article withTitleImage(final UUID image, final Instant now) {
        if (image != null && !images.contains(image)) {
            throw new ArticleRuleException(ArticleRuleException.IMAGE_NOT_ATTACHED);
        }
        ArticleBuilder edited = edit(now).titleImage(image);
        return Objects.equals(image, titleImage) ? edited.build() : edited.variants(withoutAlts()).build();
    }

    private Map<String, ArticleVariant> withoutAlts() {
        Map<String, ArticleVariant> changed = new TreeMap<>();
        variants.values().forEach(variant -> changed.put(variant.language(), variant.withoutTitleImageAlt()));
        return changed;
    }

    /**
     * Releases the article for publication.
     *
     * @param now the current time.
     * @return the released article.
     * @throws ArticleRuleException if the state is neither {@code DRAFT} nor {@code IN_EDIT}, or no variant is
     *                              complete.
     */
    public Article release(final Instant now) {
        if (state != ArticleState.DRAFT && state != ArticleState.IN_EDIT) {
            throw new ArticleRuleException(ArticleRuleException.STATE);
        }
        if (completeVariants().isEmpty()) {
            throw new ArticleRuleException(ArticleRuleException.INCOMPLETE);
        }
        return toBuilder().state(ArticleState.RELEASED).modified(now).released(now).withdrawn(null).build();
    }

    /**
     * Withdraws a released article.
     *
     * @param now the current time.
     * @return the withdrawn article.
     * @throws ArticleRuleException if the article is not released.
     */
    public Article withdraw(final Instant now) {
        if (state != ArticleState.RELEASED) {
            throw new ArticleRuleException(ArticleRuleException.STATE);
        }
        return toBuilder().state(ArticleState.WITHDRAWN).modified(now).withdrawn(now).build();
    }

    /**
     * Removes the notice after the editor read it.
     *
     * @param now the current time.
     * @return the article without notice.
     */
    public Article acknowledgeNotice(final Instant now) {
        return toBuilder().notice(null).modified(now).build();
    }

    /**
     * Gives the article a notice about its source object. The notice that the data of a person was removed stays until
     * an editor acknowledges it; no later notice replaces it. Only this notice replaces the one that a consent ended.
     *
     * @param notice the notice.
     * @param now    the current time.
     * @return the article with the notice.
     */
    public Article noticed(final SourceNotice notice, final Instant now) {
        boolean stays = this.notice == SourceNotice.SOURCE_PSEUDONYMIZED
                || this.notice == SourceNotice.SOURCE_CONSENT_ENDED && notice != SourceNotice.SOURCE_PSEUDONYMIZED;
        return toBuilder().notice(stays ? this.notice : notice).modified(now).build();
    }

    /**
     * Replaces the notice {@code SOURCE_CONSENT_ENDED} when every named operative has a consent again. That notice hid
     * every other change of the source, so the editor learns that the source is deleted or may have changed. The text of
     * an unedited draft follows its source, so it needs no notice about a change.
     *
     * @param sourceDeleted whether the source object of the article is deleted.
     * @param now           the current time.
     * @return the article with the other notice.
     */
    public Article consentReturned(final boolean sourceDeleted, final Instant now) {
        SourceNotice next = isUneditedDraft() ? null : SourceNotice.SOURCE_CHANGED;
        return toBuilder().notice(sourceDeleted ? SourceNotice.SOURCE_DELETED : next).modified(now).build();
    }

    /**
     * Renders an unedited draft again from the new state of its source object; a notice goes.
     *
     * @param variant the generated variant.
     * @param now     the current time.
     * @return the regenerated draft.
     * @throws ArticleRuleException if the article is no unedited draft.
     */
    public Article regenerated(final ArticleVariant variant, final Instant now) {
        if (!isUneditedDraft()) {
            throw new ArticleRuleException(ArticleRuleException.STATE);
        }
        return toBuilder().variants(Map.of(variant.language(), variant)).notice(null).modified(now).build();
    }

    private ArticleBuilder edit(final Instant now) {
        ArticleState next = state == ArticleState.DRAFT || state == ArticleState.WITHDRAWN
                ? ArticleState.IN_EDIT : state;
        return toBuilder().state(next).edited(true).modified(now);
    }

    /**
     * A variant chosen for a reader.
     *
     * @param variant  the variant.
     * @param fallback {@code true} if the variant is not in the requested language.
     */
    public record ResolvedVariant(ArticleVariant variant, boolean fallback) {
    }
}

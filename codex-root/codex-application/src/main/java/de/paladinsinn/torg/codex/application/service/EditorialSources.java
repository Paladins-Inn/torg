package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialPage;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialSummary;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Editorial read access to all 17 categories. Product-bound areas are read only through the restricted query's
 * editorial capability (ADR-019, ADR-025); the public reference areas (publications, articles, tags) are
 * filtered with the same editorial grants: chiefs see everything, scoped editors only their own publications.
 */
public final class EditorialSources {
    private final Map<CatalogArea, Source> sources;
    private final Supplier<List<Publication>> publications;

    private EditorialSources(Map<CatalogArea, Source> sources, Supplier<List<Publication>> publications) {
        this.sources = Map.copyOf(sources);
        this.publications = publications;
    }

    /** Editorial access to one area. */
    interface Source {
        /** Authorized summaries by name, sorted by name and UUID. */
        EditorialPage search(String query, int offset, int limit);

        /** Uncensored record after authorization; missing and out-of-scope records are identical. */
        Optional<CatalogEntry> detail(UUID id);
    }

    /**
     * Starts the composition of the sources.
     *
     * @param publications the public publication query, also used for assignment choices
     * @param permissions effective editorial grants for the public reference areas
     * @return a builder already containing the publication area
     */
    public static Builder builder(CatalogQuery<Publication> publications, EditorialPermissionsPort permissions) {
        Supplier<List<Publication>> all = publications::peekAll;
        return new Builder(all, permissions).reference(CatalogArea.PUBLICATION, all);
    }

    Optional<Source> source(CatalogArea area) {
        return Optional.ofNullable(sources.get(area));
    }

    /** All committed publications, without reader telemetry. */
    List<Publication> publications() {
        return publications.get();
    }

    /** Composition of the editorial sources. */
    public static final class Builder {
        private final Map<CatalogArea, Source> sources = new EnumMap<>(CatalogArea.class);
        private final Supplier<List<Publication>> publications;
        private final EditorialPermissionsPort permissions;

        private Builder(Supplier<List<Publication>> publications, EditorialPermissionsPort permissions) {
            this.publications = publications;
            this.permissions = permissions;
        }

        /** Adds a product-bound area read through its restricted query. */
        public Builder restricted(CatalogArea area, RestrictedCatalogQuery<?> query) {
            sources.put(area, new Source() {
                @Override
                public EditorialPage search(String search, int offset, int limit) {
                    return query.editorialSearch(search, offset, limit);
                }

                @Override
                public Optional<CatalogEntry> detail(UUID id) {
                    return query.editorialDetail(id).map(RestrictedCatalogQuery.EditorialDetail::source);
                }
            });
            return this;
        }

        /** Adds the articles, maintained by editors-in-chief only. */
        public Builder articles(CatalogQuery<Article> articles) {
            return reference(CatalogArea.ARTICLE, articles::peekAll);
        }

        /** Adds the tags, maintained by editors-in-chief only. */
        public Builder tags(CatalogQuery<Tag> tags) {
            return reference(CatalogArea.TAG, tags::peekAll);
        }

        /** Adds a public reference area, read without reader telemetry and filtered by the editorial grants. */
        private Builder reference(CatalogArea area, Supplier<? extends List<? extends CatalogEntry>> all) {
            sources.put(area, new Source() {
                @Override
                public EditorialPage search(String search, int offset, int limit) {
                    var grants = permissions.current(EditorialPermissionsPort.Operation.READ);
                    String filter = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
                    List<EditorialSummary> hits = all.get().stream().map(CatalogEntry.class::cast)
                            .filter(grants::allows)
                            .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(filter))
                            .sorted(Comparator.comparing(CatalogEntry::name).thenComparing(CatalogEntry::id))
                            .skip(offset).limit(limit + 1L)
                            .map(entry -> new EditorialSummary(entry.id(), entry.name())).toList();
                    return hits.size() > limit ? new EditorialPage(hits.subList(0, limit), offset + limit)
                            : new EditorialPage(hits, null);
                }

                @Override
                public Optional<CatalogEntry> detail(UUID id) {
                    var grants = permissions.current(EditorialPermissionsPort.Operation.READ);
                    return all.get().stream().map(CatalogEntry.class::cast).filter(entry -> entry.id().equals(id))
                            .filter(grants::allows).findFirst();
                }
            });
            return this;
        }

        public EditorialSources build() {
            return new EditorialSources(sources, publications);
        }
    }
}

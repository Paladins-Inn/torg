/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntriesRelated;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialImagePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.event.DomainEventPublisher;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.With;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Framework-independent editorial use cases of all 17 categories, shared by the admin browser and API (ADR-025).
 *
 * <p>Source is read only through {@link EditorialSources}, so the stored record is authorized before any proposed
 * change is evaluated. One set of grants covers reading and writing: creations and updates require it for both the
 * stored and the proposed state, after the field, reference and markup rules accepted the draft. Only
 * editors-in-chief create publications and tags or change storefront identifiers; publication Codex IDs are
 * immutable. Saves go through the transactional {@link EditorialCatalogWritePort}. Collection memberships change
 * through UUID deltas, on the
 * collection or on the member (FR-019), that {@link EditorialRelationships} validates for the edited record and
 * every affected record; they are saved in the same transaction as the edited record.
 *
 * <p>Markup is checked with {@link EditorialMarkupValidator} for typed source and guided insertions alike; a new
 * condition naming a publication outside the caller's scope is denied with its field and construct position. Marker
 * choices offer only the publications the caller may write (never the free tier), and Codex link choices only records
 * of the target category the caller may read editorially, each with the complete reference to insert. For the
 * browser preview, {@link #simulation} names the publications whose ownership may be simulated for an authorized
 * draft: those it assigns or names in a condition, within the caller's grants.
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class EditorialCatalogService implements EditorialCatalog {
    private static final Set<CatalogArea> CHIEF_ONLY = EnumSet.of(CatalogArea.PUBLICATION, CatalogArea.TAG);
    private static final Set<CatalogArea> BY_ID = EnumSet.of(CatalogArea.ITEM, CatalogArea.TAG);
    private static final String OUT_OF_SCOPE = "The change refers to publications outside your editorial scope.";
    private final EditorialSources sources;
    private final EditorialPermissionsPort permissions;
    private final EditorialActorPort actors;
    private final EditorialCatalogWritePort writer;
    private final EditorialReferenceLookup references;
    private final EditorialRelationships relationships;
    private final EditorialMarkupValidator markupValidator;
    /** The tags of catalog entries (ADR-035); {@code withTags} returns these use cases with other tags. */
    @With
    private final EditorialTags tags;
    /** The publisher of the saved entries; {@code withEvents} returns these use cases with a publisher. */
    @With
    private final DomainEventPublisher events;
    /** The images that an entry may refer to; {@code withImages} returns these use cases with an image function. */
    @With
    private final EditorialImagePort images;

    /**
     * Editorial use cases without tag assignments and without events; see {@code withTags}, {@code withEvents}, and
     * {@code withImages}.
     *
     * <p>Explicit constructor: it sets the defaults, which Lombok cannot express.
     */
    public EditorialCatalogService(EditorialSources sources, EditorialPermissionsPort permissions,
                                   EditorialActorPort actors, EditorialCatalogWritePort writer,
                                   EditorialReferenceLookup references,
                                   EditorialRelationships relationships, EditorialMarkupValidator markupValidator) {
        this(sources, permissions, actors, writer, references, relationships, markupValidator,
                EditorialTags.NONE, event -> {
                }, EditorialImagePort.NONE);
    }

    /**
     * An authorized and validated draft.
     * @param area category
     * @param saved the stored record, or {@code null} for a creation
     * @param proposed the proposed record
     * @param relations the authorized relationship changes
     * @param grants the caller's grants the draft was authorized with
     */
    record Draft(CatalogArea area, CatalogEntry saved, CatalogEntry proposed,
                 EditorialCatalogWritePort.Relations relations, EditorialScope.Grants grants) {
    }

    /**
     * An authorized draft and the publications whose reader ownership its browser preview may simulate.
     * @param draft the authorized and validated proposed record
     * @param publications publications the draft assigns or names in a condition, within the caller's grants and
     *                     without the free tier, sorted by name and UUID
     */
    record Simulation(CatalogEntry draft, List<Publication> publications) {
        Simulation {
            publications = List.copyOf(publications);
        }
    }

    @Override
    public Page search(String area, String query, int offset, int limit) {
        CatalogArea category = area(area);
        page(offset, limit);
        var page = source(category).search(query, offset, limit);
        return new Page(page.items().stream().map(hit -> new Summary(category.slug(), hit.id(), hit.name())).toList(),
                page.nextOffset());
    }

    @Override
    public List<Field> fields(String area, UUID record) {
        CatalogArea category = area(area);
        if (record != null) {
            source(category, record);
            return tags.fields(category, EditorialFields.fields(category, false, permissions.current().chief()));
        }
        var grants = permissions.current();
        requireCreation(category, grants);
        return tags.fields(category, EditorialFields.fields(category, true, grants.chief()));
    }

    @Override
    public Map<String, Object> initialValues(String area) {
        CatalogArea category = area(area);
        var grants = permissions.current();
        requireCreation(category, grants);
        Map<String, Object> values = new LinkedHashMap<>(EditorialFields.initialValues(category));
        values.computeIfPresent(EditorialFields.PUBLICATIONS, (key, publications) -> ((Collection<?>) publications)
                .stream().filter(id -> grants.chief() || grants.publicationIds().contains(id)).toList());
        return values;
    }

    @Override
    public Record read(String area, UUID id) {
        CatalogArea category = area(area);
        CatalogEntry entry = source(category, id);
        return record(entry, entry);
    }

    @Override
    public Record create(String area, Change change) {
        Draft draft = prepare(area, null, change);
        UUID actor = actor();
        UUID id;
        try {
            id = writer.create(draft.area(), draft.proposed(), draft.relations(), actor);
        } catch (EditorialCatalogWritePort.ConflictException conflict) {
            throw EditorialCatalogException.conflict(List.of(new Issue(conflict.field(), "duplicate",
                    "This identifier is already used by another record.")));
        } catch (EditorialCatalogWritePort.RelatedConflictException related) {
            throw relatedConflict();
        } catch (EditorialCatalogWritePort.RejectedWriteException rejected) {
            throw rejected();
        }
        events.publish(new DomainEvent<>(EditorialEntrySaved.TYPE,
                new EditorialEntrySaved(draft.area().slug(), id, true, actor)));
        related(draft, actor);
        CatalogEntry created = EditorialFields.withId(draft.proposed(), id);
        return record(created, stored(draft.area(), created));
    }

    @Override
    public Record update(String area, UUID id, Change change) {
        // Read the revision before the record: a save of somebody else beside this one then has a newer revision, and the
        // writer refuses this one as stale. The last of two saves one after the other wins.
        OptionalLong revision = writer.revision(area(area), id);
        Draft draft = prepare(area, id, change);
        UUID actor = actor();
        try {
            writer.update(draft.area(), draft.proposed(), revision.orElseThrow(EditorialCatalogException::notFound),
                    draft.relations(), actor);
        } catch (EditorialCatalogWritePort.StaleRevisionException stale) {
            throw EditorialCatalogException.stale();
        } catch (EditorialCatalogWritePort.MissingRecordException missing) {
            throw EditorialCatalogException.notFound();
        } catch (EditorialCatalogWritePort.ConflictException conflict) {
            throw EditorialCatalogException.conflict(List.of(new Issue(conflict.field(), "duplicate",
                    "This identifier is already used by another record.")));
        } catch (EditorialCatalogWritePort.RelatedConflictException related) {
            throw relatedConflict();
        } catch (EditorialCatalogWritePort.RejectedWriteException rejected) {
            throw rejected();
        }
        events.publish(new DomainEvent<>(EditorialEntrySaved.TYPE,
                new EditorialEntrySaved(draft.area().slug(), id, false, actor)));
        related(draft, actor);
        return record(draft.proposed(), stored(draft.area(), draft.proposed()));
    }

    @Override
    public void delete(String area, UUID id) {
        CatalogArea category = area(area);
        if (!category.isDeletable()) {
            throw EditorialCatalogException.denied("Records of this category cannot be deleted.");
        }
        OptionalLong expected = writer.revision(category, id);
        CatalogEntry saved = source(category, id);
        UUID actor = actor();
        long revision;
        try {
            revision = writer.delete(category, id, expected.orElseThrow(EditorialCatalogException::notFound), actor);
        } catch (EditorialCatalogWritePort.StaleRevisionException stale) {
            throw EditorialCatalogException.stale();
        } catch (EditorialCatalogWritePort.MissingRecordException missing) {
            throw EditorialCatalogException.notFound();
        } catch (EditorialCatalogWritePort.RejectedWriteException rejected) {
            throw rejected();
        }
        events.publish(new DomainEvent<>(EditorialEntryDeleted.TYPE,
                new EditorialEntryDeleted(category.slug(), saved, revision, actor)));
    }

    @Override
    public void validate(String area, UUID record, Change change) {
        prepare(area, record, change);
    }

    @Override
    public Page choices(String area, ChoiceQuery query) {
        CatalogArea category = area(area);
        page(query.offset(), query.limit());
        return switch (query.purpose()) {
            case ASSIGNMENT -> {
                if (EditorialFields.reference(category, EditorialFields.PUBLICATIONS).isEmpty()) {
                    throw invalid("purpose", "unsupported", "This category has no publication assignments.");
                }
                yield publications(query, permissions.current(), false);
            }
            case DRM_MARKER -> markers(category, query);
            case RELATIONSHIP -> relationship(category, query);
            case CODEX_LINK -> links(category, query);
        };
    }

    /**
     * Authorizes and validates a draft for the browser preview and names the publications whose ownership the
     * preview may simulate. Nothing else is read under the simulation.
     */
    Simulation simulation(String area, UUID record, Change change) {
        Draft draft = prepare(area, record, change);
        Set<String> used = new HashSet<>();
        if (draft.proposed() instanceof ProductBoundEntry bound) {
            used.addAll(Objects.requireNonNullElse(bound.products(), Set.of()));
        }
        EditorialFields.texts(draft.proposed()).values()
                .forEach(text -> ConditionalBlockProcessor.dependencies(text).ifPresent(used::addAll));
        used.remove(OwnedProducts.FREE_TIER);
        var grants = draft.grants();
        return new Simulation(draft.proposed(), sources.publications().stream()
                .filter(publication -> used.contains(publication.codexId()))
                .filter(publication -> grants.chief() || grants.publicationIds().contains(publication.codexId()))
                .sorted(Comparator.comparing(Publication::name).thenComparing(Publication::id)).toList());
    }

    /**
     * Authorizes the stored record (for updates), merges and validates the change and authorizes the proposed
     * state. Missing and out-of-scope records are indistinguishable.
     */
    Draft prepare(String area, UUID id, Change change) {
        CatalogArea category = area(area);
        CatalogEntry saved = id == null ? null : source(category, id);
        var grants = permissions.current();
        if (saved == null) {
            requireCreation(category, grants);
        } else if (!grants.allows(saved)) {
            throw EditorialCatalogException.notFound();
        }
        List<Issue> issues = new ArrayList<>();
        var merge = EditorialFields.merge(category, saved, tags.withoutTags(category, change), grants.chief(),
                issues);
        if (merge.denied()) {
            throw EditorialCatalogException.denied("Only editors-in-chief can change storefront identifiers.");
        }
        if (!issues.isEmpty()) {
            throw EditorialCatalogException.invalid(issues);
        }
        references(category, merge.added(), issues);
        images(saved, merge.proposed(), issues);
        List<Issue> foreign = new ArrayList<>();
        for (Issue issue : markupValidator.validate(EditorialFields.texts(saved),
                EditorialFields.texts(merge.proposed()), grants, key -> EditorialFields.location(category, key))) {
            (EditorialMarkupValidator.OUT_OF_SCOPE.equals(issue.code()) ? foreign : issues).add(issue);
        }
        var tagging = tags.prepare(category, change, issues);
        var relations = relationships.prepare(category, saved, change.relationships(), grants, issues);
        if (!issues.isEmpty()) {
            throw EditorialCatalogException.invalid(issues);
        }
        if (!foreign.isEmpty()) {
            throw new EditorialCatalogException(EditorialCatalogException.Reason.DENIED, OUT_OF_SCOPE, foreign);
        }
        if (!grants.allows(merge.proposed())) {
            throw EditorialCatalogException.denied(OUT_OF_SCOPE);
        }
        return new Draft(category, saved, merge.proposed(), tagging == null ? relations : relations.withTagging(tagging),
                grants);
    }

    private void requireCreation(CatalogArea area, EditorialScope.Grants grants) {
        if (CHIEF_ONLY.contains(area) && !grants.chief()) {
            throw EditorialCatalogException.denied("Only editors-in-chief can create records in this category.");
        }
        if (!grants.chief() && grants.publicationIds().isEmpty()) {
            throw EditorialCatalogException.denied("You have no editorial publication scope.");
        }
    }

    private void references(CatalogArea area, Map<String, Set<Object>> added, List<Issue> issues) {
        for (var entry : added.entrySet()) {
            if (entry.getValue().isEmpty()) {
                continue;
            }
            CatalogArea target = area(EditorialFields.reference(area, entry.getKey()).orElseThrow().targetArea());
            Set<String> keys = new HashSet<>();
            Set<UUID> ids = new HashSet<>();
            entry.getValue().forEach(value -> {
                if (value instanceof UUID uuid) {
                    ids.add(uuid);
                } else {
                    keys.add(String.valueOf(value));
                }
            });
            boolean known = switch (target) {
                case PUBLICATION -> references.knownPublications(keys).containsAll(keys);
                case COSM -> references.resolvableReferences(EntityType.COSM, keys).containsAll(keys);
                default -> references.existing(target, ids).containsAll(ids);
            };
            if (!known) {
                issues.add(new Issue(entry.getKey(), "unknown-reference", "A selected record does not exist."));
            }
        }
    }

    /** Newly set images must exist, and a favicon must be a square PNG image (ADR-042). */
    private void images(CatalogEntry saved, CatalogEntry proposed, List<Issue> issues) {
        Map<String, UUID> kept = EditorialFields.images(saved);
        EditorialFields.images(proposed).forEach((key, image) -> {
            if (image.equals(kept.get(key))) {
                return;
            }
            var stored = images.find(image);
            if (stored.isEmpty()) {
                issues.add(new Issue(key, "unknown-image", "The image does not exist. Upload it again."));
            } else if (EditorialFields.FAVICON.equals(key) && !stored.get().squarePng()) {
                issues.add(new Issue(key, "square-png", "The favicon must be a square PNG image."));
            }
        });
    }

    /**
     * Publications the caller may name in a condition of a category with Markdown fields; for an existing record,
     * the stored record is authorized first.
     */
    private Page markers(CatalogArea area, ChoiceQuery query) {
        if (EditorialFields.fields(area, true, true).stream().noneMatch(field -> field.kind() == Kind.MARKDOWN)) {
            throw invalid("purpose", "unsupported", "This category has no Markdown fields.");
        }
        var grants = permissions.current();
        if (query.record() != null && !grants.allows(source(area, query.record()))) {
            throw EditorialCatalogException.notFound();
        }
        return publications(query, grants, true);
    }

    /**
     * Records of the target category the caller may read editorially, each with the complete Codex reference to
     * insert; links do not depend on the edited record.
     */
    private Page links(CatalogArea target, ChoiceQuery query) {
        EntityType type = target.productBoundType().orElseThrow(() -> invalid("purpose", "unsupported",
                "Records of this category cannot be linked with Codex references."));
        if (query.record() != null || query.field() != null) {
            throw invalid(query.record() != null ? "record" : "field", "unsupported",
                    "Codex link choices depend only on the category of the link target.");
        }
        var page = source(target).search(query.query(), query.offset(), query.limit());
        List<Summary> items = new ArrayList<>();
        for (var hit : page.items()) {
            key(target, hit.id()).ifPresent(key -> items.add(new Summary(target.slug(), hit.id(), hit.name(),
                    "<" + type.tag() + ":" + key + ">")));
        }
        return new Page(items, page.nextOffset());
    }

    private Page publications(ChoiceQuery query, EditorialScope.Grants grants, boolean markers) {
        String filter = query.query() == null ? "" : query.query().strip().toLowerCase(Locale.ROOT);
        List<Publication> allowed = sources.publications().stream()
                .filter(publication -> !markers || !OwnedProducts.FREE_TIER.equals(publication.codexId()))
                .filter(publication -> grants.chief() || grants.publicationIds().contains(publication.codexId()))
                .filter(publication -> publication.name().toLowerCase(Locale.ROOT).contains(filter)
                        || publication.codexId().contains(filter))
                .sorted(Comparator.comparing(Publication::name).thenComparing(Publication::id)).toList();
        return slice(allowed, query, publication -> new Summary(CatalogArea.PUBLICATION.slug(), publication.id(),
                publication.name(), publication.codexId()));
    }

    private Page relationship(CatalogArea area, ChoiceQuery query) {
        if (EditorialTags.FIELD.equals(query.field()) && tags.taggable(area)) {
            if (query.record() != null) {
                source(area, query.record());
            }
            return tags.choices(query);
        }
        var prop = query.field() == null ? java.util.Optional.<EditorialFields.Prop>empty()
                : EditorialFields.reference(area, query.field());
        if (prop.isEmpty()) {
            throw invalid("field", "unknown-field", "Choose a reference field of the category.");
        }
        if (EditorialFields.relationship(area, query.field()).isPresent()) {
            CatalogEntry saved = query.record() == null ? null : source(area, query.record());
            return relationships.choices(prop.get(), saved, query, permissions.current());
        }
        CatalogArea target = area(prop.get().targetArea());
        if (target == CatalogArea.PUBLICATION) {
            return publications(query, permissions.current(), false);
        }
        var page = source(target).search(query.query(), query.offset(), query.limit());
        List<Summary> items = new ArrayList<>();
        for (var hit : page.items()) {
            key(target, hit.id()).ifPresent(key -> items.add(new Summary(target.slug(), hit.id(), hit.name(), key)));
        }
        return new Page(items, page.nextOffset());
    }

    /** The reference key of a readable record: its UUID, or its reader slug. */
    private Optional<String> key(CatalogArea target, UUID id) {
        if (BY_ID.contains(target)) {
            return Optional.of(id.toString());
        }
        return source(target).detail(id).map(entry -> entry instanceof Cosm cosm ? cosm.slug() : entry.slug());
    }

    private static <T> Page slice(List<T> sorted, ChoiceQuery query, Function<T, Summary> summary) {
        List<Summary> items = sorted.stream().skip(query.offset()).limit(query.limit()).map(summary).toList();
        Integer next = sorted.size() > query.offset() + query.limit() ? query.offset() + query.limit() : null;
        return new Page(items, next);
    }

    /** Publishes the related entries that the save changed too, if there are any. */
    private void related(Draft draft, UUID actor) {
        List<EditorialEntriesRelated.Entry> related = draft.relations().guards().stream()
                .map(guard -> new EditorialEntriesRelated.Entry(guard.area().slug(), guard.id())).distinct().toList();
        if (!related.isEmpty()) {
            events.publish(new DomainEvent<>(EditorialEntriesRelated.TYPE, new EditorialEntriesRelated(related, actor)));
        }
    }

    private UUID actor() {
        return actors.currentEditor().orElseThrow(() -> EditorialCatalogException.denied("No active editorial identity."));
    }

    private EditorialSources.Source source(CatalogArea area) {
        return sources.source(area).orElseThrow(EditorialCatalogException::notFound);
    }

    private CatalogEntry source(CatalogArea area, UUID id) {
        return source(area).detail(id).orElseThrow(EditorialCatalogException::notFound);
    }

    /** The record's values, with the relationship values of {@code members}, typically the stored state. */
    private Record record(CatalogEntry entry, CatalogEntry members) {
        Map<String, Object> values = new java.util.LinkedHashMap<>(EditorialFields.values(entry));
        if (!EditorialFields.relationships(entry.catalogArea()).isEmpty()) {
            values.putAll(relationships.values(members));
        }
        if (tags.taggable(entry.catalogArea())) {
            values.put(EditorialTags.FIELD, tags.values(entry.catalogArea(), entry.id()));
        }
        return new Record(new Summary(entry.catalogArea().slug(), entry.id(), entry.name()), values);
    }

    /** The committed record as the caller may read it now, falling back to the saved draft. */
    private CatalogEntry stored(CatalogArea area, CatalogEntry saved) {
        return source(area).detail(saved.id()).orElse(saved);
    }

    private static EditorialCatalogException relatedConflict() {
        return EditorialCatalogException.conflict(List.of(new Issue("relationships", "related-changed",
                "Somebody else changed a related record at the same moment. Reload the record and repeat your changes.")));
    }

    private static EditorialCatalogException rejected() {
        return new EditorialCatalogException(EditorialCatalogException.Reason.INVALID,
                "The catalog store rejected a value; check the length and format of the changed fields.", List.of());
    }

    private static EditorialCatalogException invalid(String field, String code, String message) {
        return EditorialCatalogException.invalid(List.of(new Issue(field, code, message)));
    }

    private static void page(int offset, int limit) {
        if (offset < 0 || limit < 1 || limit > MAX_PAGE_SIZE) {
            throw invalid(offset < 0 ? "offset" : "limit", "range", "The page is outside the allowed range.");
        }
    }

    private static CatalogArea area(String area) {
        return Arrays.stream(CatalogArea.values()).filter(candidate -> candidate.slug().equals(area))
                .filter(EditorialFields::supported).findFirst().orElseThrow(EditorialCatalogException::notFound);
    }
}

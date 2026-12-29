/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.api.mapper.TorgMappingSupport;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Maps editorial use-case values to API representations and strictly parses request bodies: unknown
 * properties such as browser-only preview or ownership scenarios are rejected, and relationship deltas must list
 * each record UUID only once.
 */
@Mapper(componentModel = "spring", uses = TorgMappingSupport.class)
public interface EditorialApiMapper {
    String VALUES = "values";
    String RELATIONSHIPS = "relationships";
    String CHANGE_KEY = "change";
    String RECORD = "record";

    /**
     * A parsed draft validation request.
     * @param record existing record, or {@code null} for a creation
     * @param change proposed change
     */
    record Draft(UUID record, EditorialCatalog.Change change) {
    }

    EditorialApiDtos.Result toDto(EditorialCatalog.Summary summary);

    EditorialApiDtos.Results toDto(EditorialCatalog.Page page);

    @Mapping(target = "record", source = "summary")
    EditorialApiDtos.Record toDto(EditorialCatalog.Record record);

    EditorialApiDtos.Field toDto(EditorialCatalog.Field field);

    List<EditorialApiDtos.Field> toFieldDtos(List<EditorialCatalog.Field> fields);

    EditorialApiDtos.Issue toDto(EditorialCatalog.Issue issue);

    List<EditorialApiDtos.Issue> toIssueDtos(List<EditorialCatalog.Issue> issues);

    /**
     * A revision with its author.
     * @param revision the revision
     * @param author the user profile that acted, if the caller may see it
     * @param history path of the history
     * @return the revision of the API
     */
    default EditorialApiDtos.Revision toDto(EditorialHistoryQuery.Revision revision, UUID author, String history) {
        return new EditorialApiDtos.Revision(revisionKind(revision.kind()),
                revision.created().truncatedTo(ChronoUnit.SECONDS).toString(), author,
                revision.readable() ? history + "/" + revision.revision() + "/changes" : null);
    }

    EditorialApiDtos.Changes toDto(EditorialHistoryQuery.Changes changes);

    @Mapping(target = "field", source = "field.key")
    @Mapping(target = "label", source = "field.label")
    EditorialApiDtos.Change toDto(EditorialHistoryQuery.Change change);

    default String revisionKind(EditorialHistoryQuery.Kind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    default String kind(EditorialCatalog.Kind kind) {
        return kind == null ? null : kind.name().toLowerCase(Locale.ROOT);
    }

    /** Parses a {@code Change} body. */
    default EditorialCatalog.Change change(Map<String, Object> body) {
        List<EditorialCatalog.Issue> issues = new ArrayList<>();
        var change = change(body, "", issues);
        if (!issues.isEmpty()) {
            throw EditorialCatalogException.invalid(issues);
        }
        return change;
    }

    /** Parses a draft validation body with {@code change} and optional {@code record}. */
    default Draft draft(Map<String, Object> body) {
        List<EditorialCatalog.Issue> issues = new ArrayList<>();
        unknown(body, Set.of(RECORD, CHANGE_KEY), "", issues);
        UUID record = null;
        if (body.get(RECORD) != null) {
            try {
                record = UUID.fromString(String.valueOf(body.get(RECORD)));
            } catch (IllegalArgumentException invalid) {
                issues.add(new EditorialCatalog.Issue(RECORD, "type", "Expected a record UUID."));
            }
        }
        EditorialCatalog.Change change = null;
        if (body.get(CHANGE_KEY) instanceof Map<?, ?> map) {
            change = change(strings(map), CHANGE_KEY + ".", issues);
        } else {
            issues.add(new EditorialCatalog.Issue(CHANGE_KEY, "required", "A change object is required."));
        }
        if (!issues.isEmpty()) {
            throw EditorialCatalogException.invalid(issues);
        }
        return new Draft(record, change);
    }

    private static EditorialCatalog.Change change(Map<String, Object> body, String prefix,
                                                  List<EditorialCatalog.Issue> issues) {
        unknown(body, Set.of(VALUES, RELATIONSHIPS), prefix, issues);
        Map<String, Object> values = Map.of();
        if (body.get(VALUES) instanceof Map<?, ?> map) {
            values = strings(map);
        } else if (body.containsKey(VALUES)) {
            issues.add(new EditorialCatalog.Issue(prefix + VALUES, "type", "Expected an object."));
        }
        Map<String, EditorialCatalog.RelationDelta> relationships = new LinkedHashMap<>();
        if (body.get(RELATIONSHIPS) instanceof Map<?, ?> map) {
            map.forEach((key, delta) -> relationships.put(String.valueOf(key),
                    delta(prefix + RELATIONSHIPS + "." + key, delta, issues)));
        } else if (body.containsKey(RELATIONSHIPS)) {
            issues.add(new EditorialCatalog.Issue(prefix + RELATIONSHIPS, "type", "Expected an object."));
        }
        return new EditorialCatalog.Change(values, relationships);
    }

    private static EditorialCatalog.RelationDelta delta(String field, Object delta, List<EditorialCatalog.Issue> issues) {
        if (!(delta instanceof Map<?, ?> map) || !Set.of("add", "remove").containsAll(map.keySet())) {
            issues.add(new EditorialCatalog.Issue(field, "type", "Expected add and remove lists of record UUIDs."));
            return new EditorialCatalog.RelationDelta(Set.of(), Set.of());
        }
        return new EditorialCatalog.RelationDelta(ids(field, map.get("add"), issues), ids(field, map.get("remove"), issues));
    }

    private static Set<UUID> ids(String field, Object values, List<EditorialCatalog.Issue> issues) {
        Set<UUID> ids = new LinkedHashSet<>();
        if (values == null) {
            return ids;
        }
        if (!(values instanceof List<?> list)) {
            issues.add(new EditorialCatalog.Issue(field, "type", "Expected a list of record UUIDs."));
            return ids;
        }
        for (Object value : list) {
            try {
                if (!ids.add(UUID.fromString(String.valueOf(value)))) {
                    issues.add(new EditorialCatalog.Issue(field, "duplicate", "List every record only once."));
                    return ids;
                }
            } catch (IllegalArgumentException invalid) {
                issues.add(new EditorialCatalog.Issue(field, "type", "Expected a list of record UUIDs."));
                return ids;
            }
        }
        return ids;
    }

    private static void unknown(Map<String, Object> body, Set<String> allowed, String prefix,
                                List<EditorialCatalog.Issue> issues) {
        body.keySet().stream().filter(key -> !allowed.contains(key)).sorted().forEach(key -> issues.add(
                new EditorialCatalog.Issue(prefix + key, "unknown-property", "This property is not accepted.")));
    }

    private static Map<String, Object> strings(Map<?, ?> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        map.forEach((key, value) -> copy.put(String.valueOf(key), value));
        return copy;
    }
}

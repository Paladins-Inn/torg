/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Issue;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor.Reference;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Shared markup check of drafts and saves, for typed source and guided insertions alike. Only changed fields are
 * checked, and within them only new or changed constructs: malformed, unclosed or nested publication conditions,
 * conditions naming unknown publications or, for scoped editors, publications outside their editorial scope, and
 * Codex references to unresolved targets are reported, while untouched legacy constructs are preserved as they are.
 * Each diagnostic names the field and the line and column of the affected construct; it never echoes source, the
 * named publication or the reference target, and the source itself is never rewritten.
 */
@RequiredArgsConstructor
public final class EditorialMarkupValidator {
    /** Issue code of a new condition naming a known publication outside the caller's editorial scope. */
    public static final String OUT_OF_SCOPE = "out-of-scope";
    private static final Pattern CONDITION = Pattern.compile("<IF:!?([a-z0-9-]+)>");
    private static final String CLOSE = "</IF>";
    private final EditorialReferenceLookup lookup;

    /**
     * Checks the changed fields for an editor-in-chief, reporting the raw field keys.
     *
     * @param saved text fields of the stored record keyed by field key
     * @param proposed text fields of the proposed record keyed by field key
     * @return the diagnostics; empty when the changed markup is acceptable
     */
    public List<Issue> validate(Map<String, String> saved, Map<String, String> proposed) {
        return validate(saved, proposed, new EditorialScope.Grants(true, Set.of()), UnaryOperator.identity());
    }

    /**
     * Checks the changed fields.
     *
     * @param saved text fields of the stored record keyed by field key
     * @param proposed text fields of the proposed record keyed by field key
     * @param grants the caller's effective editorial grants; new conditions must stay within them
     * @param location maps a field key to the location reported to the caller, hiding keys derived from values
     * @return the diagnostics; empty when the changed markup is acceptable
     */
    public List<Issue> validate(Map<String, String> saved, Map<String, String> proposed, EditorialScope.Grants grants,
                                UnaryOperator<String> location) {
        List<Issue> issues = new ArrayList<>();
        for (var field : proposed.entrySet()) {
            String before = saved.get(field.getKey());
            String after = field.getValue();
            if (!Objects.equals(before, after)) {
                String where = location.apply(field.getKey());
                conditions(where, before, after, grants, issues);
                references(where, before, after, issues);
            }
        }
        return issues;
    }

    private void conditions(String field, String before, String after, EditorialScope.Grants grants,
                            List<Issue> issues) {
        List<String> constructs = ConditionalBlockProcessor.constructs(after);
        if (ConditionalBlockProcessor.dependencies(after).isEmpty()) {
            if (!constructs.equals(ConditionalBlockProcessor.constructs(before))) {
                issues.add(new Issue(field, "malformed-condition", "A publication condition is malformed, unclosed or"
                        + " nested" + at(after, offsets(after, constructs).get(broken(constructs))) + "."));
            }
            return;
        }
        Set<String> added = publications(constructs);
        added.removeAll(publications(ConditionalBlockProcessor.constructs(before)));
        if (added.isEmpty()) {
            return;
        }
        Set<String> known = lookup.knownPublications(Set.copyOf(added));
        Set<String> unknown = new HashSet<>(added);
        unknown.removeAll(known);
        if (!unknown.isEmpty()) {
            issues.add(new Issue(field, "unknown-publication", "A condition names a publication that does not exist"
                    + at(after, first(after, constructs, unknown)) + "."));
            return;
        }
        if (!grants.chief()) {
            Set<String> foreign = new HashSet<>(added);
            foreign.removeAll(grants.publicationIds());
            if (!foreign.isEmpty()) {
                issues.add(new Issue(field, OUT_OF_SCOPE, "A condition names a publication outside your editorial"
                        + " scope" + at(after, first(after, constructs, foreign)) + "."));
            }
        }
    }

    private void references(String field, String before, String after, List<Issue> issues) {
        Set<Reference> added = new HashSet<>(EntityReferenceProcessor.references(after));
        added.removeAll(EntityReferenceProcessor.references(before));
        Map<EntityType, Set<String>> byType = added.stream().collect(Collectors.groupingBy(Reference::type,
                Collectors.mapping(Reference::identifier, Collectors.toSet())));
        int position = -1;
        for (var entry : byType.entrySet()) {
            Set<String> resolved = lookup.resolvableReferences(entry.getKey(), entry.getValue());
            for (String identifier : entry.getValue()) {
                if (!resolved.contains(identifier)) {
                    int offset = after.indexOf("<" + entry.getKey().tag() + ":" + identifier + ">");
                    position = position < 0 ? offset : Math.min(position, offset);
                }
            }
        }
        if (position >= 0) {
            issues.add(new Issue(field, "unresolved-reference", "A Codex reference points to no existing entry"
                    + at(after, position) + "."));
        }
    }

    /** Index of the first construct that breaks the single, unnested block structure, or of the unclosed opening. */
    private static int broken(List<String> constructs) {
        int open = -1;
        for (int i = 0; i < constructs.size(); i++) {
            String construct = constructs.get(i);
            if (open < 0 && CONDITION.matcher(construct).matches()) {
                open = i;
            } else if (open >= 0 && CLOSE.equals(construct)) {
                open = -1;
            } else {
                return i;
            }
        }
        return Math.max(open, 0);
    }

    /** Offset of the first condition naming one of {@code publications}. */
    private static int first(String text, List<String> constructs, Set<String> publications) {
        // The publications were collected from these very constructs, so one of them always names one.
        List<Integer> offsets = offsets(text, constructs);
        return IntStream.range(0, constructs.size())
                .filter(i -> {
                    Matcher matcher = CONDITION.matcher(constructs.get(i));
                    return matcher.matches() && publications.contains(matcher.group(1));
                })
                .mapToObj(offsets::get)
                .findFirst()
                .orElseThrow();
    }

    /** Source offsets of the constructs, which are listed in source order. */
    private static List<Integer> offsets(String text, List<String> constructs) {
        List<Integer> offsets = new ArrayList<>();
        int from = 0;
        for (String construct : constructs) {
            int offset = text.indexOf(construct, from);
            offsets.add(offset);
            from = offset + construct.length();
        }
        return offsets;
    }

    /** The line and column of a source offset, both counted from one. */
    private static String at(String text, int offset) {
        int line = 1;
        int start = 0;
        for (int i = 0; i < offset; i++) {
            if (text.charAt(i) == '\n') {
                line++;
                start = i + 1;
            }
        }
        return " (line " + line + ", column " + (offset - start + 1) + ")";
    }

    private static Set<String> publications(List<String> constructs) {
        Set<String> ids = new HashSet<>();
        for (String construct : constructs) {
            Matcher matcher = CONDITION.matcher(construct);
            if (matcher.matches()) {
                ids.add(matcher.group(1));
            }
        }
        return ids;
    }
}

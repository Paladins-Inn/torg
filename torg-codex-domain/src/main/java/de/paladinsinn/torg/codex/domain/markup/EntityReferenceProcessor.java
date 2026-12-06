/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;


import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EntityReferenceProcessor {

    private static final Pattern ENTITY_REF = Pattern.compile(
            "<([a-z][-a-z]*):([a-z0-9][-a-z0-9]*)>"
);

    /**
     * A Codex reference of a known entity type found in source.
     *
     * @param type the referenced entity type
     * @param identifier the referenced canonical slug or UUID string
     */
    public record Reference(EntityType type, String identifier) {
    }

    /**
     * Finds the Codex references of known entity types in source without rendering it.
     *
     * @param text the uncensored source; may be {@code null}
     * @return the distinct references
     */
    public static Set<Reference> references(String text) {
        Set<Reference> found = new HashSet<>();
        Matcher matcher = ENTITY_REF.matcher(text == null ? "" : text);
        while (matcher.find()) {
            String identifier = matcher.group(2);
            EntityType.fromTag(matcher.group(1)).ifPresent(type -> found.add(new Reference(type, identifier)));
        }
        return Set.copyOf(found);
    }

    /**
     * Replaces entity references with links to the referenced entities.
     *
     * @param text the markup to process
     * @return the processed markup
     */
    public String process(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        Matcher matcher = ENTITY_REF.matcher(text);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String typeTag = matcher.group(1);
            String entityId = matcher.group(2);

            var entityType = EntityType.fromTag(typeTag);
            if (entityType.isPresent()) {
                String displayName = EntityType.toDisplayName(entityId);
                String link = "<a href=\"" + entityType.get().urlSegment() + entityId
                        + "\" class=\"entity-ref entity-ref-" + typeTag + "\">"
                        + displayName + "</a>";
                matcher.appendReplacement(result, Matcher.quoteReplacement(link));
            } else {
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group()));
            }
        }
        matcher.appendTail(result);

        return result.toString();
    }
}

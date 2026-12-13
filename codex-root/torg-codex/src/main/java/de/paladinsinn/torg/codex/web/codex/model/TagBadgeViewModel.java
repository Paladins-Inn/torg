package de.paladinsinn.torg.codex.web.codex.model;

/**
 * A tag of a readable entry on its detail page (ADR-035), linking to the entry's category filtered by the tag.
 *
 * @param label tag path, such as {@code Magic › Fire}
 * @param href  category list filtered by the tag
 */
public record TagBadgeViewModel(String label, String href) {
}

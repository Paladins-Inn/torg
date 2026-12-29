/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent domain model for a faction of the Possibility Wars, for example the Delphi Council. The Torg
 * Codex leads the factions, and the DCIS takes them over (ADR-043); the XP account of a faction exists only in the DCIS.
 *
 * <p>The {@code slug} ({@link FactionSlug}) and the {@code cosm} are set at creation and never change. The images are
 * ids of the shared image function (ADR-042), {@code null} for none: the logo, the favicon (a square PNG image), and the
 * icon, a large symbol image.
 *
 * @param id             the stable identifier, the same in the DCIS
 * @param slug           the stable slug, which is also the reader slug
 * @param name           the display name
 * @param clearanceLevel the clearance level, or {@code null}
 * @param products       the codex ids of the assigned products
 * @param cosm           the slug of the cosm
 * @param systemName     the name of the information system of the faction, or {@code null} for the default of the DCIS
 * @param text           the description as Markdown source
 * @param logo           the id of the logo, or {@code null}
 * @param favicon        the id of the favicon, or {@code null}
 * @param icon           the id of the icon, or {@code null}
 */
public record Faction(
    @NotNull UUID id,
    @NotNull String slug,
    @NotNull String name,
    ClearanceLevel clearanceLevel,
    Set<String> products,
    String cosm,
    String systemName,
    String text,
    UUID logo,
    UUID favicon,
    UUID icon
) implements ProductBoundEntry {
    /** The slug of the cosm of a new faction without another choice, as in the DCIS. */
    public static final String DEFAULT_COSM = "core-earth";

    @Override
    public EntityType entityType() {
        return EntityType.FACTION;
    }

    @Override
    public Set<String> cosmSlugs() {
        return CatalogEntry.normalizeSlugs(cosm == null ? Set.of() : Set.of(cosm));
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Faction;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a faction that may leave the Torg Codex: what an anonymous reader sees, together with the identifiers and
 * the images, which are public (ADR-019, ADR-042, ADR-043).
 *
 * <p>An anonymous reader who owns no publication of the faction sees only a purchase teaser. Then {@link #restricted()}
 * is {@code true}, and the cosm, the system name, and the description are {@code null}. The description is also
 * {@code null} if a condition censors a part of it.
 *
 * @param id           the stable id
 * @param slug         the stable slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser
 * @param cosm         the slug of the cosm, or {@code null} if hidden
 * @param systemName   the name of the information system, or {@code null} for none or if hidden
 * @param description  the description as Markdown source, or {@code null} for none or if censored
 * @param publications the codex ids of the publications, sorted
 * @param logo         the id of the logo, or {@code null}
 * @param favicon      the id of the favicon, or {@code null}
 * @param icon         the id of the icon, or {@code null}
 */
public record PublicFaction(UUID id, String slug, String name, boolean restricted, String cosm, String systemName,
                            String description, List<String> publications, UUID logo, UUID favicon, UUID icon) {

    /** Copies the publications. */
    public PublicFaction {
        publications = List.copyOf(publications);
    }

    /**
     * Reduces a faction to its public part.
     *
     * @param faction the complete faction
     * @param policy  the access rule of the readers
     * @return the public part; empty for a faction without publications, which no reader finds
     */
    public static Optional<PublicFaction> of(final Faction faction, final CatalogAccessPolicy policy) {
        Objects.requireNonNull(faction, "faction");
        AccessDecision decision = policy.decide(faction, OwnedProducts.anonymous());
        if (decision == AccessDecision.UNASSIGNED) {
            return Optional.empty();
        }
        boolean restricted = decision != AccessDecision.GRANTED;
        return Optional.of(new PublicFaction(faction.id(), faction.slug(), faction.name(), restricted,
                restricted ? null : faction.cosm(), restricted ? null : PublicText.of(faction.systemName()),
                restricted ? null : PublicText.of(faction.text()),
                faction.productCodexIds().stream().sorted().toList(),
                faction.logo(), faction.favicon(), faction.icon()));
    }
}

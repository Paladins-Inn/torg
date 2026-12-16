/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Browser-only driving port rendering an already authorized draft for a simulated reader (ADR-026, Constitution
 * Principle V). The simulated ownership starts at the free tier and may add only publications the authorized draft
 * assigns or names in a condition, within the editor's grants. It applies to this draft only: it is not an
 * identity, not stored, not an authority and never used to read further records. The admin API never uses it.
 */
public interface EditorialPreview {

    /** Visibility of the draft for the simulated reader. */
    enum Visibility {
        /** The simulated reader may open the entry; sections are rendered. */
        READABLE,
        /** The simulated reader would receive the purchase teaser. */
        TEASER,
        /** The entry has no publication assignment and is invisible to readers. */
        HIDDEN
    }

    /**
     * One rendered part of the preview.
     * @param label field label
     * @param html sanitized HTML for Markdown fields, or {@code null} for plain values
     * @param text plain value for non-Markdown fields, or {@code null}
     */
    record Section(String label, String html, String text) { }

    /**
     * A publication whose ownership the preview may switch.
     * @param codexId publication Codex ID
     * @param name publication name
     * @param owned whether the simulated reader owns it
     */
    record Ownership(String codexId, String name, boolean owned) { }

    /**
     * @param visibility outcome of the reader access rules for the simulated ownership
     * @param simulatedProducts the simulated reader's products: the free tier and the selected publications, sorted
     * @param ownerships the switchable publications of the draft, sorted by name
     * @param sections rendered fields when readable, otherwise empty
     */
    record Rendering(Visibility visibility, List<String> simulatedProducts, List<Ownership> ownerships,
                     List<Section> sections) {
        public Rendering {
            simulatedProducts = List.copyOf(simulatedProducts);
            ownerships = List.copyOf(ownerships);
            sections = List.copyOf(sections);
        }
    }

    /**
     * Authorizes the stored record and the proposed draft and validates it, then renders it for a reader owning the
     * free tier and {@code owned}, without saving anything.
     *
     * @param area category
     * @param record stored record, or {@code null} for a creation
     * @param change the draft
     * @param owned simulated publication Codex IDs; each must be switchable for this draft, otherwise the preview
     *              is denied
     * @return the rendering
     */
    Rendering preview(String area, UUID record, EditorialCatalog.Change change, Set<String> owned);
}

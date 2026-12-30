/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;

import java.util.*;

/**
 * A named collection of spells unlocked by a specific perk (e.g. Mage, Cyberwitch).
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_spell_list")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@AssociationOverride(name = "products", joinTable = @JoinTable(name = "torg_spell_list_products",
        joinColumns = @JoinColumn(name = "list_id")))
@AssociationOverride(name = "cosms", joinTable = @JoinTable(name = "torg_spell_list_cosms",
        joinColumns = @JoinColumn(name = "list_id")))
@AssociationOverride(name = "unlockingPerks", joinTable = @JoinTable(name = "torg_spell_list_unlocking_perks",
        joinColumns = @JoinColumn(name = "list_id")))
public class SpellList extends CatalogListEntity {

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_spell_list_entries", joinColumns = @JoinColumn(name = "list_id"))
    @OrderColumn(name = "entry_order")
    @Column(name = "spell_id")
    private List<UUID> spells = new ArrayList<>();
}

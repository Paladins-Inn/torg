/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.CampaignTestData;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The images of a faction against PostgreSQL (ADR-042, ADR-043): the expand changeset, the embedded columns, the
 * mapping in both directions, and the image reference check over the faction images. All values are synthetic.
 */
class FactionImagePersistenceIT extends DcisPersistenceTestSupport {
    private static final UUID LOGO = UUID.fromString("0000000a-000b-400c-800d-000000000101");
    private static final UUID FAVICON = UUID.fromString("0000000a-000b-400c-800d-000000000102");
    private static final UUID SYMBOL = UUID.fromString("0000000a-000b-400c-800d-000000000103");

    @Autowired
    private JpaFactionPersistenceAdapter factions;
    @Autowired
    private FactionRepository factionRepository;
    @Autowired
    private OperativeRepository operativeRepository;
    @Autowired
    private MissionRepository missionRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private NoteToOperativesRepository noteRepository;

    private Faction saved(final Faction faction) {
        return factions.save(faction, CampaignTestData.entry(HistoryOwnerType.FACTION, faction.getId(),
                CampaignTestData.ORGA, "Modified faction"));
    }

    @Test
    void theImagesAreStoredAndReadBackAndRemovedAgain() {
        Faction faction = saved(Faction.newFor("syn-images", "SYN Images", null, Faction.DEFAULT_COSM,
                Faction.DEFAULT_COSM_ID, null, CampaignTestData.CLOCK));
        assertThat(factions.findBySlug("syn-images").orElseThrow().getLogo()).isNull();

        Faction stored = factions.findBySlug("syn-images").orElseThrow();
        saved(stored.withImage(FactionImageKind.LOGO, new FactionImage(LOGO, "https://images.example.org/logo.png",
                        "SYN logo"), CampaignTestData.CLOCK)
                .withImage(FactionImageKind.FAVICON, new FactionImage(FAVICON, null, null), CampaignTestData.CLOCK)
                .withImage(FactionImageKind.SYMBOL, new FactionImage(SYMBOL, null, "SYN symbol"),
                        CampaignTestData.CLOCK));

        Faction read = factions.findById(faction.getId()).orElseThrow();
        assertThat(read.getLogo()).isEqualTo(new FactionImage(LOGO, "https://images.example.org/logo.png",
                "SYN logo"));
        assertThat(read.getFavicon()).isEqualTo(new FactionImage(FAVICON, null, null));
        assertThat(read.getSymbol()).isEqualTo(new FactionImage(SYMBOL, null, "SYN symbol"));

        saved(read.withImage(FactionImageKind.LOGO, null, CampaignTestData.CLOCK));
        assertThat(factions.findById(faction.getId()).orElseThrow().getLogo()).isNull();
        assertThat(jdbc.queryForObject("SELECT logo_image_id FROM dcis_faction WHERE id = ?", UUID.class,
                faction.getId())).isNull();
    }

    @Test
    void aFactionImageCountsAsAReferenceOfTheImage() {
        Faction faction = Faction.newFor("syn-referenced", "SYN Referenced", null, Faction.DEFAULT_COSM,
                Faction.DEFAULT_COSM_ID, null, CampaignTestData.CLOCK);
        saved(faction.withImage(FactionImageKind.SYMBOL, new FactionImage(SYMBOL, null, null),
                CampaignTestData.CLOCK));
        JpaImageReferenceAdapter adapter = new JpaImageReferenceAdapter(operativeRepository, missionRepository,
                reportRepository, noteRepository, factionRepository);

        assertThat(factionRepository.usesImage(SYMBOL)).isTrue();
        assertThat(adapter.isReferenced("/images/" + SYMBOL)).isTrue();
        assertThat(adapter.isReferenced("/images/" + SYMBOL.toString().toUpperCase())).isTrue();
        assertThat(adapter.isReferenced("/images/" + LOGO)).isFalse();
        assertThat(adapter.isReferenced("https://images.example.org/x.png")).isFalse();
    }
}

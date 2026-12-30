/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentGrant;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The change log of the DCIS in the real application (ADR-053, ADR-066): the history entries of the use cases, ordinary and
 * legal ones, lead to the values before and after, and neither the deletion of an operative nor the purge of its owner
 * leaves a former value. All data is synthetic.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisChangeLogIT {
    private static final String FACTION = "delphi-council";
    private static final String SECRET = "SYN-FORMER";

    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private OperativeCommand operatives;
    @Autowired
    private OperativeQuery operativeQuery;
    @Autowired
    private NewsConsentCommand consents;
    @Autowired
    private ChangeLog changes;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID profile;
    private OperativeCaller owner;
    private UUID id;

    @BeforeEach
    void createOperative() {
        TestUserProfiles.TestUser handler = TestUserProfiles.signIn(login, "it-change-log-"
                + UUID.randomUUID().toString().substring(0, 8), "HANDLER");
        profile = handler.profileId();
        owner = handler.caller("HANDLER");
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("syn",
                null, List.of(new UserProfileAuthority(profile))));
        id = operatives.save(FACTION, operativeQuery.newOperative(FACTION, profile).toBuilder()
                .name(SECRET + " One").description(SECRET + " description").build(), owner).getId();
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM dcis_news_consent_evidence WHERE operative_id = ?", id);
        jdbc.update("DELETE FROM dcis_news_consent_repeat WHERE operative_id = ?", id);
        jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", id);
        jdbc.update("DELETE FROM dcis_operative WHERE id = ?", id);
    }

    private Operative stored() {
        return operativeQuery.findById(id).orElseThrow();
    }

    /** The change behind the newest history entry of the operative with the given text. */
    private ObjectChange changeOf(final String entry) {
        Long revision = jdbc.queryForObject("SELECT revision FROM history_entry WHERE owner_id = ? AND data LIKE ?"
                + " ORDER BY created DESC LIMIT 1", Long.class, id, entry + "%");
        return changes.find(de.paladinsinn.torg.dcis.data.model.Operative.class, id, revision).orElseThrow();
    }

    /** How many values of the change log contain the text. */
    private int formerValues(final String text) {
        int found = 0;
        for (Map<String, Object> column : jdbc.queryForList("SELECT table_name, column_name FROM"
                + " information_schema.columns WHERE table_schema = 'dcis' AND data_type <> 'boolean'"
                + " AND (table_name LIKE '%\\_aud' OR table_name = 'torg_revision')")) {
            found += jdbc.queryForObject("SELECT count(*) FROM " + column.get("table_name") + " WHERE "
                    + column.get("column_name") + "::text LIKE ?", Integer.class, "%" + text + "%");
        }
        return found;
    }

    @Test
    void theEntriesOfTheUseCasesLeadToTheValuesBeforeAndAfter() {
        operatives.save(FACTION, stored().toBuilder().occupation("SYN pilot").build(), owner);

        assertThat(changeOf("Created operative").revision().kind()).isEqualTo(ChangeKind.CREATED);
        ObjectChange modified = changeOf("Modified operative");
        assertThat(modified.revision().actor()).isEqualTo(profile);
        assertThat(modified.fields()).containsExactly(new FieldChange("occupation", null, "SYN pilot"));
    }

    @Test
    void aLegalEntryKnowsTheRevisionOfItsOwnTransaction() {
        consents.grant(FACTION, id, new NewsConsentGrant("2026-12-31", "en", true), owner);

        assertThat(changeOf("Granted the consent").fields()).extracting(FieldChange::field)
                .containsExactlyInAnyOrder("newsConsentSince", "newsConsentDeclaration");
    }

    @Test
    void aDeletionAndAPurgeLeaveNoFormerValue() {
        operatives.save(FACTION, stored().toBuilder().name(SECRET + " Two").build(), owner);
        consents.grant(FACTION, id, new NewsConsentGrant("2026-12-31", "en", true), owner);
        consents.withdraw(FACTION, id, false, owner);
        assertThat(formerValues(SECRET)).as("the withdrawal of a consent removes nothing").isPositive();

        operatives.pseudonymize(FACTION, id, owner);

        assertThat(formerValues(SECRET)).isZero();
        assertThat(formerValues(profile.toString())).as("the operative stays with its owner").isPositive();

        SecurityContextHolder.clearContext();
        assertThat(lifecycle.close(profile)).isTrue();
        jdbc.update("UPDATE torg_user_profile SET purge_after = now() - interval '1 day' WHERE id = ?", profile);
        assertThat(lifecycle.purge(profile)).isTrue();

        assertThat(formerValues(profile.toString())).isZero();
        assertThat(formerValues(SECRET)).isZero();
        assertThat(stored().getOwner()).isNull();
    }
}

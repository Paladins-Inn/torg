/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the DCIS without an OIDC registration and without a JWT issuer: Liquibase and schema validation run, the
 * use cases are wired, reading is public and everything that changes data is denied (fail closed).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisApplicationIT {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private OperativeQuery query;

    @Autowired
    private OperativeCommand command;

    @Autowired
    private OperativePersistencePort persistence;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void wiresTheUseCasesWithATransactionalPersistenceAdapter() {
        assertThat(query).isSameAs(command);
        assertThat(AopUtils.isAopProxy(persistence)).isTrue();
    }

    @Test
    void savesAndReadsOperativesThroughTheUseCases() {
        // The synthetic profile test-player-a owns the operative (ADR-056).
        OperativeCaller player = new OperativeCaller("test-player-a", Set.of("PLAYER"), TestUserProfiles.PLAYER_A);
        Operative created = command.save(query.newOperative(TestUserProfiles.PLAYER_A).toBuilder()
                .name("Quin-" + UUID.randomUUID().toString().substring(0, 8)).build(), player);

        assertThat(query.findActiveById(created.getId())).isPresent();

        Operative retired = command.retire(created, player);

        assertThat(query.findActiveById(retired.getId())).isEmpty();
        // Deleting an operative pseudonymizes it (ADR-041): the record stays, the player is gone, and the operative
        // belongs to the organisation (no owner).
        command.delete(retired, player);
        assertThat(query.findById(retired.getId())).get()
                .extracting(Operative::getOwner, Operative::getName)
                .containsExactly(null,
                        Operative.PSEUDONYM_PREFIX + retired.getId().toString().replace("-", ""));
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void theRootAndTheListArePublic() throws Exception {
        // the root is the home page (ADR-043), no longer a redirect to the list of the operatives
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/operative")).andExpect(status().isOk());
    }

    @Test
    void everythingThatChangesDataIsDeniedWithoutIdentityProvider() throws Exception {
        // without an identity provider, a page that needs a login leads to the home page too; the API answers 401
        mvc.perform(get("/operative/new")).andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("/?notice=login-required"));
        mvc.perform(get("/api/operative")).andExpect(status().isOk());
        mvc.perform(post("/api/operative").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }
}

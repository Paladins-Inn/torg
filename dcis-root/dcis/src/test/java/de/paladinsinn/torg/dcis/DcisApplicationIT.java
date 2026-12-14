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
        OperativeCaller player = new OperativeCaller("klenkes74", Set.of("PLAYER"));
        Operative created = command.save(query.newOperative("klenkes74").toBuilder().name("Quin").build(), player);

        assertThat(query.findActiveById(created.getId())).isPresent();

        Operative retired = command.retire(created, player);

        assertThat(query.findActiveById(retired.getId())).isEmpty();
        // Deleting an operative pseudonymizes it (ADR-041): the record stays, the player is gone.
        command.delete(retired, player);
        assertThat(query.findById(retired.getId())).get()
                .extracting(Operative::getNameSpace, Operative::getName)
                .containsExactly(Operative.PSEUDONYM_NAMESPACE,
                        Operative.PSEUDONYM_PREFIX + retired.getId().toString().replace("-", ""));
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void theRootAndTheListArePublic() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/delphi-council/"));
        mvc.perform(get("/delphi-council/")).andExpect(status().isOk());
    }

    @Test
    void everythingThatChangesDataIsDeniedWithoutIdentityProvider() throws Exception {
        mvc.perform(get("/delphi-council/new")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/factions/delphi-council/operatives")).andExpect(status().isOk());
        mvc.perform(post("/api/factions/delphi-council/operatives").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }
}

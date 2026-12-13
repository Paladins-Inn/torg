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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the DCIS without an OIDC registration: Liquibase and schema validation run, the use cases are wired and
 * all non-public requests are denied (fail closed).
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
        command.delete(retired, player);
        assertThat(query.findById(retired.getId())).isEmpty();
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void everythingElseIsDeniedWithoutIdentityProvider() throws Exception {
        mvc.perform(get("/")).andExpect(status().isUnauthorized());
    }
}

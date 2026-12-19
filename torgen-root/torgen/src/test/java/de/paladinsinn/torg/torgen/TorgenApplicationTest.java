/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.torgen;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TorgenApplicationTest {
    @Autowired
    private ApplicationContext context;

    @Test
    void scaffoldStartsWithoutADatabase() {
        assertThat(context.getBean(TorgenApplication.class)).isNotNull();
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@EntityScan({
    "de.paladinsinn.torg.codex.data.model",
    "de.kaiserpfalz.liquibase"
})
@EnableJpaRepositories({
    "de.paladinsinn.torg.codex.data.repository",
    "de.kaiserpfalz.liquibase"
})
public class TorgCodexDataApplication {

    public static void main(String[] args) {
        SpringApplication.run(TorgCodexDataApplication.class, args);
    }
}

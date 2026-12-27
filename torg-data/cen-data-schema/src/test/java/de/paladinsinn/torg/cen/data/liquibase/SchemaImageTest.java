/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.liquibase;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The schema image {@code cen-data-schema} has the same form as the one of DCIS (ADR-047): an image
 * {@code FROM scratch} with the version as build argument, and a stage script that copies only files of git below
 * {@code db/} of this module and of the core modules {@code torg-content} and {@code torg-security} into
 * {@code target/docker/schema}.
 */
class SchemaImageTest {
    private static final Path DOCKER = Path.of("src", "main", "docker");

    @Test
    void theDockerfileCopiesTheChangelogsReadOnlyBelowSchema() throws IOException {
        assertThat(Files.readString(DOCKER.resolve("Dockerfile"))).contains("FROM scratch")
                .contains("ARG VERSION=unknown")
                .contains("org.opencontainers.image.title=\"cen-data-schema\"")
                .contains("org.opencontainers.image.version=\"${VERSION}\"")
                .contains("COPY --chown=1000:1000 --chmod=0555 db/ /schema/db/");
    }

    @Test
    void theStageScriptCopiesOnlyTheFilesOfGitBelowDb() throws IOException {
        Path script = DOCKER.resolve("stage-schema-image.sh");

        assertThat(Files.isExecutable(script)).isTrue();
        assertThat(Files.readString(script))
                .contains("CONTEXT=\"${MODULE}/target/docker/schema\"")
                .contains("MASTER=\"db/changelog/cen-schema.changelog-master.yaml\"")
                .contains("ls-files -z --cached --others --exclude-standard -- \"${relative}/src/main/resources/db\")")
                .contains("copy_changelogs \"${MODULE}\"")
                .contains("copy_changelogs \"${ROOT}/core-root/torg-content\"")
                .contains("copy_changelogs \"${ROOT}/core-root/torg-security\"");
    }
}

/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scope check (ADR-047): the open data of DCIS is the seed faction {@code delphi-council} (ADR-043), one changeset with
 * one load file. Its data image has the same form as the one of the Torg Codex, without articles: the metadata names
 * the system, the variant, the data version, and the schema versions the data works with, and the stage script copies
 * only files of git.
 */
class OpenDataScopeTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");
    private static final Path DOCKER = Path.of("src", "main", "docker");
    private static final Path CONTEXT = Path.of("target", "docker");

    @Test
    void holdsTheMasterAndTheLoadOfTheFactions() throws IOException {
        try (var stream = Files.walk(DB)) {
            assertThat(stream.filter(Files::isRegularFile).map(path -> DB.relativize(path).toString()).toList())
                    .containsExactlyInAnyOrder("changelog/dcis-open.changelog-master.yaml",
                            "changelog/2026-12-21-001-migrate.yaml", "load/open/dcis_faction.csv",
                            "changelog/dcis-data-open-version.yaml", "changelog/dcis-data-open-version.properties");
        }
    }

    @Test
    void theOnlyFactionIsTheSeedFaction() throws IOException {
        List<String> rows = Files.readAllLines(DB.resolve("load/open/dcis_faction.csv")).stream()
                .filter(line -> !line.isBlank())
                .toList();

        assertThat(rows).hasSize(2);
        assertThat(rows.getFirst()).isEqualTo("id,version,created,modified,slug,name,description");
        assertThat(rows.get(1)).startsWith("\"d0489453-ced8-4a79-a6fd-dcdd5bbdb725\",\"0\",")
                .endsWith(",\"delphi-council\",\"Delphi Council\",\"The Delphi Council is a Core-Earth organization."
                        + " It organizes the resistance against the invaders.\"");
    }

    @Test
    @SuppressWarnings("unchecked")
    void theImageMetadataNamesSystemAndSchemaVersions() throws IOException {
        Map<String, Object> metadata = new Yaml().load(Files.readString(DOCKER.resolve("torg-data.yaml")));

        assertThat(metadata).containsOnlyKeys("system", "variant", "dataVersion", "schemaVersions")
                .containsEntry("system", "dcis").containsEntry("variant", "open")
                .containsEntry("dataVersion", "${project.version}")
                .containsEntry("schemaVersions", "${torg.data.schema-versions}");
    }

    @Test
    @SuppressWarnings("unchecked")
    void mavenGeneratesTheImageMetadataIntoTheBuildContext() throws IOException {
        Map<String, Object> metadata = new Yaml().load(Files.readString(CONTEXT.resolve("torg-data.yaml")));

        assertThat(metadata).containsEntry("system", "dcis").containsEntry("variant", "open");
        assertThat(metadata.get("dataVersion").toString()).matches("\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
        assertThat(metadata.get("schemaVersions").toString()).matches("[\\[(][^,]*,[^,]*[\\])]");
    }

    @Test
    void theDockerfileCarriesTheSchemaVersionLabel() throws IOException {
        String dockerfile = Files.readString(DOCKER.resolve("Dockerfile"));

        assertThat(dockerfile).contains("FROM scratch")
                .contains("ARG VERSION=unknown")
                .contains("ARG SCHEMA_VERSIONS=unknown")
                .contains("org.opencontainers.image.version=\"${VERSION}\"")
                .contains("de.paladins-inn.torg.schema-versions=\"${SCHEMA_VERSIONS}\"")
                .contains("COPY --chown=1000:1000 --chmod=0555 db/ /data/db/")
                .contains("COPY --chown=1000:1000 --chmod=0444 torg-data.yaml /data/torg-data.yaml")
                .doesNotContain("COPY --chown=1000:1000 --chmod=0555 articles/");
    }

    @Test
    void theStageScriptCopiesOnlyTheFilesOfGitBelowDb() throws IOException {
        Path script = DOCKER.resolve("stage-open-image.sh");

        assertThat(Files.isExecutable(script)).isTrue();
        assertThat(Files.readString(script))
                .contains("ls-files -z --cached --others --exclude-standard -- \"${RELATIVE}/db\")")
                .contains("CONTEXT=\"${MODULE}/target/docker\"")
                .doesNotContain("${RELATIVE}/articles");
    }
}

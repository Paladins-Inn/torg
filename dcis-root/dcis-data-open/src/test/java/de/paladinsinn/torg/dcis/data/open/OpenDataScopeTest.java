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
 * Scope check (ADR-047): DCIS has no open data yet, so this module holds the open master and nothing else, and its
 * image metadata names the schema versions the data works with.
 */
class OpenDataScopeTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");

    @Test
    void holdsNoDataYet() throws IOException {
        try (var stream = Files.walk(DB)) {
            assertThat(stream.filter(Files::isRegularFile).map(path -> DB.relativize(path).toString()).toList())
                    .containsExactlyInAnyOrder("changelog/dcis-open.changelog-master.yaml",
                            "changelog/dcis-data-open-version.yaml", "changelog/dcis-data-open-version.properties");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void theImageMetadataNamesSystemAndSchemaVersions() throws IOException {
        Map<String, Object> metadata = new Yaml().load(Files.readString(Path.of("src", "main", "docker", "torg-data.yaml")));

        assertThat(metadata).containsEntry("system", "dcis").containsEntry("data", "open")
                .containsEntry("schema-versions", "@torg.data.schema-versions@")
                .containsEntry("master", "db/changelog/dcis-open.changelog-master.yaml");
        assertThat(List.copyOf(metadata.keySet())).contains("data-version");
    }

    @Test
    void theDockerfileCarriesTheSchemaVersionLabel() throws IOException {
        String dockerfile = Files.readString(Path.of("src", "main", "docker", "Dockerfile"));

        assertThat(dockerfile).contains("FROM scratch")
                .contains("de.paladins-inn.torg.schema-versions=\"@torg.data.schema-versions@\"")
                .contains("COPY data/ /data/")
                .contains("COPY torg-data.yaml /data/torg-data.yaml");
    }
}

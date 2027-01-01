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
 * Scope check (ADR-047): the open data of DCIS is the seed faction {@code delphi-council} and the factions of the
 * seven invading cosms (ADR-043, Aysle with two), each with one changeset and one load file. Its data image has the same form as the one of the Torg Codex, with the article {@code home} below
 * {@code articles/} (ADR-054): the metadata names the system, the variant, the data version, and the schema versions the
 * data works with, and the stage script copies only files of git.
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
                            "changelog/2026-12-21-002-migrate.yaml", "load/open/dcis_cosm_faction.csv",
                            "changelog/2026-12-27-001-migrate.yaml", "changelog/2026-12-29-001-migrate.yaml",
                            "changelog/2026-12-29-101-migrate.yaml", "changelog/2026-12-29-201-migrate.yaml",
                            // the graphics of the legal texts about the processing by AI (ADR-054)
                            "changelog/2027-01-01-001-migrate.yaml", "load/open/torg_image.csv",
                            "load/open/images/ai-data-flow-dcis.de.png", "load/open/images/ai-data-flow-dcis.en.png",
                            "load/open/images/consent.de.png", "load/open/images/consent.en.png",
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
    void theCosmFactionsHaveTheSlugOfTheirCosm() throws IOException {
        List<String> rows = Files.readAllLines(DB.resolve("load/open/dcis_cosm_faction.csv")).stream()
                .filter(line -> !line.isBlank())
                .toList();

        assertThat(rows.getFirst()).isEqualTo("id,version,created,modified,slug,name,description,cosm,cosm_id,system_name");
        List<String[]> factions = rows.stream().skip(1).map(row -> row.split("\",\"")).toList();
        // the cells: id, version, created, modified, slug, name, description, cosm, cosm_id, system_name
        // (the first and last carry a quote)
        assertThat(factions).extracting(cells -> cells[4] + "|" + cells[5]).containsExactly(
                "living-land|Living Land", "aysle-light|Aysle Council of Light",
                "aysle-darkness|Aysle Council of Darkness", "tharkold|Tharkold", "orrorsh|Orrorsh",
                "pan-pacifica|Pan-Pacifica", "cyberpapacy|Cyberpapacy", "nile-empire|Nile Empire");
        assertThat(factions).allSatisfy(cells -> assertThat(cells[6]).startsWith("The organization of")
                .hasSizeLessThan(300));
        // the cosm of a faction is the slug of its cosm: Aysle has two factions with the cosm aysle
        assertThat(factions).extracting(cells -> cells[4] + "|" + cells[7]).containsExactly(
                "living-land|living-land", "aysle-light|aysle", "aysle-darkness|aysle", "tharkold|tharkold",
                "orrorsh|orrorsh", "pan-pacifica|pan-pacifica", "cyberpapacy|cyberpapacy",
                "nile-empire|nile-empire");
        // the Codex ID of the cosm: the same IDs as in the open data of the Torg Codex
        assertThat(factions).extracting(cells -> cells[7] + "|" + cells[8]).containsExactly(
                "living-land|07efcfee-4fb5-4b74-bb30-bf71c927e691", "aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f",
                "aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f", "tharkold|59e13c3d-c815-4c40-af50-8b788ecb43ff",
                "orrorsh|af5b89f6-755a-4c5d-bc4b-f0d72251cdd1", "pan-pacifica|ac0f5890-cfe3-4a06-8b92-3b46d630544d",
                "cyberpapacy|68e5839e-7687-4b9e-881f-efeb0a8aeed8", "nile-empire|db0a4833-3c91-46e3-b952-dca689018840");
        assertThat(factions).extracting(cells -> cells[0]).doesNotHaveDuplicates()
                .doesNotContain("\"d0489453-ced8-4a79-a6fd-dcdd5bbdb725");
    }

    @Test
    void theCosmFactionsHaveTheSystemNameOfTheirOrganization() throws IOException {
        List<String[]> factions = Files.readAllLines(DB.resolve("load/open/dcis_cosm_faction.csv")).stream()
                .filter(line -> !line.isBlank()).skip(1).map(row -> row.split("\",\"")).toList();

        assertThat(factions).extracting(cells -> cells[4] + "|" + cells[9].replace("\"", "")).containsExactly(
                "living-land|Lanala's Memory", "aysle-light|Council of Light Library",
                "aysle-darkness|Darkness Tomb", "tharkold|Kill Registry", "orrorsh|Ledger of Fear",
                "pan-pacifica|Intelligence Matrix", "cyberpapacy|Sanctum Index", "nile-empire|Dr. Mobius Archive");
        // the opponents of the Delphi Council never name their system after the Council
        assertThat(factions).allSatisfy(cells -> assertThat(cells[9]).doesNotContain("DCIS").doesNotContain("Delphi"));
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
                .contains("COPY --chown=1000:1000 --chmod=0555 articles/ /data/articles/");
    }

    @Test
    void theStageScriptCopiesOnlyTheFilesOfGitBelowDbAndArticles() throws IOException {
        Path script = DOCKER.resolve("stage-open-image.sh");

        assertThat(Files.isExecutable(script)).isTrue();
        assertThat(Files.readString(script))
                .contains("ls-files -z --cached --others --exclude-standard -- \"${RELATIVE}/db\" \"${RELATIVE}/articles\")")
                .contains("CONTEXT=\"${MODULE}/target/docker\"")
                .contains("articles/home.md");
    }
}

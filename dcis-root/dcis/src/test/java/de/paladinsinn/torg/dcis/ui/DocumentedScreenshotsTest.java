/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the rule of ADR-058 for screenshots: Git ignores generated screenshots, and the user documentation
 * references only those that the list of unignored screenshots names.
 */
class DocumentedScreenshotsTest {
    private static final Pattern REFERENCE = Pattern.compile("^image::dcis/(\\S+?\\.png)\\[", Pattern.MULTILINE);
    /** The attribute {@code :shot:} and the include of the partial that shows the shot for every device. */
    private static final Pattern SHOT = Pattern.compile(
            "^(?::shot: (\\S+)|(include::partial\\$screenshot\\.adoc\\[]))", Pattern.MULTILINE);
    private static final List<String> DEVICES = List.of("desktop", "tablet", "phone");
    private static final String LIST_MARKER = "# --- Unignored screenshots";

    private static Path root() {
        Path directory = Path.of("").toAbsolutePath();
        while (!Files.isRegularFile(directory.resolve("docs/modules/ROOT/images/dcis/.gitignore"))) {
            directory = directory.getParent();
        }
        return directory;
    }

    private static Set<String> unignored(Path root) throws IOException {
        Set<String> paths = new TreeSet<>();
        boolean inList = false;
        for (String line : Files.readAllLines(root.resolve("docs/modules/ROOT/images/dcis/.gitignore"))) {
            if (line.startsWith(LIST_MARKER)) {
                inList = true;
            } else if (inList && line.startsWith("!")) {
                paths.add(line.substring(1));
            }
        }
        return paths;
    }

    private static Set<String> referenced(Path root) throws IOException {
        Set<String> paths = new TreeSet<>();
        try (Stream<Path> pages = Files.walk(root.resolve("docs/modules/ROOT/pages"))) {
            for (Path page : pages.filter(p -> p.toString().endsWith(".adoc")).toList()) {
                String content = Files.readString(page);
                Matcher matcher = REFERENCE.matcher(content);
                while (matcher.find()) {
                    paths.add(matcher.group(1));
                }
                paths.addAll(included(content));
            }
        }
        return paths;
    }

    private static Set<String> included(String content) {
        Set<String> paths = new TreeSet<>();
        String shot = "";
        Matcher matcher = SHOT.matcher(content);
        while (matcher.find()) {
            if (matcher.group(2) == null) {
                shot = matcher.group(1);
            } else if (shot.startsWith("dcis/")) {
                for (String device : DEVICES) {
                    paths.add(shot.substring("dcis/".length()) + "-" + device + ".png");
                }
            }
        }
        return paths;
    }

    @Test
    void theDocumentationReferencesOnlyUnignoredScreenshots() throws IOException {
        Path root = root();

        assertThat(unignored(root)).containsAll(referenced(root));
    }

    @Test
    void everyUnignoredScreenshotIsReferencedAndExists() throws IOException {
        Path root = root();
        Set<String> unignored = unignored(root);

        assertThat(referenced(root)).containsAll(unignored);
        for (String path : unignored) {
            assertThat(root.resolve("docs/modules/ROOT/images/dcis").resolve(path)).isRegularFile();
        }
    }

    @Test
    void theListIsMarkedInTheGitignore() throws IOException {
        assertThat(Files.readString(root().resolve("docs/modules/ROOT/images/dcis/.gitignore")))
                .contains(LIST_MARKER);
    }
}

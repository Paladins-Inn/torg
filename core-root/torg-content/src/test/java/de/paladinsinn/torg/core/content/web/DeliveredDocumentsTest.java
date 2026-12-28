/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * No module of the repository ships an office document: the applications serve every file below {@code static} to
 * everybody, and {@code .gitignore} does not stop a file that is added by force. Contracts and reports stay outside.
 */
class DeliveredDocumentsTest {
    private static final Path REPOSITORY = Path.of("../..");
    private static final Set<String> DOCUMENTS = Set.of("pdf", "doc", "docx", "odt", "xls", "xlsx", "ods");
    private static final Set<String> SKIPPED = Set.of("target", "node_modules", "docs");

    @Test
    void noModuleShipsAnOfficeDocument() throws IOException {
        List<Path> resources = resourceDirectories();

        assertThat(resources).as("the resources of the modules").hasSizeGreaterThan(5);
        assertThat(resources).flatExtracting(DeliveredDocumentsTest::documents).isEmpty();
    }

    private static List<Path> resourceDirectories() throws IOException {
        List<Path> found = new ArrayList<>();
        Files.walkFileTree(REPOSITORY, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(final Path directory, final BasicFileAttributes attributes) {
                String name = directory.getFileName().toString();
                if (directory.endsWith("src/main/resources")) {
                    found.add(directory);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                boolean hidden = name.startsWith(".") && !name.equals("..");
                return hidden || SKIPPED.contains(name) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }
        });
        return found;
    }

    private static List<Path> documents(final Path directory) {
        try (var files = Files.walk(directory)) {
            return files.filter(file -> DOCUMENTS.contains(extension(file))).toList();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static String extension(final Path file) {
        String name = file.getFileName().toString();
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}

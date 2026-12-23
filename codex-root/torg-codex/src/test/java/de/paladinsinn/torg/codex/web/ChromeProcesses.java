/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

/**
 * Stops the headless Chrome of a browser test and deletes its profile directory.
 *
 * <p>Chrome starts child processes (zygote, renderer, network service) that still write to the profile for a moment
 * after the main process ends. {@link Process#destroyForcibly()} stops only the main process, so a cleanup right after
 * it can meet files that disappear while it walks the profile. {@link #stop(Process)} therefore stops all descendants
 * and waits for them, and {@link #deleteProfile(Path)} treats a file that disappears during the walk as deleted.
 */
public final class ChromeProcesses {
    private static final long EXIT_TIMEOUT_SECONDS = 5;

    private ChromeProcesses() {
    }

    /**
     * Stops the process and all its descendants and waits up to five seconds for each. The descendants are taken
     * before the main process stops, because orphaned children are no descendants any more.
     *
     * @param process the Chrome process; {@code null} does nothing
     */
    public static void stop(final Process process) {
        if (process == null) {
            return;
        }
        List<ProcessHandle> processes = Stream.concat(process.descendants(), Stream.of(process.toHandle())).toList();
        processes.forEach(ProcessHandle::destroyForcibly);
        for (ProcessHandle handle : processes) {
            try {
                handle.onExit().get(EXIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (ExecutionException | TimeoutException ignored) {
                // Best effort: the profile is deleted anyway.
            }
        }
    }

    /**
     * Deletes the profile directory, best effort: a file or directory that cannot be deleted stays, and a file that
     * disappears during the walk is no error.
     *
     * @param profile the profile directory; {@code null} or a missing directory does nothing
     * @throws IOException if the walk fails for another reason than a missing file
     */
    public static void deleteProfile(final Path profile) throws IOException {
        if (profile == null || !Files.exists(profile)) {
            return;
        }
        Files.walkFileTree(profile, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(final Path file, final BasicFileAttributes attributes) {
                file.toFile().delete();
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(final Path file, final IOException failure) throws IOException {
                if (failure instanceof NoSuchFileException) {
                    return FileVisitResult.CONTINUE;
                }
                throw failure;
            }

            @Override
            public FileVisitResult postVisitDirectory(final Path directory, final IOException failure)
                    throws IOException {
                if (failure != null && !(failure instanceof NoSuchFileException)) {
                    throw failure;
                }
                directory.toFile().delete();
                return FileVisitResult.CONTINUE;
            }
        });
    }
}

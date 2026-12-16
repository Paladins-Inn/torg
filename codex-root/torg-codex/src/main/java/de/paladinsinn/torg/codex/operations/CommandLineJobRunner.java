/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.data.EditorialJobPersistence;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.annotation.Import;

import java.util.Arrays;
import java.util.Map;

/**
 * Separate composition root: no controllers, reader integrations, scheduled jobs or migrations.
 */
@Slf4j
public final class CommandLineJobRunner {
    private CommandLineJobRunner() {
    }

    @FunctionalInterface
    public interface Job {
        int execute(ApplicationArguments arguments);
    }

    @Import({EditorialAccountJobs.class, EditorialJobPersistence.class})
    static class JobConfiguration {
    }

    public static boolean requested(String[] args) {
        return Arrays.stream(args).anyMatch(a -> a.equals("--torg.codex.job") || a.startsWith("--torg.codex.job="));
    }

    public static SpringApplication application() {
        var application = new SpringApplication(JobConfiguration.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        return application;
    }

    public static int run(SpringApplication application, String... args) {
        String registeredName = "unknown";
        try {
            var arguments = new DefaultApplicationArguments(args);
            var names = arguments.getOptionValues("torg.codex.job");
            if (names == null || names.size() != 1) {
                throw new IllegalArgumentException();
            }
            try (var context = application.run(args)) {
                Map<String, Job> jobs = context.getBeansOfType(Job.class);
                var job = jobs.get(names.getFirst());
                if (job == null) {
                    throw new IllegalArgumentException();
                }
                registeredName = names.getFirst();
                int count = job.execute(arguments);
                log.atInfo().addKeyValue("job", registeredName).addKeyValue("count", count)
                        .addKeyValue("outcome", "success").log("Operational job completed");
                return 0;
            }
        } catch (RuntimeException ex) {
            // Invalid CLI input and exceptions may contain credentials or identifiers.
            log.atError().addKeyValue("job", registeredName).addKeyValue("count", 0)
                    .addKeyValue("outcome", "failure").log("Operational job failed");
            return 1;
        }
    }
}

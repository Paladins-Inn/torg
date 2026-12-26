/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.context.annotation.Bean;

import java.util.UUID;

/**
 * The operational jobs of the account lifecycle (ADR-064): they keep their names and act on the user profiles of
 * torg-security, whose ids are the former editor ids. {@code close} closes a profile and sets its purge time three
 * years later, {@code hold} and {@code release} set and release the retention hold, and {@code purge} deletes the
 * closed profiles whose purge time has come and that are not on hold.
 */
@RequiredArgsConstructor
class EditorialAccountJobs {
    private final AccountLifecycle accounts;

    @Bean("editorial-account-close")
    CommandLineJobRunner.Job close() {
        return args -> requireAccount(accounts.close(target(args)));
    }

    @Bean("editorial-account-hold")
    CommandLineJobRunner.Job hold() {
        return args -> requireAccount(accounts.setRetentionHold(target(args), true));
    }

    @Bean("editorial-account-release")
    CommandLineJobRunner.Job release() {
        return args -> requireAccount(accounts.setRetentionHold(target(args), false));
    }

    @Bean("editorial-account-purge")
    CommandLineJobRunner.Job purge() {
        return args -> {
            if (args.containsOption("torg.codex.job.account")) {
                throw new IllegalArgumentException();
            }
            return accounts.purge();
        };
    }

    private static UUID target(ApplicationArguments args) {
        var values = args.getOptionValues("torg.codex.job.account");
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException();
        }
        return UUID.fromString(values.getFirst());
    }

    private static int requireAccount(boolean found) {
        if (!found) {
            throw new IllegalArgumentException();
        }
        return 1;
    }
}

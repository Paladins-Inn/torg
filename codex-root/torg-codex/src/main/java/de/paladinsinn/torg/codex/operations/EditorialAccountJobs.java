/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.application.port.out.EditorialAccountLifecyclePort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.util.UUID;

@RequiredArgsConstructor
class EditorialAccountJobs {
    private final EditorialAccountLifecyclePort accounts;
    private final ObjectProvider<Clock> clocks;

    @Bean("editorial-account-close")
    CommandLineJobRunner.Job close() {
        return args -> requireAccount(accounts.close(target(args), clocks.getIfAvailable(Clock::systemUTC).instant()));
    }

    @Bean("editorial-account-hold")
    CommandLineJobRunner.Job hold() {
        return args -> requireAccount(accounts.setHold(target(args), true));
    }

    @Bean("editorial-account-release")
    CommandLineJobRunner.Job release() {
        return args -> requireAccount(accounts.setHold(target(args), false));
    }

    @Bean("editorial-account-purge")
    CommandLineJobRunner.Job purge() {
        return args -> {
            if (args.containsOption("torg.codex.job.account")) {
                throw new IllegalArgumentException();
            }
            return accounts.purge(clocks.getIfAvailable(Clock::systemUTC).instant());
        };
    }

    private static UUID target(ApplicationArguments args) {
        var values = args.getOptionValues("torg.codex.job.account");
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException();
        }
        return UUID.fromString(values.getFirst());
    }

    private static int requireAccount(int count) {
        if (count != 1) {
            throw new IllegalArgumentException();
        }
        return count;
    }
}

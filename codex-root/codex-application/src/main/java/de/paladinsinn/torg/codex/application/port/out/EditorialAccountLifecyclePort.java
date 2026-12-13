package de.paladinsinn.torg.codex.application.port.out;

import java.time.Instant;
import java.util.UUID;

/** Privileged operations used solely by the non-web operational entry point. */
public interface EditorialAccountLifecyclePort {
    int close(UUID account, Instant now);
    int setHold(UUID account, boolean held);
    int purge(Instant now);
}

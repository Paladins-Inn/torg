/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * The news ticker of Core Earth News (ADR-065, WCAG 2.2.2). Without this script the ticker is a static list. The script
 * starts the movement only if the visitor does not prefer reduced motion, shows the pause button, and stops and resumes
 * the movement with it; the button keeps its name and tells its state with aria-pressed. A change of the motion
 * preference stops the movement at once. The ticker is no live region; this script announces nothing.
 */
(() => {
    const ANIMATED = "cen-ticker-animated";
    const PAUSED = "cen-ticker-paused";

    function setUp(ticker, reduced) {
        const toggle = ticker.querySelector("[data-cen-ticker-toggle]");
        const seconds = Number.parseInt(ticker.dataset.cenTickerSeconds, 10);
        if (seconds > 0) {
            ticker.style.setProperty("--cen-ticker-duration", seconds + "s");
        }
        const apply = () => {
            ticker.classList.toggle(ANIMATED, !reduced.matches);
            toggle.hidden = reduced.matches;
        };
        toggle.addEventListener("click", () => {
            const paused = ticker.classList.toggle(PAUSED);
            toggle.setAttribute("aria-pressed", paused ? "true" : "false");
        });
        reduced.addEventListener("change", apply);
        apply();
    }

    document.addEventListener("DOMContentLoaded", () => {
        const reduced = window.matchMedia("(prefers-reduced-motion: reduce)");
        document.querySelectorAll("[data-cen-ticker]").forEach((ticker) => setUp(ticker, reduced));
    });
})();

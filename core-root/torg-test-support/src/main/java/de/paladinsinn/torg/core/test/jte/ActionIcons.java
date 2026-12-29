/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.jte;

import de.paladinsinn.torg.core.test.jte.JteTags.Tag;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Build-time check of the icons of the actions in the JTE sources of a module (ADR-020, item 8).
 *
 * <p>Every action, that is a button or a link with the class {@code btn}, needs an icon of Bootstrap
 * Icons among its content: an element {@code i} with the class {@code bi}, or with a class from an expression. An icon in a
 * condition counts. Every icon needs {@code aria-hidden="true"}; an icon that is an image of its own needs
 * {@code role="img"} and {@code aria-label} instead.</p>
 *
 * <p>These controls are no actions:</p>
 * <ul>
 *   <li>close buttons: the class {@code btn-close};</li>
 *   <li>tabs: {@code role="tab"}, the class {@code nav-link}, or {@code data-bs-toggle} with {@code tab} or
 *       {@code pill};</li>
 *   <li>page numbers: the class {@code page-link};</li>
 *   <li>controls that only show or hide a region: {@code aria-expanded}, or {@code data-bs-toggle} with
 *       {@code collapse}, {@code dropdown}, or {@code offcanvas} (a button that opens a modal is an action);</li>
 *   <li>choices of a value: {@code aria-pressed}, {@code aria-checked}, {@code aria-selected}, or
 *       {@code aria-current}.</li>
 * </ul>
 *
 * <p>The check reads the sources, so it does not see an icon that another template renders into the button, and it does
 * not see a link whose class {@code btn} comes from a variable. The first needs an {@link Exemption}.</p>
 */
public final class ActionIcons {
    private static final Set<String> CLASSES = Set.of("btn-close", "nav-link", "page-link");
    private static final Set<String> TOGGLES = Set.of("tab", "pill", "collapse", "dropdown", "offcanvas");
    private static final List<String> STATES = List.of("aria-expanded", "aria-pressed", "aria-checked", "aria-selected",
            "aria-current");
    private static final int SHOWN = 100;

    private ActionIcons() {
    }

    /**
     * An action that needs no icon although no rule says so.
     *
     * @param file     the path of the template below the checked directory, with {@code /}.
     * @param contains a text of the source of the action, from the start of its opening tag to its closing tag. The
     *                 exemption covers every action of the file with this text.
     * @param reason   why the action has no icon of its own.
     */
    public record Exemption(String file, String contains, String reason) {
        /**
         * Refuses an exemption without a text or a reason, because it would hide everything or nothing.
         */
        public Exemption {
            if (contains.isBlank() || reason.isBlank()) {
                throw new IllegalArgumentException("An exemption needs a text and a reason: " + file);
            }
        }
    }

    /**
     * @param sources    the directory of the JTE sources, for example {@code Path.of("src", "main", "jte")}.
     * @param exemptions the actions without an icon.
     * @return the problems as {@code <file>:<line>: <text>}, ordered by file and line; empty if there are none. An
     *         exemption that covers nothing is a problem too, and so is a directory without templates.
     */
    public static List<String> problems(final Path sources, final Exemption... exemptions) {
        List<String> problems = new ArrayList<>();
        Set<Exemption> used = new HashSet<>();
        List<Path> templates = templates(sources);
        if (templates.isEmpty()) {
            problems.add(sources + ": no templates found");
        }
        for (Path template : templates) {
            String file = sources.relativize(template).toString().replace('\\', '/');
            check(file, read(template), List.of(exemptions), used, problems);
        }
        for (Exemption exemption : exemptions) {
            if (!used.contains(exemption)) {
                problems.add(exemption.file() + ": the exemption covers no action without an icon: "
                        + exemption.contains());
            }
        }
        return problems;
    }

    private static void check(final String file, final String source, final List<Exemption> exemptions,
                              final Set<Exemption> used, final List<String> problems) {
        List<Tag> tags = JteTags.of(file, source);
        for (int i = 0; i < tags.size(); i++) {
            Tag tag = tags.get(i);
            if (isIcon(tag) && !isHiddenOrNamed(tag)) {
                problems.add(problem(file, source, tag, tag.end(), "icon without aria-hidden=\"true\""));
            }
            if (!isAction(tag)) {
                continue;
            }
            int last = closing(tags, i);
            if (tags.subList(i, last).stream().anyMatch(ActionIcons::isIcon)) {
                continue;
            }
            int end = last < tags.size() ? tags.get(last).end() : source.length();
            String element = source.substring(tag.start(), end);
            List<Exemption> matching = exemptions.stream()
                    .filter(exemption -> exemption.file().equals(file) && element.contains(exemption.contains())).toList();
            used.addAll(matching);
            if (matching.isEmpty()) {
                problems.add(problem(file, source, tag, end, "action without an icon"));
            }
        }
    }

    /** The index of the closing tag of an element; the number of the tags if it has none. */
    private static int closing(final List<Tag> tags, final int open) {
        int depth = 0;
        for (int i = open; i < tags.size(); i++) {
            Tag tag = tags.get(i);
            if (tag.name().equals(tags.get(open).name())) {
                depth += tag.closing() ? -1 : 1;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return tags.size();
    }

    private static boolean isAction(final Tag tag) {
        boolean action = !tag.closing() && ("button".equals(tag.name())
                || "a".equals(tag.name()) && tag.tokens("class").contains("btn"));
        return action && !"tab".equals(tag.attributes().get("role"))
                && tag.tokens("class").stream().noneMatch(CLASSES::contains)
                && tag.tokens("data-bs-toggle").stream().noneMatch(TOGGLES::contains)
                && STATES.stream().noneMatch(tag.attributes()::containsKey);
    }

    private static boolean isIcon(final Tag tag) {
        return !tag.closing() && "i".equals(tag.name()) && (tag.tokens("class").contains("bi")
                || tag.attributes().getOrDefault("class", "").contains("${"));
    }

    private static boolean isHiddenOrNamed(final Tag tag) {
        return "true".equals(tag.attributes().get("aria-hidden"))
                || "img".equals(tag.attributes().get("role")) && tag.attributes().containsKey("aria-label");
    }

    private static String problem(final String file, final String source, final Tag tag, final int end,
                                  final String text) {
        String element = source.substring(tag.start(), end).replaceAll("\\s+", " ");
        return file + ":" + JteTags.line(source, tag.start()) + ": " + text + ": "
                + (element.length() > SHOWN ? element.substring(0, SHOWN) + "…" : element);
    }

    private static List<Path> templates(final Path sources) {
        try (Stream<Path> files = Files.walk(sources)) {
            return files.filter(file -> file.toString().endsWith(".jte")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(final Path template) {
        try {
            return Files.readString(template);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

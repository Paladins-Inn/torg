/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.FactionImageChange;
import de.paladinsinn.torg.dcis.application.port.in.FactionImageCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.FormErrors;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.View;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * The image form of a faction (ADR-042, ADR-043): logo, favicon, and symbol image, each uploaded or given as https URL
 * of another website, with an alternative text and a preview. Only {@code ORGA} and {@code ADMIN} open and send it; the
 * use case checks the role again. The form sends per image the inputs {@code <kind>File}, {@code <kind>Url},
 * {@code <kind>Remove}, and {@code <kind>Alt}:
 *
 * <ul>
 *     <li>a checked {@code <kind>Remove} removes the image;</li>
 *     <li>else a file uploads it;</li>
 *     <li>else a URL whose form without user information, query, and fragment differs from the stored source URL
 *     imports it once;</li>
 *     <li>else the image stays and only its alternative text changes.</li>
 * </ul>
 *
 * <p>The symbol image also has a framing (inputs {@code symbolFraming*}); a logo and a favicon always show whole.</p>
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class FactionImagePagesController {
    private static final String IMAGES_PATH = "/images";
    private static final String VIEW = "dcis/pages/factionImages";

    private final FactionQuery query;
    private final FactionImageCommand command;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final FactionViewMapper factions;
    private final FactionImageViewMapper images;
    private final ImageFields imageFields;

    /**
     * @param id             the id of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the image form.
     */
    @GetMapping(FactionPagesController.BY_ID + IMAGES_PATH)
    public String form(@PathVariable final UUID id, final Authentication authentication,
                       final HttpServletRequest request, final Model model) {
        return form(requireById(id), authentication, request, model);
    }

    /**
     * @param slug           the slug of the faction.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param model          the model.
     * @return the image form.
     */
    @GetMapping(FactionPagesController.BY_SLUG + IMAGES_PATH)
    public String formBySlug(@PathVariable final String slug, final Authentication authentication,
                             final HttpServletRequest request, final Model model) {
        return form(requireBySlug(slug), authentication, request, model);
    }

    /**
     * @param id             the id of the faction.
     * @param params         the text inputs of the form.
     * @param logoFile       the uploaded logo, if any.
     * @param faviconFile    the uploaded favicon, if any.
     * @param symbolFile     the uploaded symbol image, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the faction, or the form with the errors.
     */
    @PostMapping(FactionPagesController.BY_ID + IMAGES_PATH)
    public String save(@PathVariable final UUID id, @RequestParam final Map<String, String> params,
                       @RequestParam(required = false) final MultipartFile logoFile,
                       @RequestParam(required = false) final MultipartFile faviconFile,
                       @RequestParam(required = false) final MultipartFile symbolFile,
                       final Authentication authentication, final HttpServletRequest request,
                       final HttpServletResponse response, final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Faction stored = requireById(id);
        return submit(stored, params, caller, request, response, model, changes -> command.changeImages(id, changes,
                params.get("historyEntry"), caller), logoFile, faviconFile, symbolFile);
    }

    /**
     * @param slug           the slug of the faction.
     * @param params         the text inputs of the form.
     * @param logoFile       the uploaded logo, if any.
     * @param faviconFile    the uploaded favicon, if any.
     * @param symbolFile     the uploaded symbol image, if any.
     * @param authentication the signed in user.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return a redirect to the faction, or the form with the errors.
     */
    @PostMapping(FactionPagesController.BY_SLUG + IMAGES_PATH)
    public String saveBySlug(@PathVariable final String slug, @RequestParam final Map<String, String> params,
                             @RequestParam(required = false) final MultipartFile logoFile,
                             @RequestParam(required = false) final MultipartFile faviconFile,
                             @RequestParam(required = false) final MultipartFile symbolFile,
                             final Authentication authentication, final HttpServletRequest request,
                             final HttpServletResponse response, final Model model) {
        OperativeCaller caller = callers.from(authentication);
        Faction stored = requireBySlug(slug);
        return submit(stored, params, caller, request, response, model, changes -> command.changeImagesBySlug(slug,
                changes, params.get("historyEntry"), caller), logoFile, faviconFile, symbolFile);
    }

    private String form(final Faction faction, final Authentication authentication, final HttpServletRequest request,
                        final Model model) {
        OperativeCaller caller = callers.from(authentication);
        if (!caller.isPrivileged()) {
            throw new OperativeAccessDeniedException(caller.logId(), faction.getId());
        }
        model.addAttribute("view", images.form(frame(request, caller), faction, Map.of(), null, null,
                factions.name(faction)));
        return VIEW;
    }

    private String submit(final Faction stored, final Map<String, String> params, final OperativeCaller caller,
                          final HttpServletRequest request, final HttpServletResponse response, final Model model,
                          final Function<List<FactionImageChange>, Faction> save,
                          final MultipartFile... files) {
        InvalidFactionException invalid;
        try {
            Faction saved = save.apply(changes(stored, params, files));
            frameSymbol(stored.getSymbol(), saved.getSymbol(), files[FactionImageKind.SYMBOL.ordinal()], caller);
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + FactionPagesController.LIST_PATH + "/" + saved.getSlug();
        } catch (InvalidFactionException e) {
            invalid = e;
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        Map<String, String> submitted = new LinkedHashMap<>();
        for (FactionImageKind kind : FactionImageKind.values()) {
            submitted.put(kind.getSlug() + "Url", params.get(kind.getSlug() + "Url"));
            submitted.put(kind.getSlug() + "Alt", params.get(kind.getSlug() + "Alt"));
        }
        model.addAttribute("view", images.form(frame(request, caller), stored, submitted,
                params.get("historyEntry"), invalid, factions.name(stored)));
        model.addAttribute(FormErrors.ATTRIBUTE, images.fieldErrors(invalid));
        return VIEW;
    }

    /**
     * Stores the framing of the symbol image, the only faction image that a page cuts (ADR-042): of an upload or of the
     * unchanged image, which the form previews. An image imported from another website starts without framing.
     */
    private void frameSymbol(final FactionImage before, final FactionImage after, final MultipartFile file,
                             final OperativeCaller caller) {
        if (after == null) {
            return;
        }
        boolean uploaded = file != null && !file.isEmpty();
        if (uploaded || before != null && before.imageId().equals(after.imageId())) {
            imageFields.frame(FactionImageKind.SYMBOL.getSlug(), after.imageId(), uploaded, caller);
        }
    }

    /** Reads the changes from the inputs; the order of the files is the order of the kinds. */
    static List<FactionImageChange> changes(final Faction stored, final Map<String, String> params,
                                            final MultipartFile... files) {
        List<FactionImageChange> changes = new ArrayList<>();
        List<Violation> unreadable = new ArrayList<>();
        FactionImageKind[] kinds = FactionImageKind.values();
        for (int i = 0; i < kinds.length; i++) {
            FactionImageKind kind = kinds[i];
            String slug = kind.getSlug();
            String alt = params.get(slug + "Alt");
            String url = PageSupport.blankToNull(params.get(slug + "Url"));
            MultipartFile file = i < files.length ? files[i] : null;
            FactionImage before = stored.image(kind);
            if ("true".equals(params.get(slug + "Remove"))) {
                changes.add(FactionImageChange.remove(kind));
            } else if (file != null && !file.isEmpty()) {
                try {
                    changes.add(FactionImageChange.upload(kind, file.getBytes(), alt));
                } catch (IOException e) {
                    log.info("Faction image upload unreadable. kind={}, reason={}", kind, e.getMessage());
                    unreadable.add(Violation.of(slug, Violation.IMAGE_INVALID));
                }
            } else if (url != null
                    && !Objects.equals(FactionImagePolicy.sourceOf(url), before == null ? null : before.sourceUrl())) {
                // The stored source has no user information, query, or fragment: compare in that form.
                changes.add(FactionImageChange.importFrom(kind, url, alt));
            } else {
                changes.add(FactionImageChange.keep(kind, alt));
            }
        }
        if (!unreadable.isEmpty()) {
            throw InvalidFactionException.of(unreadable);
        }
        return changes;
    }

    private Frame frame(final HttpServletRequest request, final OperativeCaller caller) {
        return views.frame(request, caller, selection.current(request));
    }

    private Faction requireById(final UUID id) {
        return query.findById(id).orElseThrow(() -> new FactionNotFoundException(id));
    }

    private Faction requireBySlug(final String slug) {
        return query.findBySlug(slug).orElseThrow(() -> new FactionNotFoundException(slug));
    }
}

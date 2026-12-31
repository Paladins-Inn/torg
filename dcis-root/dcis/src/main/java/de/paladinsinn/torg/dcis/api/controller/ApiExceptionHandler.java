/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.CampaignNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidCampaignException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDecisionPointException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentDeclarationChangedException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryEntryNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.LongTextChangedException;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativePseudonymizedException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

/**
 * Reports the errors of the DCIS API as RFC 9457 problem details ({@code application/problem+json}, ADR-006). Titles,
 * details and violation messages are translated into the language of the request; the codes are stable.
 */
@Slf4j
@RestControllerAdvice(assignableTypes = {OperativeApiController.class, OperativeHistoryApiController.class,
        OperativeHistoryChangesApiController.class,
        CatalogReferenceApiController.class, FactionApiController.class,
        // The faction images (ADR-042).
        FactionImageApiController.class,
        // The activities of the user profiles (ADR-056); torg-security answers for the profiles themselves (ADR-064).
        UserProfileActivitiesApiController.class,
        // The blacklist and the commander factions of the user profiles (ADR-056, ADR-064).
        UserProfileExtensionsApiController.class,
        // The mission resource.
        MissionApiController.class,
        // The arbitration resource (ADR-060).
        ArbitrationApiController.class,
        // The handler blocks of the briefings (ADR-056).
        BriefingHandlerBlockApiController.class,
        // The decision points of the campaign and the XP accounts of the factions (ADR-062).
        CampaignApiController.class, DecisionPointApiController.class, FactionXpApiController.class,
        // The consent to the naming of an operative in Core Earth News and its evidences (ADR-041).
        NewsConsentApiController.class, NewsConsentEvidenceApiController.class})
@RequiredArgsConstructor
public class ApiExceptionHandler {
    private final MessageLocalizer t;

    /**
     * @param exception the violated policies.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidOperativeException.class)
    public ResponseEntity<ProblemDetail> invalid(final InvalidOperativeException exception) {
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid"),
                exception.violationCodes()));
    }

    /**
     * The rules of a faction, the slug among them, are checked like the syntax of the request (ADR-043).
     *
     * @param exception the violated rules of a faction.
     * @return 400 with the localized violations.
     */
    @ExceptionHandler(InvalidFactionException.class)
    public ResponseEntity<ProblemDetail> invalidFaction(final InvalidFactionException exception) {
        log.debug("API faction invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.BAD_REQUEST, "invalid-faction"),
                exception.violationCodes()));
    }

    /**
     * @param exception the slug of another faction, deleted ones included.
     * @return 409.
     */
    @ExceptionHandler(FactionSlugTakenException.class)
    public ResponseEntity<ProblemDetail> slugTaken(final FactionSlugTakenException exception) {
        log.info("API faction slug taken. slug={}", exception.getSlug());
        return respond(problem(HttpStatus.CONFLICT, "faction-slug-taken"));
    }

    /**
     * @param exception the faction with active operatives.
     * @return 409.
     */
    @ExceptionHandler(FactionInUseException.class)
    public ResponseEntity<ProblemDetail> factionInUse(final FactionInUseException exception) {
        log.info("API faction in use. slug={}, operatives={}", exception.getSlug(), exception.getOperatives());
        return respond(problem(HttpStatus.CONFLICT, "faction-in-use"));
    }

    /**
     * @param exception the denied access.
     * @return 403.
     */
    @ExceptionHandler(OperativeAccessDeniedException.class)
    public ResponseEntity<ProblemDetail> forbidden(final OperativeAccessDeniedException exception) {
        log.info("API access denied. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.FORBIDDEN, "forbidden"));
    }

    /**
     * @param exception the pseudonymized, retired operative, which must be reactivated first (ADR-041).
     * @return 409.
     */
    @ExceptionHandler(OperativePseudonymizedException.class)
    public ResponseEntity<ProblemDetail> pseudonymized(final OperativePseudonymizedException exception) {
        log.info("API operative pseudonymized. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.CONFLICT, "operative-pseudonymized"));
    }

    /**
     * The user confirmed another version of the declaration than the present one (ADR-041).
     *
     * @param exception names the present version.
     * @return 409 with the present version.
     */
    @ExceptionHandler(NewsConsentDeclarationChangedException.class)
    public ResponseEntity<ProblemDetail> declarationChanged(final NewsConsentDeclarationChangedException exception) {
        ProblemDetail problem = problem(HttpStatus.CONFLICT, "news-consent-declaration-changed");
        problem.setProperty("presentVersion", exception.getPresentVersion());
        return respond(problem);
    }

    /**
     * @param exception the unknown evidence of a consent.
     * @return 404.
     */
    @ExceptionHandler(NewsConsentEvidenceNotFoundException.class)
    public ResponseEntity<ProblemDetail> evidenceNotFound(final NewsConsentEvidenceNotFoundException exception) {
        log.debug("API evidence not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "news-consent-evidence-not-found"));
    }

    /**
     * @param exception the history entry without changes that the caller may read.
     * @return 404.
     */
    @ExceptionHandler(HistoryEntryNotFoundException.class)
    public ResponseEntity<ProblemDetail> historyEntryNotFound(final HistoryEntryNotFoundException exception) {
        log.debug("API history entry not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "history-entry-not-found"));
    }

    /**
     * @param exception the unknown operative or faction; a deleted faction looks the same.
     * @return 404.
     */
    @ExceptionHandler({OperativeNotFoundException.class, UnknownFactionException.class,
            FactionNotFoundException.class})
    public ResponseEntity<ProblemDetail> notFound(final RuntimeException exception) {
        log.debug("API resource not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "not-found"));
    }

    /**
     * @param exception malformed input: unreadable body, wrong parameter type or illegal paging.
     * @return 400.
     */
    @ExceptionHandler({IllegalArgumentException.class, TypeMismatchException.class,
            HttpMessageNotReadableException.class})
    public ResponseEntity<ProblemDetail> badRequest(final Exception exception) {
        log.debug("API request malformed. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.BAD_REQUEST, "bad-request"));
    }

    /**
     * The action was rolled back, because its legal history entry cannot be written (ADR-053). The caller may try it again.
     *
     * @param exception names the data object by its id.
     * @return 503.
     */
    @ExceptionHandler(LegalEntryNotWrittenException.class)
    public ResponseEntity<ProblemDetail> legalEntryNotWritten(final LegalEntryNotWrittenException exception) {
        log.warn("API action rolled back: no legal history entry. type={}, id={}, error={}",
                exception.getOwnerType(), exception.getOwnerId(), exception.getCause().getClass().getName());
        return respond(problem(HttpStatus.SERVICE_UNAVAILABLE, "legal-entry-not-written"));
    }

    // --- User profiles (ADR-056) -------------------------------------------------------------------------------------

    /**
     * The rules of the blacklist and of the commander factions are rules of the content, not of the syntax.
     *
     * @param exception the violated rules of a user profile.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidUserProfileException.class)
    public ResponseEntity<ProblemDetail> invalidUserProfile(final InvalidUserProfileException exception) {
        log.debug("API user profile invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-user-profile"),
                exception.violationCodes()));
    }

    /**
     * @param exception the unknown user profile, or the missing own profile of the caller.
     * @return 404.
     */
    @ExceptionHandler(UserProfileNotFoundException.class)
    public ResponseEntity<ProblemDetail> userProfileNotFound(final UserProfileNotFoundException exception) {
        log.debug("API user profile not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "user-profile-not-found"));
    }

    /**
     * @param exception a rating that would publish another long text than the caller read.
     * @return 409 that asks to read the new text.
     */
    @ExceptionHandler(LongTextChangedException.class)
    public ResponseEntity<ProblemDetail> longTextChanged(final LongTextChangedException exception) {
        log.info("API long text changed before the rating. decisionPoint={}", exception.getId());
        return respond(problem(HttpStatus.CONFLICT, "long-text-changed"));
    }

    /**
     * @param exception a change of a state that the caller did not see, or two saves at the same moment.
     * @return 409.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public ResponseEntity<ProblemDetail> concurrentChange(final ConcurrentChangeException exception) {
        log.info("API concurrent change. type={}, id={}", exception.getType(), exception.getId());
        return respond(problem(HttpStatus.CONFLICT, "concurrent-change"));
    }

    // --- End of the user profiles ----------------------------------------------------------------------------------

    // --- Missions ----------------------------------------------------------------------------------------------------

    /**
     * @param exception the violated rules of a mission, an unknown faction among them.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidMissionException.class)
    public ResponseEntity<ProblemDetail> invalidMission(final InvalidMissionException exception) {
        log.debug("API mission invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-mission"),
                exception.violationCodes()));
    }

    /**
     * @param exception the unknown mission, a mission of another faction, or a mission the caller may not see.
     * @return 404.
     */
    @ExceptionHandler(MissionNotFoundException.class)
    public ResponseEntity<ProblemDetail> missionNotFound(final MissionNotFoundException exception) {
        log.debug("API mission not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "mission-not-found"));
    }

    // --- End of the missions -----------------------------------------------------------------------------------------

    // --- Briefings (ADR-056) -------------------------------------------------------------------------------------------

    /**
     * @param exception the violated rules of a change of a briefing, for example an unknown handler to block.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidBriefingException.class)
    public ResponseEntity<ProblemDetail> invalidBriefing(final InvalidBriefingException exception) {
        log.debug("API briefing invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-briefing"),
                exception.violationCodes()));
    }

    /**
     * @param exception the unknown briefing, a briefing of another faction, or a briefing the caller may not see.
     * @return 404.
     */
    @ExceptionHandler(BriefingNotFoundException.class)
    public ResponseEntity<ProblemDetail> briefingNotFound(final BriefingNotFoundException exception) {
        log.debug("API briefing not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "briefing-not-found"));
    }

    // --- End of the briefings ----------------------------------------------------------------------------------------

    // --- Arbitrations (ADR-060) ----------------------------------------------------------------------------------------

    /**
     * @param exception the violated rules of an arbitration.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidArbitrationException.class)
    public ResponseEntity<ProblemDetail> invalidArbitration(final InvalidArbitrationException exception) {
        log.debug("API arbitration invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-arbitration"),
                exception.violationCodes()));
    }

    /**
     * @param exception the unknown arbitration, or one the caller may not see.
     * @return 404.
     */
    @ExceptionHandler(ArbitrationNotFoundException.class)
    public ResponseEntity<ProblemDetail> arbitrationNotFound(final ArbitrationNotFoundException exception) {
        log.debug("API arbitration not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "arbitration-not-found"));
    }

    /**
     * @param exception the subject that does not exist, or that the caller may not challenge.
     * @return 404.
     */
    @ExceptionHandler(ArbitrationSubjectNotFoundException.class)
    public ResponseEntity<ProblemDetail> arbitrationSubjectNotFound(
            final ArbitrationSubjectNotFoundException exception) {
        log.debug("API arbitration subject not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "arbitration-subject-not-found"));
    }

    /**
     * The answer names no detail: it never tells who is barred from the arbitration and why.
     *
     * @param exception the judge who is barred from the arbitration.
     * @return 409.
     */
    @ExceptionHandler(ArbitrationJudgeConflictException.class)
    public ResponseEntity<ProblemDetail> arbitrationJudgeConflict(final ArbitrationJudgeConflictException exception) {
        log.info("API arbitration judge conflict. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.CONFLICT, "arbitration-judge-conflict"));
    }

    // --- End of the arbitrations -------------------------------------------------------------------------------------

    // --- Decision points (ADR-062) -------------------------------------------------------------------------------------

    /**
     * @param exception the violated rules of a decision point, of its rating, or of a change of an XP balance.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidDecisionPointException.class)
    public ResponseEntity<ProblemDetail> invalidDecisionPoint(final InvalidDecisionPointException exception) {
        log.debug("API decision point invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-decision-point"),
                exception.violationCodes()));
    }

    /**
     * @param exception the unknown decision point, a deleted one, or an unrated one the caller may not see.
     * @return 404.
     */
    @ExceptionHandler(DecisionPointNotFoundException.class)
    public ResponseEntity<ProblemDetail> decisionPointNotFound(final DecisionPointNotFoundException exception) {
        log.debug("API decision point not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "decision-point-not-found"));
    }

    /**
     * @param exception the violated rules of the campaign.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidCampaignException.class)
    public ResponseEntity<ProblemDetail> invalidCampaign(final InvalidCampaignException exception) {
        log.debug("API campaign invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-campaign"),
                exception.violationCodes()));
    }

    /**
     * @param exception the missing campaign.
     * @return 404.
     */
    @ExceptionHandler(CampaignNotFoundException.class)
    public ResponseEntity<ProblemDetail> campaignNotFound(final CampaignNotFoundException exception) {
        log.debug("API campaign not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "campaign-not-found"));
    }

    // --- End of the decision points --------------------------------------------------------------------------------

    private ProblemDetail withViolations(final ProblemDetail problem, final List<Violation> codes) {
        List<Map<String, Object>> violations = codes.stream()
                .<Map<String, Object>>map(violation -> Map.of(
                        "field", violation.field(),
                        "code", violation.code(),
                        "message", ViolationMessages.message(violation, t)))
                .toList();
        problem.setProperty("violations", violations);
        return problem;
    }

    private ProblemDetail problem(final HttpStatus status, final String kind) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, t.text("api.problem." + kind + ".detail"));
        problem.setTitle(t.text("api.problem." + kind + ".title"));
        return problem;
    }

    private static ResponseEntity<ProblemDetail> respond(final ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}

Feature: Editing a briefing
  As the commander of a briefing, orga, judge, or admin
  I want to edit a briefing
  So that participants receive current mission information

  Scenario: Editing a briefing successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user saves valid changes to the briefing
    Then the changes are saved
    And the briefing retains exactly one existing faction assigned to its mission
    And any changed schedule is reflected in the briefing calendar

  Scenario: Editing a briefing without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user opens or submits the edit form of the briefing
    Then access is denied and the briefing remains unchanged

  Scenario: Saving a briefing changed by another user
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the saved briefing has changed since the user opened it
    When the user saves their changes
    Then the user receives the error page "Conflict", which asks the user to open the page again
    And the changes of the user are not saved

  Scenario: Editing a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the briefing remains unchanged

  Scenario: Register an operative for a briefing as handler of that operative
    Given a user is logged in
    And the user is the handler of an operative that is not retired
    And the user may see the briefing
    And the operative has no registration for the briefing
    And the briefing has an open place
    When the user registers that operative for the briefing
    Then the operative is tentatively registered for the briefing
    And the user sees the commander of the briefing

  Scenario: Register an operative for a briefing as commander of the briefing
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the operative is not retired and has no registration for the briefing
    And the briefing has an open place
    When the user registers the operative for the briefing
    Then the operative is tentatively registered for the briefing

  @planned
  Scenario: Approve registration as handler of an operative
    Given a user is logged in
    And the user is the handler of an operative that is tentatively registered for a briefing
    And the commander of the briefing registered the operative for the briefing
    And the operative and briefing belong to the same faction
    And all session participants have active user profiles
    And no participant's user profile blacklist contains another session participant
    And no pair of session participants appears in the arbitration-blocklist
    And the handler is not blocked from the briefing
    When the user approves the registration
    Then the operative is registered for the briefing
    And the commander of the mission is notified of that approval

  Scenario: Approve registration as commander of the briefing
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And an operative is tentatively registered for the briefing
    And the operative and briefing belong to the same faction
    And the briefing has an open place
    When the user confirms the registration
    Then the operative is a confirmed participant of the briefing

  @planned
  Scenario: Deny registration as handler of an operative
    Given a user is logged in
    And the user is the handler of an operative that is tentatively registered for a briefing
    And the commander of the briefing registered the operative for the briefing
    When the user denies the registration
    Then the operative is not registered for the briefing
    And the commander of the mission is notified of that denial

  Scenario: Deny registration as commander of the briefing
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And an operative is registered for the briefing
    When the user declines the registration
    Then the registration has the status declined
    And the handler can neither register the operative again nor remove the declined registration
    And only the commander or an orga, judge, or admin can register the operative again

  Scenario: Remove registration of an operative as commander of the briefing
    Given a user is logged in
    And the user is the commander of the briefing
    And an operative is registered for the briefing
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the handler may register the operative again

  Scenario: Remove registration of an operative as handler of that operative
    Given a user is logged in
    And the user is the handler of an operative whose registration for the briefing is not declined
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the user no longer sees the commander, unless another operative of the user is registered

  Scenario: Remove registration of an operative as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    And an operative is registered for the briefing
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the handler may register the operative again

  @planned
  Scenario: Block handlers from a briefing as commander
    Given a user is logged in
    And the user is the commander of the mission
    When the user blocks handlers from a briefing
    Then those handlers are blocked from registering any operatives for that briefing

  @planned
  Scenario: Unblock handlers from a briefing as commander
    Given a user is logged in
    And the user is the commander of the mission
    When the user unblocks handlers from a briefing
    Then those handlers are no longer blocked by that briefing from registering their operatives
    And user profile blacklists and the arbitration-blocklist remain unchanged

  @planned
  Scenario: Registration fails when either user profile blacklists the other user
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler's user profile blacklists the commander or the commander's user profile blacklists the handler
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  @planned
  Scenario: Registration fails when another handler blacklists the new participant
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And another handler already participates in the gaming session
    And either handler's user profile blacklist contains the other handler
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  @planned
  Scenario: Registration fails when a user pair is on the arbitration-blocklist
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler and another session participant are a pair on the arbitration-blocklist
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  @planned
  Scenario: Approval fails when a restriction was added after tentative registration
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the operative is tentatively registered for the briefing
    And a user profile blacklist or the arbitration-blocklist now blocks a pair of session participants
    When the user approves the registration
    Then the user receives an error message explaining that registration is blocked
    And the operative's registration is not confirmed

  @planned
  Scenario: Scheduling a gaming session with compatible participants
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And all session participants have active user profiles
    And no user's blacklist contains another session participant
    And no pair of session participants appears in the arbitration-blocklist
    And no participating handler is blocked from the briefing
    And every operative matches the briefing's faction or has explicit commander approval of its mismatch note
    When the user saves the gaming session's schedule for the briefing
    Then the schedule is saved

  @planned
  Scenario: Scheduling fails when participants are restricted from sharing a session
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And a user profile blacklist or the arbitration-blocklist blocks a pair of session participants
    When the user saves the gaming session's schedule for the briefing
    Then the user receives an error message explaining that the participants cannot share the session
    And the saved schedule remains unchanged

  @planned
  Scenario: Registration fails when the handler is blocked from the briefing
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler is blocked from registering operatives for the briefing
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  Scenario Outline: Reviewing a registration from another faction
    Given a user is logged in as the <reviewer> of the briefing registration
    And the operative and briefing belong to different factions
    And the operative has a tentative registration
    And all other registration checks pass
    When the user acknowledges the note that names both factions
    And the user confirms the registration
    Then the registration has the state <state>
    And only the commander of the briefing can confirm an operative of another faction

    Examples:
      | reviewer                                                | state     |
      | handler                                                 | tentative |
      | orga, judge, or admin who does not command the briefing | tentative |
      | commander                                               | confirmed |

  Scenario Outline: Editing a briefing with an invalid faction selection
    Given a user is logged in as the commander of the briefing
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    When the user saves the briefing with <selection>
    Then the user receives a faction-validation error and the briefing remains unchanged

    Examples:
      | selection                           |
      | no faction                          |
      | more than one faction               |
      | a faction that does not exist       |
      | an existing faction not in the list |

  Scenario: Confirming a registration with an unapproved faction mismatch
    Given a user is logged in as the commander of the briefing
    And an operative from another faction has a tentative briefing registration
    When the user confirms the registration without acknowledging the faction mismatch
    Then the user receives the violation that the commander must approve explicitly
    And the registration stays tentative

  Scenario: Moving a briefing after the end of its mission
    Given a user is logged in
    And the user commands the briefing
    When the user changes the date of the briefing to a date at which its mission has ended
    Then the user receives a validation error that the mission has ended and the briefing remains unchanged

  Scenario: Changing the places of a briefing
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user changes the number of operatives sought and the number of reserved places to valid values
    Then the changes are saved
    And the open places are the operatives sought, minus the reserved places, minus the confirmed participants

  Scenario: Changing the places of a briefing to invalid values
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user saves 0 or more than 99 operatives sought, or more reserved places than operatives sought
    Then the user receives a validation error at the invalid field and the briefing remains unchanged

  Scenario: Changing the faction of a briefing
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And an operative of faction alpha is a confirmed participant of the briefing
    When the user changes the faction of the briefing to bravo, another faction of the mission
    Then the changes are saved
    And the registration of that operative is tentative again
    And only the commander of the briefing can confirm it again

  @planned
  Scenario: Notifying the commander and the handler of registration changes
    Given a user is logged in
    When the user registers, confirms, declines, or removes the registration of an operative for a briefing
    Then the commander of the briefing is notified when the handler made the change
    And the handler of the operative is notified when the commander or an orga, judge, or admin made the change

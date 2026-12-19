Feature: Editing a briefing
  As a mission commander, orga, judge, or admin
  I want to edit a briefing
  So that participants receive current mission information

  Scenario: Editing a briefing successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user saves valid changes to the briefing
    Then the changes are saved
    And any changed schedule is reflected in the briefing calendar

  Scenario: Editing a briefing without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to edit the briefing
    Then access is denied and the briefing remains unchanged

  Scenario: Saving a briefing changed by another user
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the saved briefing has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the briefing remains unchanged

  Scenario: Register an operative for a briefing as handler of that operative
    Given a user is logged in
    And the user is the handler of an operative
    And the handler is not blocked from registering operatives for this briefing
    And the commander and all handlers have active user profiles
    And neither user's user profile blacklist contains the other user
    And no pair of session participants appears in the arbitration-blocklist
    And no participant's user profile blacklist contains another session participant
    When the user registers that operative for a briefing
    Then the operative is tentatively registered for the briefing
    And the commander of the mission is notified of that registration
    
  Scenario: Register an operative for a briefing as 
  commander of the mission
    Given a user is logged in
    And the user is the commander of the mission
    And the handler of the operative is not blocked from registering operatives for this briefing
    And the commander and all handlers have active user profiles
    And neither user's user profile blacklist contains the other user
    And no pair of session participants appears in the arbitration-blocklist
    And no participant's user profile blacklist contains another session participant
    When the user registers an operative for a briefing
    Then the operative is tentatively registered for the briefing
    And the handler of the operative is notified of that registration
    
  Scenario: Approve registration as handler of an operative
    Given a user is logged in
    And the user is the handler of an operative that is tentatively registered for a briefing
    And all session participants have active user profiles
    And no participant's user profile blacklist contains another session participant
    And no pair of session participants appears in the arbitration-blocklist
    And the handler is not blocked from the briefing
    When the user approves the registration
    Then the operative is registered for the briefing
    And the commander of the mission is notified of that approval
    
  Scenario: Approve registration as commander of the mission
    Given a user is logged in
    And the user is the commander of the mission
    And an operative is tentatively registered for a briefing
    And all session participants have active user profiles
    And no participant's user profile blacklist contains another session participant
    And no pair of session participants appears in the arbitration-blocklist
    And the handler of the operative is not blocked from the briefing
    When the user approves the registration
    Then the operative is registered for the briefing
    And the handler of the operative is notified of that approval
    
  Scenario: Deny registration as handler of an operative
    Given a user is logged in
    And the user is the handler of an operative that is tentatively registered for a briefing
    When the user denies the registration
    Then the operative is not registered for the briefing
    And the commander of the mission is notified of that denial
    
  Scenario: Deny registration as commander of the mission
    Given a user is logged in
    And the user is the commander of the mission
    And an operative is tentatively registered for a briefing
    When the user denies the registration
    Then the operative is not registered for the briefing
    And the handler of the operative is notified of that denial
    And the handler is blocked from registering any operatives for that briefing
    
  Scenario: Remove registration of an operative as commander of a mission
    Given a user is logged in
    And the user is the commander of the mission
    And an operative is registered for a briefing
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the handler of the operative is notified of that removal
    And the handler is blocked from registering any operatives for that briefing
    
  Scenario: Remove registration of an operative as handler of that operative
    Given a user is logged in
    And the user is the handler of an operative that is registered for a briefing
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the commander of the mission is notified of that removal
    
  Scenario: Remove registration of an operative as judge or admin
    Given a user is logged in
    And the user is a judge or admin
    And an operative is registered for a briefing
    When the user removes the registration of that operative
    Then the operative is no longer registered for the briefing
    And the handler of the operative are notified of that removal
    And the commander of the mission is notified of that removal
    And the handler is blocked from registering any operatives for that briefing
    
  Scenario: Block handlers from a briefing as commander
    Given a user is logged in
    And the user is the commander of the mission
    When the user blocks handlers from a briefing
    Then those handlers are blocked from registering any operatives for that briefing
    
  Scenario: Unblock handlers from a briefing as commander
    Given a user is logged in
    And the user is the commander of the mission
    When the user unblocks handlers from a briefing
    Then those handlers are no longer blocked by that briefing from registering their operatives
    And user profile blacklists and the arbitration-blocklist remain unchanged

  Scenario: Registration fails when either user profile blacklists the other user
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler's user profile blacklists the commander or the commander's user profile blacklists the handler
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  Scenario: Registration fails when another handler blacklists the new participant
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And another handler already participates in the gaming session
    And either handler's user profile blacklist contains the other handler
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  Scenario: Registration fails when a user pair is on the arbitration-blocklist
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler and another session participant are a pair on the arbitration-blocklist
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created

  Scenario: Approval fails when a restriction was added after tentative registration
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the operative is tentatively registered for the briefing
    And a user profile blacklist or the arbitration-blocklist now blocks a pair of session participants
    When the user approves the registration
    Then the user receives an error message explaining that registration is blocked
    And the operative's registration is not confirmed

  Scenario: Scheduling a gaming session with compatible participants
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And all session participants have active user profiles
    And no user's blacklist contains another session participant
    And no pair of session participants appears in the arbitration-blocklist
    And no participating handler is blocked from the briefing
    When the user saves the gaming session's schedule for the briefing
    Then the schedule is saved

  Scenario: Scheduling fails when participants are restricted from sharing a session
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And a user profile blacklist or the arbitration-blocklist blocks a pair of session participants
    When the user saves the gaming session's schedule for the briefing
    Then the user receives an error message explaining that the participants cannot share the session
    And the saved schedule remains unchanged

  Scenario: Registration fails when the handler is blocked from the briefing
    Given a user is logged in
    And the user is the handler of the operative or the commander of the mission
    And the handler is blocked from registering operatives for the briefing
    When the user attempts to register the operative for the briefing
    Then the user receives an error message explaining that registration is blocked
    And no tentative registration is created
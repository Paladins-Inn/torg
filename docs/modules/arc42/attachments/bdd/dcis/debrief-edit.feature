Feature: Editing a debrief
  As a mission commander, orga, judge, or admin
  I want to edit a debrief
  So that the recorded mission outcome is accurate

  Scenario: Editing a debrief successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user saves valid changes to the debrief
    Then the changes are saved

  Scenario: Editing a debrief without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to edit the debrief
    Then access is denied and the debrief remains unchanged

  Scenario: Saving a debrief changed by another user
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the saved debrief has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the debrief remains unchanged

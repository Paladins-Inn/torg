Feature: Deleting a debrief
  As a mission commander, orga, judge, or admin
  I want to delete a debrief
  So that it is no longer active

  Scenario: Deleting a debrief successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user deletes the debrief
    Then the debrief is marked as deleted and excluded from the active debrief list
    And the related mission remains unchanged

  Scenario: Deleting a debrief without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to delete the debrief
    Then access is denied and the debrief remains unchanged

  Scenario: Deleting a debrief that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a debrief that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user deletes the debrief and the operation fails
    Then the user receives an error message and the debrief remains unchanged

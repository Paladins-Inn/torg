Feature: Deleting a debrief
  As the commander of a briefing, orga, judge, or admin
  I want to delete a debrief
  So that it is no longer active

  Scenario: Deleting a debrief successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user deletes the debrief
    Then the debrief is marked as deleted and excluded from the active debrief list
    And the related briefing and mission remain unchanged

  Scenario: Deleting a debrief without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user attempts to delete the debrief
    Then access is denied and the debrief remains unchanged

  Scenario: Deleting a debrief that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a debrief that does not exist
    Then nothing changes
    And the user is led to the home page with the notification that the page does not exist

  Scenario: Deleting a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user deletes the debrief and the operation fails
    Then the user receives an error message and the debrief remains unchanged

  Scenario: Leaving a deleted debrief as the commander
    Given a user is logged in
    And the user is the commander of the briefing
    When the user deletes the debrief
    Then the user is led to the list of debriefs
    And the browser does not open the deleted debrief

  Scenario: Staying on a deleted debrief as a manager
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes the debrief
    Then the user is led to the deleted debrief, which offers the restore

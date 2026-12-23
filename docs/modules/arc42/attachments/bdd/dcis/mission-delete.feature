Feature: Deleting a mission
  As an orga, judge, or admin
  I want to delete a mission
  So that it is unavailable for new operations

  Scenario: Deleting a mission successfully
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes the mission
    Then the mission is marked as deleted and unavailable for new operations
    And existing briefings, debriefs, and history remain recorded

  Scenario: Deleting a mission without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    When the user attempts to delete the mission
    Then access is denied and the mission remains unchanged

  Scenario: Deleting a mission that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a mission that does not exist
    Then nothing changes
    And the user is led to the home page with the notification that the page does not exist

  Scenario: Deleting a mission when the system fails
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes the mission and the operation fails
    Then the user receives an error message and the mission remains unchanged

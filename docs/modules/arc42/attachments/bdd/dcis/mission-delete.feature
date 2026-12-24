Feature: Deleting a mission
  As an orga or admin
  I want to delete a mission
  So that it is unavailable for new operations

  Scenario: Deleting a mission successfully
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes the mission
    Then the mission gets the time of the deletion in UTC and is marked as deleted
    And a history entry records the deletion
    And existing briefings, debriefs, and history remain recorded
    And the mission can be restored

  Scenario Outline: Deleting a mission without permission
    Given a user is logged in
    And the user has the <role> role
    When the user attempts to delete the mission
    Then access is denied and the mission remains unchanged
    And no history entry is written

    Examples:
      | role      |
      | judge     |
      | commander |
      | handler   |

  Scenario: Deleting a mission anonymously
    Given a user is not logged in
    When the user attempts to delete a mission
    Then the user is asked to log in and the mission remains unchanged

  Scenario: Deleting a mission that does not exist or is deleted already
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes a mission that does not exist or is deleted already
    Then nothing changes and no history entry is written

  Scenario: Viewing a mission as a manager
    Given a user is logged in
    When the user opens the detail page of an active mission
    Then the page offers the action to delete the mission to an orga or admin, with a confirmation
    And the page offers no action to delete the mission to a judge

  Scenario: Deleting a mission through the REST API
    Given a client has a bearer token of an orga or admin
    When the client sends DELETE /api/mission/<id>
    Then the mission is deleted as in the web UI
    And the answer is 204, also for a mission that does not exist or is deleted already
    And a bearer token of any other role gets 403

Feature: Editing a mission
  As an orga, judge, or admin
  I want to edit a mission
  So that its planning information stays current

  Scenario: Editing a mission successfully
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user saves valid changes to the mission
    Then the changes are saved

  Scenario: Editing a mission without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    When the user attempts to edit the mission
    Then access is denied and the mission remains unchanged

  Scenario: Saving a mission changed by another user
    Given a user is logged in
    And the user is an orga, judge, or admin
    And the saved mission has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a mission when the system fails
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the mission remains unchanged

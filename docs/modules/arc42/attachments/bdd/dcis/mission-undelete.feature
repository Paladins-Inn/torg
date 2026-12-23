Feature: Undeleting a mission
  As an orga, judge, or admin
  I want to restore a deleted mission
  So that it can be used for new operations

  Scenario: Undeleting a mission successfully
    Given a user is logged in
    And the user is an orga, judge, or admin
    And the mission is deleted
    When the user undeletes the mission
    Then the mission is active again and available for planning
    And its existing links and history are preserved

  Scenario: Undeleting a mission without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    When the user attempts to undelete the mission
    Then access is denied and the mission remains unchanged

  Scenario: Undeleting a mission that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user undeletes a mission that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Undeleting a mission when the system fails
    Given a user is logged in
    And the user is an orga, judge, or admin
    And the mission is deleted
    When the user undeletes the mission and the operation fails
    Then the user receives an error message and the mission remains deleted

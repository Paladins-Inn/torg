Feature: Creating a briefing
  As a mission commander, orga, judge, or admin
  I want to create a briefing
  So that participants can prepare for a mission

  Scenario: Creating a briefing successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the briefing data is valid and refers to an existing mission
    When the user creates the briefing
    Then the briefing is saved for that mission

  Scenario: Creating a briefing without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to create a briefing
    Then access is denied and no briefing is created

  Scenario: Creating a briefing with invalid data
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user submits invalid briefing data
    Then the user receives validation errors and no briefing is created

  Scenario: Creating a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user creates the briefing and the operation fails
    Then the user receives an error message and no partial briefing is saved

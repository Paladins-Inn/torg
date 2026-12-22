Feature: Viewing a briefing
  As a mission commander, orga, judge, or admin
  I want to view a briefing
  So that I can prepare for the mission

  Scenario: Viewing a briefing successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user opens the briefing detail page
    Then the page shows permitted briefing data and the related mission
    And the page offers actions to edit the briefing

  Scenario: Viewing a non-public briefing without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    And the briefing is not marked as publicly visible
    When the user opens the briefing detail page
    Then access is denied and no briefing data is shown

  Scenario: Viewing a briefing that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user opens a briefing that does not exist
    Then the user receives a not-found message

  Scenario: Viewing a deleted briefing as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the briefing is deleted
    When the user opens the briefing detail page
    Then the user receives a not-found message and no briefing data is shown

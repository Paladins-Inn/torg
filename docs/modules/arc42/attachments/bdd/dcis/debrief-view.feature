Feature: Viewing a debrief
  As a mission commander, orga, judge, or admin
  I want to view a debrief
  So that I can review the mission outcome

  Scenario: Viewing a debrief successfully
    Given a user is logged in
    And the user is the commander of the mission or was operator in it or is an orga, judge, or admin
    When the user opens the debrief detail page
    Then the page shows permitted debrief data and the related mission
    And the page offers actions to edit the debrief

  Scenario: Viewing a non-public debrief without permission
    Given a user is logged in
    And the user is not the commander of the mission, was not operator in it, an orga, a judge, or an admin
    And the debrief is not marked as publicly visible
    When the user opens the debrief detail page
    Then access is denied and no debrief data is shown

  Scenario: Viewing a debrief that does not exist
    Given a user is logged in
    When the user opens a debrief that does not exist
    Then the user receives a not-found message

  Scenario: Viewing a deleted debrief as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the debrief is deleted
    When the user opens the debrief detail page
    Then the user receives a not-found message and no debrief data is shown

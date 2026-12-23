Feature: Creating a debrief
  As the commander of a briefing, orga, judge, or admin
  I want to create a debrief
  So that the outcome of a mission is recorded

  Scenario: Creating a debrief successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the briefing has no debrief yet
    And the debrief data is valid, with a success and a description for the briefing and for every confirmed participant
    When the user creates the debrief from the briefing page
    Then the debrief is saved and linked to the briefing and its mission
    And the debrief inherits exactly the faction assigned to its briefing

  Scenario: Creating a debrief without permission
    Given a user is logged in
    And the user may see the briefing
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user opens or submits the debrief form of the briefing
    Then access is denied and no debrief is created
    And the briefing page shows the user no action to create the debrief

  Scenario: Creating a debrief with invalid data
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user submits invalid debrief data
    Then the form shows the validation errors and no debrief is created

  Scenario: Creating a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user creates the debrief and the operation fails
    Then the user receives an error message and no partial debrief is saved

  Scenario Outline: Creating a debrief with an invalid briefing
    Given a user is logged in as the commander of a briefing
    When the user creates a debrief for <invalid_briefing>
    Then the user is led to the home page with the notification that the page does not exist
    And no debrief is created

    Examples:
      | invalid_briefing                          |
      | a briefing that does not exist            |
      | a deleted briefing                        |
      | a briefing that the user may not see      |

  Scenario: Creating a second debrief for a briefing
    Given a user is logged in as the commander of a briefing
    And the briefing has a debrief already
    When the user creates another debrief for the briefing
    Then the user receives the error page "Conflict" and no debrief is created

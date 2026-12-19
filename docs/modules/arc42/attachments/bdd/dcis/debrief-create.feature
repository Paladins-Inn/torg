Feature: Creating a debrief
  As a mission commander, orga, judge, or admin
  I want to create a debrief
  So that the outcome of a mission is recorded

  Scenario: Creating a debrief successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the debrief data is valid
    When the user creates the debrief
    Then the debrief is saved and linked to the mission

  Scenario: Creating a debrief without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to create the debrief
    Then access is denied and no debrief is created

  Scenario: Creating a debrief with invalid data
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user submits invalid debrief data
    Then the user receives validation errors and no debrief is created

  Scenario: Creating a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user creates the debrief and the operation fails
    Then the user receives an error message and no partial debrief is saved

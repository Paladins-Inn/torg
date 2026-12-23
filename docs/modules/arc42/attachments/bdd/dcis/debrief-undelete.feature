Feature: Undeleting a debrief
  As the commander of a briefing, orga, judge, or admin
  I want to restore a deleted debrief
  So that the recorded mission outcome is available again

  Scenario: Undeleting a debrief successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the debrief is deleted
    When the user undeletes the debrief
    Then the debrief is active again and appears in the permitted active list
    And its link to the briefing and the mission is preserved

  Scenario: Undeleting a deleted debrief from the narrow list as the commander of its briefing
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user commands the briefing of the debrief and the debrief is deleted
    When the user restores the debrief from the narrow list of deleted debriefs
    Then the debrief is active again

  Scenario: Undeleting a debrief without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user attempts to undelete the debrief
    Then access is denied and the debrief remains unchanged

  Scenario: Undeleting a debrief that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user undeletes a debrief that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Undeleting a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the debrief is deleted
    When the user undeletes the debrief and the operation fails
    Then the user receives an error message and the debrief remains deleted

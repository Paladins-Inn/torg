Feature: Undeleting a briefing
  As the commander of a briefing, orga, judge, or admin
  I want to restore a deleted briefing
  So that participants can use it again

  Scenario: Undeleting a briefing successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the briefing is deleted
    When the user undeletes the briefing
    Then the briefing is active again
    And it appears in the permitted active list and its scheduled calendar period

  Scenario: Undeleting a deleted briefing from the narrow list as its commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user commands the briefing and it is deleted
    When the user restores the briefing from the narrow list of deleted briefings
    Then the briefing is active again

  Scenario: Undeleting a briefing without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user attempts to undelete the briefing
    Then access is denied and the briefing remains unchanged

  Scenario: Undeleting a briefing that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user undeletes a briefing that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Undeleting a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the briefing is deleted
    When the user undeletes the briefing and the operation fails
    Then the user receives an error message and the briefing remains deleted

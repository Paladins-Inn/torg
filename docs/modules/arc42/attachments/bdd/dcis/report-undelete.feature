Feature: Undeleting a report
  As the commander of a report, orga, judge, or admin
  I want to restore a deleted report
  So that the unplanned mission outcome is available again

  Scenario: Undeleting a report successfully
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    And the report is deleted
    When the user undeletes the report
    Then the report is active again and appears in the permitted active report list

  Scenario: Undeleting a deleted report from the narrow list as its commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user is the commander of the report and it is deleted
    When the user restores the report from the narrow list of deleted reports
    Then the report is active again
    And the user is led back to the report list

  Scenario: Undeleting a report without permission
    Given a user is logged in
    And the user is neither the commander of the report nor an orga, judge, or admin
    When the user attempts to undelete the report
    Then access is denied and the report remains unchanged

  Scenario: Undeleting a report that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user undeletes a report that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Undeleting a report when the system fails
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    And the report is deleted
    When the user undeletes the report and the operation fails
    Then the user receives an error message and the report remains deleted

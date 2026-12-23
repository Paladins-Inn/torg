Feature: Deleting a report
  As the commander of a report, orga, judge, or admin
  I want to delete a report
  So that it is no longer active

  Scenario: Deleting a report successfully
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    When the user deletes the report
    Then the report is marked as deleted and excluded from the active report list
    And the user is led to the report list

  Scenario: Deleting a report without permission
    Given a user is logged in
    And the user may read the report as the handler of an operative with a confirmed registration
    And the user is neither the commander of the report nor an orga, judge, or admin
    When the user attempts to delete the report
    Then access is denied and the report remains unchanged

  Scenario: Deleting a report that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a report that does not exist or that the user may not read
    Then nothing changes
    And the user is led to the home page with the notification that the page does not exist

  Scenario: Deleting a report when the system fails
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    When the user deletes the report and the operation fails
    Then the user receives an error message and the report remains unchanged

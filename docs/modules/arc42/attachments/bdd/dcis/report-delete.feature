Feature: Deleting a report
  As a report owner, orga, judge, or admin
  I want to delete a report
  So that it is no longer active

  Scenario: Deleting a report successfully
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    When the user deletes the report
    Then the report is marked as deleted and excluded from the active report list

  Scenario: Deleting a report without permission
    Given a user is logged in
    And the user does not own the report and is not an orga, judge, or admin
    When the user attempts to delete the report
    Then access is denied and the report remains unchanged

  Scenario: Deleting a report that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a report that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting a report when the system fails
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    When the user deletes the report and the operation fails
    Then the user receives an error message and the report remains unchanged

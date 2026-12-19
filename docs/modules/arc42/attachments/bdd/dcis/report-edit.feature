Feature: Editing a report
  As a report owner, judge, or admin
  I want to edit a report
  So that the account of the unplanned mission is accurate

  Scenario: Editing a report successfully
    Given a user is logged in
    And the user owns the report or is a judge or admin
    When the user saves valid changes to the report
    Then the changes are saved

  Scenario: Editing a report without permission
    Given a user is logged in
    And the user does not own the report and is not a judge or admin
    When the user attempts to edit the report
    Then access is denied and the report remains unchanged

  Scenario: Saving a report changed by another user
    Given a user is logged in
    And the user owns the report or is a judge or admin
    And the saved report has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a report when the system fails
    Given a user is logged in
    And the user owns the report or is a judge or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the report remains unchanged

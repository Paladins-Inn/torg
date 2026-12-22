Feature: Editing a report
  As a report owner, orga, judge, or admin
  I want to edit a report
  So that the account of the unplanned mission is accurate

  Scenario: Editing a report successfully
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    When the user saves valid changes to the report
    Then the changes are saved
    And the report retains exactly one existing faction

  Scenario: Editing a report without permission
    Given a user is logged in
    And the user does not own the report and is not an orga, judge, or admin
    When the user attempts to edit the report
    Then access is denied and the report remains unchanged

  Scenario: Saving a report changed by another user
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    And the saved report has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a report when the system fails
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the report remains unchanged

  Scenario Outline: Editing a report with an invalid faction selection
    Given a user is logged in
    And the user owns the report or is an orga, judge, or admin
    When the user saves the report with <selection>
    Then the user receives a faction-validation error and the report remains unchanged

    Examples:
      | selection                     |
      | no faction                    |
      | more than one faction         |
      | a faction that does not exist |

  Scenario: Registering an operative from another faction for a report
    Given a user is logged in as the handler of an operative
    And the operative belongs to a faction different from the report's faction
    And the other participation and blocking checks pass
    When the user registers the operative for the report
    Then the registration is tentative and shows a special faction-mismatch note
    And the report's commander must explicitly approve before participation is recorded

  Scenario: Approving a report registration from another faction
    Given a user is logged in as the commander of a report
    And an operative from another faction has a tentative report registration
    And the other participation and blocking checks pass
    When the commander reviews the faction-mismatch note and explicitly approves participation
    Then the registration becomes approved and the operative is recorded as an operator in the report

  Scenario: Moving a report to a day on which its note to operatives is not active
    Given a user is logged in
    And the user commands the report
    And the report answers a note to operatives
    When the user changes the date of the report to a day on which the note is not active
    Then the user receives a validation error that the note is not active and the report remains unchanged

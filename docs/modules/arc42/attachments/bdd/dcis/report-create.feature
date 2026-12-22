Feature: Creating a report
  As a commander, orga, judge, or admin
  I want to report an unplanned mission to headquarters
  So that its outcome can contribute to the campaign

  Scenario: Creating a report successfully
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    And the report describes an unplanned mission and contains valid data
    And exactly one existing faction is selected
    When the user creates the report
    Then the report is saved and available to authorised campaign organisers
    And the report belongs to the selected faction

  Scenario: Creating a report without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user attempts to create a report
    Then access is denied and no report is created

  Scenario: Creating a report with invalid data
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user submits invalid report data
    Then the user receives validation errors and no report is created

  Scenario: Creating a report when the system fails
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user creates the report and the operation fails
    Then the user receives an error message and no partial report is saved

  Scenario Outline: Handing in a report with an invalid faction selection
    Given a user is logged in as a commander
    When the user hands in the report with <selection>
    Then the user receives a faction-validation error and no report is saved

    Examples:
      | selection                     |
      | no faction                    |
      | more than one faction         |
      | a faction that does not exist |

  Scenario: Choosing only notes to operatives that are active on the day of the report
    Given a user is logged in
    And the user is a commander
    And the faction has a note to operatives that is active on the day of the report and one that is not
    When the user enters the date of the report
    Then the note choice offers only the notes to operatives that are active on that day
    And a chosen note stays chosen if it is still offered
    And without a date the note choice offers the notes to operatives that are active today

  Scenario: Answering a note to operatives that is not active on the day of the report
    Given a user is logged in
    And the user is a commander
    When the user hands in a report that answers a note to operatives that is not active on the day of the report
    Then the user receives a validation error that the note is not active and no report is saved

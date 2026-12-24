Feature: Creating a report
  As a commander, orga, judge, or admin
  I want to report an unplanned mission to headquarters
  So that its outcome can contribute to the campaign

  Scenario: Creating a report successfully
    Given a user is logged in with a user profile
    And the user is a commander, orga, judge, or admin
    And the report describes an unplanned mission and contains valid data
    And a faction is selected in the sidebar
    When the user creates the report
    Then the report is saved and available to authorised campaign organisers
    And the report belongs to the faction selected in the sidebar
    And the user becomes the commander of the report

  Scenario: Creating a report without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user opens or submits the form for a new report
    Then access is denied and no report is created
    And the report list shows the user no create button

  Scenario: Creating a report with invalid data
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user submits invalid report data
    Then the form shows the validation errors and no report is created

  Scenario: Creating a report when the system fails
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user creates the report and the operation fails
    Then the user receives an error message and no partial report is saved

  Scenario: Handing in a report after the faction selection changed
    Given a user is logged in as a commander
    And the user has opened the form for a new report
    When the user switches the faction in the sidebar and then hands in the report
    Then the user receives an error that the faction has changed and no report is saved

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

  Scenario: Entering the date of a report as a date
    Given a user is logged in as a commander
    When the user opens the form for a new report
    Then the date field shows today in the time zone of the user
    When the user saves the report
    Then the report date is 00:00 of that day in the time zone of the user, stored in UTC

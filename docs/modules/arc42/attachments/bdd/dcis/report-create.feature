Feature: Creating a report
  As a commander, judge, or admin
  I want to report an unplanned mission to headquarters
  So that its outcome can contribute to the campaign

  Scenario: Creating a report successfully
    Given a user is logged in
    And the user is a commander, judge, or admin
    And the report describes an unplanned mission and contains valid data
    When the user creates the report
    Then the report is saved and available to authorised campaign organisers

  Scenario: Creating a report without permission
    Given a user is logged in
    And the user is not a commander, judge, or admin
    When the user attempts to create a report
    Then access is denied and no report is created

  Scenario: Creating a report with invalid data
    Given a user is logged in
    And the user is a commander, judge, or admin
    When the user submits invalid report data
    Then the user receives validation errors and no report is created

  Scenario: Creating a report when the system fails
    Given a user is logged in
    And the user is a commander, judge, or admin
    When the user creates the report and the operation fails
    Then the user receives an error message and no partial report is saved

Feature: Selecting a faction for a report
  As a commander
  I want to assign a faction when handing in a report
  So that the reported operation belongs to that faction

  Scenario: Handing in a report with a faction
    Given a user is logged in as a commander
    And the report data is valid
    And the selected faction exists
    When the user hands in the report with the selected faction
    Then the report is saved with exactly that faction

  Scenario: Handing in a report without a faction
    Given a user is logged in as a commander
    When the user hands in a report without selecting a faction
    Then the user receives validation errors and no report is saved

  Scenario: Handing in a report with an unknown faction
    Given a user is logged in as a commander
    When the user hands in a report with a faction that does not exist
    Then the user receives a not-found message and no report is saved

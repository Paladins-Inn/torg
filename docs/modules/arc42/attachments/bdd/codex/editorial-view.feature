Feature: View the uncensored source of a record
  As an editor
  I want to read the uncensored Markdown of an authorised record
  So that I can check and correct the source text

  Scenario: Viewing an authorised record
    Given A record is covered by the permissions of the editor
    When The editor opens it
    Then The uncensored source is shown

  Scenario: Viewing a record outside the scope
    Given A record needs a publication the editor lacks
    When The editor opens it
    Then The not-found page is returned with status 404
    And The page does not tell whether the record exists

  Scenario: Viewing an unknown record
    Given No record with the id exists
    When The editor opens it
    Then A not-found response with status 404 is returned

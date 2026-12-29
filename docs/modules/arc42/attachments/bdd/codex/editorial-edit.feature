Feature: Update a catalog record
  As an editor
  I want to change an authorised record
  So that errors are corrected and content stays current

  Scenario: Updating a valid record
    Given An authorised record exists
    When The editor saves valid changes
    Then The record is updated

  Scenario: Updating with a permission gap
    Given A proposed change adds a publication the editor may not write
    When The editor saves it
    Then The save is denied with status 403
    And The form shows the reason and nothing is saved

  Scenario: Updating invalid data
    Given The change violates a rule
    When The editor saves it
    Then The form shows the diagnostic with status 422 and nothing is saved

  Scenario: Updating a record that another editor saved meanwhile
    Given Another editor saved the record after the editor opened it
    When The editor saves the changes
    Then The record is updated, because the last save wins
    And The page shows no version of the record

  Scenario: Two editors save at the same moment
    Given Another editor saves the record at the same moment
    When The editor saves the changes
    Then One of the saves is rejected with status 409 and nothing of it is saved
    And The form keeps the draft and offers a link to the saved record

  Scenario: Seeing that an entry is saved
    Given An authorised record exists
    When The editor saves valid changes
    Then The page of the record shows one success toast "The entry is saved."
    And A reload of the page shows no second toast

  Scenario: Going from the error summary to the field
    Given The change violates a rule at a field
    When The editor saves it and follows the entry of the error summary
    Then The field takes the focus, also if the Preview tab was open

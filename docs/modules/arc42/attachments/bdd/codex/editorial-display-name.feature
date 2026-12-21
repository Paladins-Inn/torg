Feature: Maintain editor display names
  As an editor
  I want to set my display name
  So that other editors see who changed a record

  Scenario: Changing the own name
    Given An editor opens the display-name page
    When The editor saves a unique, non-blank name
    Then The name is changed

  Scenario: Using a blank or duplicate name
    Given An editor saves a blank or duplicate name
    When The form is checked
    Then It is shown again with status 422 and a diagnostic

  Scenario: Renaming another editor
    Given An editor who is not editor-in-chief
    When The editor renames another editor
    Then The change is denied with status 403

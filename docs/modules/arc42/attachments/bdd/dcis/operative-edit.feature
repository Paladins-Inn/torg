Feature: Editing the detail data of an operative
  As a handler, judge, or admin
  I want to edit the detail data of an operative
  So that I can update the data of an operative

  Scenario: Edit the detail data of an operative successfully
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user edits the detail data of an operative
    Then The detail data of the operative is updated successfully

  Scenario: Edit the detail data of an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is not a handler of this operative, judge, or admin
    When The user attempts to edit the detail data of an operative
    Then The edit operation fails due to insufficient permissions

  Scenario: Edit the detail data of an operative fails due to a system error
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user attempts to edit the detail data of an operative
    And The edit operation fails due to a system error
    Then An error message is returned to the user

  Scenario: Saving the detail data of an operative and the persisted data changed since loading it
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user attempts to save the detail data of an operative
    And The persisted data of the operative has changed since loading it
    Then The save operation fails due to a conflict and the user gets a notification
    And the notification contains the changes that have been made to the persisted data since loading it
    And the user can choose to overwrite the data or to accept the saved data and merge the non-conflicting changes into the saved data

  Scenario Outline: Attempting to bypass the faction membership workflows
    Given a user is logged in as the handler of an operative
    And the operative belongs to faction alpha
    And the operative has an approved briefing registration
    When the user attempts to <change> through the ordinary operative detail editor
    Then the user is directed to the appropriate faction membership workflow
    And the operative's faction and briefing registration remain unchanged

    Examples:
      | change                  |
      | transfer to faction bravo |
      | remove its faction      |
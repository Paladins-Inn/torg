Feature: Editing the detail data of an operative
  As the handler of an operative, an orga, or an admin
  I want to edit the detail data of an operative
  So that I can update the data of an operative

  Scenario: Edit the detail data of an operative successfully
    Given A user is logged in
    And the user is the handler of the operative
    When The user edits the name, description, portrait, cosm, or occupation of the operative on its edit page
    Then The detail data of the operative is updated successfully
    And XP and internal notes cannot be changed by the handler
    And The user is led to the detail page of the operative

  Scenario Outline: Edit the detail data of an operative as orga or admin
    Given A user is logged in with the role <role>
    And the user is not the handler of the operative
    When The user edits the detail data, the XP, or the internal notes of the operative on its edit page
    Then The detail data of the operative is updated successfully
    And The handler and the faction of the operative remain unchanged

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Edit the detail data of an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, an orga, nor an admin
    When The user attempts to open the edit page of the operative or to save it
    Then The user receives the page "Access denied"
    And The operative remains unchanged

  Scenario: Edit the detail data of an operative without a login
    Given A user is not logged in
    When The user attempts to open the edit page of an operative
    Then The user is led to the home page with the notice that a login is needed

  Scenario: Edit the detail data of an operative with invalid data
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    When The user saves invalid detail data, for example an XP value that is not a whole number of 0 or more
    Then The form shows the errors and keeps the input
    And The operative remains unchanged

  Scenario: Edit the detail data of an operative fails due to a system error
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user attempts to edit the detail data of an operative
    And The edit operation fails due to a system error
    Then An error message is returned to the user

  Scenario: Saving the detail data of an operative and the persisted data changed since loading it
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    When The user attempts to save the detail data of an operative
    And The persisted data of the operative has changed since loading it
    Then The save fails with a conflict: the user receives the page "Changed by another user", and the REST API answers 409
    And the change of the other user stays unchanged, and the user opens the operative again to repeat the own change
    And the edit page carries the version of the operative only in a hidden field and never shows it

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

  Scenario: Keeping the faction of an operative in the editor
    Given a user is logged in as the handler of an operative
    And the operative belongs to faction alpha
    When the user opens the edit page of the operative
    Then the page offers no field to change the faction
    When the user saves the operative with a request that names faction bravo
    Then the user is led to the home page with the notice that the page does not exist
    And the operative's faction and briefing registrations remain unchanged

  Scenario: Editing an operative fails because the owner already has another operative with this name
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    And the owner of the operative has another operative with the new name
    When The user attempts to save the detail data of the operative
    Then The form is shown again with the entered values and an error at the name field
    And the operative is not changed

  Scenario: Saving an operative with its unchanged name is no conflict
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    When The user saves the detail data of an operative and keeps its name
    Then The detail data of the operative is updated successfully

  Scenario: Editing or creating an operative fails because the name is reserved for deleted operatives
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    When The user saves a new name that starts with "pseudonym-", in any case of the letters
    Then The form is shown again with the entered values and an error at the name field
    And The REST API answers 422
    And the operative is not changed

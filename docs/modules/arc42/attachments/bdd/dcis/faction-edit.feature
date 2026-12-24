Feature: Editing a faction
  As an orga or admin
  I want to modify a faction
  So that its information stays current

  Scenario Outline: Editing a faction successfully
    Given a user is logged in as <role>
    And the faction exists
    When the user saves valid changes of the name, the description, or the system name of the faction
    Then the changes are saved
    And the slug and the cosm of the faction remain unchanged
    And existing operative, mission, and note assignments remain intact

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Editing a faction without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to open the edit page of a faction or to modify the faction
    Then the user receives the page "Access denied" and the faction remains unchanged

  Scenario: Editing a faction without a login
    Given a user is not logged in
    When the user attempts to open the edit page of a faction
    Then the user is led to the home page with the notice that a login is needed

  Scenario: Editing a faction with invalid data
    Given a user is logged in as an orga or admin
    When the user submits invalid faction data
    Then the form shows the errors and keeps the input, and the faction remains unchanged

  Scenario: Editing a faction when the system fails
    Given a user is logged in as an orga or admin
    When the user modifies the faction and the operation fails
    Then the user receives an error message and the faction remains unchanged

  Scenario: Editing a faction that another user changed in the meantime
    Given a user is logged in as an orga or admin
    And the user has opened the edit page of the faction
    And another user changes the faction before the user saves
    When the user saves the faction
    Then the user receives the page "Changed by another user"
    And the change of the other user stays unchanged
    And the edit page carries the version of the faction only in a hidden field and never shows it

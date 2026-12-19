Feature: Editing a faction
  As an orga or admin
  I want to modify a faction
  So that its information stays current

  Scenario Outline: Editing a faction successfully
    Given a user is logged in as <role>
    And the faction exists
    When the user saves valid changes to the faction
    Then the changes are saved
    And existing operative, mission, and note assignments remain intact

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Editing a faction without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to modify a faction
    Then access is denied and the faction remains unchanged

  Scenario: Editing a faction with invalid data
    Given a user is logged in as an orga or admin
    When the user submits invalid faction data
    Then the user receives validation errors and the faction remains unchanged

  Scenario: Editing a faction when the system fails
    Given a user is logged in as an orga or admin
    When the user modifies the faction and the operation fails
    Then the user receives an error message and the faction remains unchanged

Feature: Creating a faction
  As an orga or admin
  I want to create a faction
  So that operatives and campaign activities can belong to it

  Scenario Outline: Creating a faction successfully
    Given a user is logged in as <role>
    And the faction data is valid
    And no faction has the same identifier
    When the user creates the faction
    Then the faction is saved and available for assignment

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Creating a faction without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to create a faction
    Then access is denied and no faction is created

  Scenario: Creating a faction with invalid or duplicate data
    Given a user is logged in as an orga or admin
    When the user submits invalid faction data or an existing faction identifier
    Then the user receives validation errors and no faction is created

  Scenario: Creating a faction when the system fails
    Given a user is logged in as an orga or admin
    When the user creates the faction and the operation fails
    Then the user receives an error message and no partial faction is saved

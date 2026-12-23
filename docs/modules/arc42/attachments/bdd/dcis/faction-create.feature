Feature: Creating a faction
  As an orga or admin
  I want to create a faction
  So that operatives and campaign activities can belong to it

  Scenario Outline: Creating a faction successfully
    Given a user is logged in as <role>
    And the faction data is valid
    And no faction has the same slug, deleted factions included
    When the user creates the faction with the form "New Faction"
    Then the faction is saved with its slug, name, description, cosm, and system name
    And the cosm is Core Earth if the user selects no other cosm
    And the user is led to the detail page of the faction
    And the faction is available for assignment

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Creating a faction without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to open the form "New Faction" or to create a faction
    Then the user receives the page "Access denied" and no faction is created

  Scenario: Creating a faction without a login
    Given a user is not logged in
    When the user attempts to open the form "New Faction"
    Then the user is led to the home page with the notice that a login is needed

  Scenario: Creating a faction with invalid or duplicate data
    Given a user is logged in as an orga or admin
    When the user submits invalid faction data, the reserved slug "new", or the slug of an existing or deleted faction
    Then the form shows the errors and keeps the input, and no faction is created

  Scenario: Creating a faction when the system fails
    Given a user is logged in as an orga or admin
    When the user creates the faction and the operation fails
    Then the user receives an error message and no partial faction is saved

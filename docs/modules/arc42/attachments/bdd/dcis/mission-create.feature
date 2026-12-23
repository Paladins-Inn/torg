Feature: Creating a mission
  As an orga or admin
  I want to create an official mission
  So that headquarters can coordinate the operation

  Scenario: Creating a mission successfully
    Given a user is logged in
    And the user is an orga or admin
    And the mission data is valid
    And at least one faction exists
    When the user creates the mission with at least one faction
    Then the mission is created and available for planning
    And the user is led to the detail page of the mission

  Scenario: Creating a mission without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user opens or submits the form for a new mission
    Then access is denied and no mission is created
    And the mission list shows the user no create button

  Scenario: Creating a mission with invalid data
    Given a user is logged in
    And the user is an orga or admin
    When the user submits invalid mission data
    Then the form shows the validation errors and no mission is created

  Scenario: Creating a mission when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user creates the mission and the operation fails
    Then the user receives an error message and no partial mission is saved

  Scenario Outline: Creating a mission with faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the mission data is valid
    And factions alpha and bravo exist
    When the user creates a mission with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the mission is created with exactly those faction assignments

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario Outline: Creating a mission as a judge or another user without orga or admin permission
    Given a user is logged in as <role> and is neither an orga nor an admin
    When the user creates a mission with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then access is denied and no mission or faction assignments are created

    Examples:
      | role   |
      | judge  |
      | player |

  Scenario Outline: Creating a mission without a faction
    Given a user is logged in as <role>
    And the mission data is valid
    When the user creates a mission <faction_set>
    Then the user receives a validation error stating that a mission needs at least one faction
    And no mission is created

    Examples:
      | role  | faction_set                  |
      | orga  | without any faction          |
      | orga  | with an empty faction list   |
      | admin | without any faction          |
      | admin | with an empty faction list   |

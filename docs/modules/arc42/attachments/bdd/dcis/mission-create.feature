Feature: Creating a mission
  As an orga, judge, or admin
  I want to create an official mission
  So that headquarters can coordinate the operation

  Scenario: Creating a mission successfully
    Given a user is logged in
    And the user is an orga, judge, or admin
    And the mission data is valid and its identifier is not already used
    When the user creates the mission
    Then the mission is created and available for planning

  Scenario: Creating a mission without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    When the user attempts to create a mission
    Then access is denied and no mission is created

  Scenario: Creating a mission with invalid or duplicate data
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user submits invalid data or an existing mission identifier
    Then the user receives an error message and no mission is created

  Scenario: Creating a mission when the system fails
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user creates the mission and the operation fails
    Then the user receives an error message and no partial mission is saved

  Scenario Outline: Creating a mission with faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the mission data is valid and its identifier is not already used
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

  Scenario Outline: Creating a mission with faction assignments without orga or admin permission
    Given a user is logged in as <role> and is neither an orga nor an admin
    When the user creates a mission with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then access is denied and no mission or faction assignments are created

    Examples:
      | role  |
      | judge |

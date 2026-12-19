Feature: Selecting a faction for a briefing
  As the commander of a mission
  I want to assign a faction when creating a briefing
  So that the briefing is offered to the selected faction

  Scenario Outline: Selecting which faction will run a multi-faction mission briefing
    Given a user is logged in as the commander of a mission
    And an orga or admin has assigned the mission to the following factions:
      | faction |
      | alpha   |
      | bravo   |
    When the user creates a briefing and explicitly selects faction <faction>
    Then the briefing is saved with exactly faction <faction>
    And the briefing is not assigned to the mission's other faction
    And the mission's other faction assignments remain unchanged

    Examples:
      | faction |
      | alpha   |
      | bravo   |

  Scenario: Creating a briefing without selecting a faction
    Given a user is logged in as the commander of a mission
    And the mission is assigned to several factions
    When the user creates a briefing without selecting a faction
    Then the user receives validation errors and no briefing is created
    And no faction is selected automatically

  Scenario: Selecting several factions for one briefing
    Given a user is logged in as the commander of a mission
    And the mission is assigned to factions alpha and bravo
    When the user creates a briefing with the following selected factions:
      | faction |
      | alpha   |
      | bravo   |
    Then the user receives validation errors and no briefing is created

  Scenario: Creating a briefing with a faction not assigned to its mission
    Given a user is logged in as the commander of a mission
    And an existing faction is not assigned to the mission
    When the user selects that faction for a new briefing
    Then the user receives validation errors and no briefing is created

  Scenario: Creating a briefing for a mission without faction assignments
    Given a user is logged in as the commander of a mission
    And the mission has no assigned factions
    When the user attempts to create a briefing
    Then the user is told that an orga or admin must assign a faction to the mission
    And no briefing is created

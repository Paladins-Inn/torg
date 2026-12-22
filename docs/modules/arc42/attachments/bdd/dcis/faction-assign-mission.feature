Feature: Assigning missions to factions
  As an orga, judge, or admin
  I want to assign a mission to one or more factions
  So that commanders can offer the mission to those factions

  Scenario: Assigning a mission to a faction successfully
    Given a user is logged in as an orga, judge, or admin
    And the mission and faction exist
    When the user assigns the mission to the faction
    Then the faction is available when a commander creates a briefing for the mission

  Scenario Outline: Assigning a mission to another faction
    Given a user is logged in as <role>
    And the following factions exist:
      | faction |
      | alpha   |
      | bravo   |
      | charlie |
    And the mission is already assigned to faction alpha
    When the user assigns the mission to the following factions:
      | faction |
      | bravo   |
      | charlie |
    Then the mission has exactly the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
      | charlie |

    Examples:
      | role  |
      | orga  |
      | judge |
      | admin |

  Scenario: Assigning a mission without permission
    Given a user is logged in
    And the user is neither an orga, a judge, nor an admin
    When the user attempts to assign a mission to a faction
    Then access is denied and the mission's faction assignments remain unchanged

  Scenario: Assigning a mission with an unknown faction in the list
    Given a user is logged in as an orga, judge, or admin
    And faction alpha exists but faction missing does not
    When the user assigns the mission to the following factions:
      | faction |
      | alpha   |
      | missing |
    Then the user receives a faction-validation error
    And none of the requested faction assignments is saved

  Scenario: Assigning a mission when the system fails
    Given a user is logged in as an orga, judge, or admin
    When the user assigns a mission to a faction and the operation fails
    Then the user receives an error message and the mission's faction assignments remain unchanged

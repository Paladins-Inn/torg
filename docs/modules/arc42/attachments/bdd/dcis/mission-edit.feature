Feature: Editing a mission
  As an orga, judge, or admin
  I want to edit a mission
  So that its planning information stays current

  Scenario: Editing a mission successfully
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user saves valid changes to the mission
    Then the changes are saved

  Scenario: Editing a mission without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    When the user opens or submits the edit form of the mission
    Then access is denied and the mission remains unchanged

  Scenario: Saving a mission changed by another user
    Given a user is logged in
    And the user is an orga, judge, or admin
    And the saved mission has changed since the user opened it
    When the user saves their changes
    Then the last save wins, but a faction that the other user removed does not come back
    And a mission that was published or withdrawn meanwhile keeps its data, and the user receives the page "Conflict"

  Scenario: Editing a mission when the system fails
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the mission remains unchanged

  Scenario Outline: Changing mission faction assignments as an orga, judge, or admin
    Given a user is logged in as <role>
    And the mission exists and factions alpha and bravo exist
    When the user saves valid changes with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the changes are saved with exactly those faction assignments

    Examples:
      | role  |
      | orga  |
      | judge |
      | admin |

  Scenario Outline: Changing mission faction assignments without orga, judge, or admin permission
    Given a user is logged in as <role> and is neither an orga, a judge, nor an admin
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
    When the user replaces the mission's assigned factions with the following list:
      | faction |
      | bravo   |
    Then access is denied and the mission's faction assignments remain unchanged

    Examples:
      | role   |
      | player |

  Scenario Outline: Removing all factions from a mission
    Given a user is logged in as <role>
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
    When the user saves the mission with an empty list of factions
    Then the user receives a validation error stating that a mission needs at least one faction
    And the mission's faction assignments remain unchanged

    Examples:
      | role  |
      | orga  |
      | judge |
      | admin |

  Scenario: Editing the period of a mission with the period picker
    Given a mission with the period P1Y2M10D
    When an orga opens the form to edit the mission
    Then the period picker shows 14 months, 1 week, and 3 days
    And the start shows the date of the start in the time zone of the user

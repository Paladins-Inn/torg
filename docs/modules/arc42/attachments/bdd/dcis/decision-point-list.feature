Feature: Listing campaign decision points
  As an anonymous or logged-in user
  I want to browse decision points as a list or tiles
  So that I can explore the world's history and the faction experience points

  Scenario: Listing decision points anonymously
    Given a user is not logged in
    And open, due, rated, and deleted decision points exist
    When the user requests the decision point list
    Then the list shows only the rated decision points that are not deleted
    And each entry shows its name, short description, factions, and target time
    And no management actions are shown

  Scenario Outline: Browsing decision points with the roles without management rights
    Given a user is logged in with only the <role> role
    And open, due, rated, and deleted decision points exist
    When the user requests the decision point <presentation>
    Then the page shows only the rated decision points that are not deleted
    And no management actions are shown

    Examples:
      | role      | presentation |
      | user      | list         |
      | handler   | list         |
      | commander | list         |
      | user      | tiles        |
      | handler   | tiles        |
      | commander | tiles        |

  Scenario Outline: Browsing all decision points as judge, orga, or admin
    Given a user is logged in with only the <role> role
    And open, due, rated, and deleted decision points exist
    When the user requests the decision point <presentation>
    Then the page shows the open, due, and rated decision points with their state
    And management actions appear only for orga and admins

    Examples:
      | role  | presentation |
      | judge | list         |
      | orga  | list         |
      | admin | list         |
      | judge | tiles        |
      | orga  | tiles        |
      | admin | tiles        |

  Scenario: Viewing decision point tiles anonymously
    Given a user is not logged in
    When the user requests the decision point tile page
    Then the page shows tiles instead of a list
    And each tile shows a rated decision point with its name, image, and target time
    And no management actions are shown

  Scenario Outline: Including deleted decision points for management
    Given a user is logged in with only the <role> role
    When the user requests decision points including deleted entries
    Then the page includes active and deleted decision points
    And it offers restoration actions for deleted entries only to orga and admins

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario: Restricting the list to one faction
    Given a user is logged in
    And rated decision points exist for the factions alpha and bravo
    When the user requests the decision point list with the faction alpha
    Then the list shows only the decision points that have faction alpha among their factions

  Scenario: Excluding deleted decision points from public browsing
    Given active and deleted decision points exist
    And a user is neither an orga, nor a judge, nor an admin
    When the user requests the decision point list or tile page
    Then only active rated decision points are shown

  Scenario: Listing decision points when none exist
    Given a user is not logged in
    And no rated decision points exist
    When the user requests the decision point list
    Then the page shows an empty result

  Scenario: Listing decision points when the system fails
    Given a user is not logged in
    When the user requests the decision point list and the operation fails
    Then the user receives an error message instead of an empty result

  Scenario: Listing several decision points at the same time
    Given several rated decision points share the same target time
    When a user requests the decision point list
    Then each decision point appears as a separate entry with its own factions and XP

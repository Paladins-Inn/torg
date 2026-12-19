Feature: Listing campaign decision points
  As an anonymous or logged-in user
  I want to browse decision points as a list or tiles
  So that I can explore the world's history and faction experience points

  Scenario: Listing decision points anonymously
    Given a user is not logged in
    When the user requests the decision point list
    Then the list shows active decision points across all assigned factions
    And each entry shows its public title, rating state, assigned factions, and deadline
    And faction XP assignments are shown only for rated decision points
    And no management actions are shown

  Scenario Outline: Browsing decision points with any logged-in role
    Given a user is logged in with only the <role> role
    When the user requests the decision point <presentation>
    Then the page shows active decision points across all assigned factions
    And management actions appear only for orga and admins

    Examples:
      | role      | presentation |
      | user      | list         |
      | handler   | list         |
      | commander | list         |
      | judge     | list         |
      | orga      | list         |
      | admin     | list         |
      | user      | tiles        |
      | handler   | tiles        |
      | commander | tiles        |
      | judge     | tiles        |
      | orga      | tiles        |
      | admin     | tiles        |

  Scenario: Viewing decision point tiles anonymously
    Given a user is not logged in
    When the user requests the decision point tile page
    Then the page shows tiles instead of a list
    And each tile shows an active decision point's public planning or published rating data
    And no tile shows secret note associations or draft rating text
    And no management actions are shown

  Scenario Outline: Including deleted decision points for management
    Given a user is logged in with only the <role> role
    When the user requests decision points including deleted entries
    Then the page includes active and deleted decision points
    And it offers restoration actions for deleted entries

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Excluding deleted decision points from public browsing
    Given active and deleted decision points exist
    And a user is neither an orga nor an admin
    When the user requests the public decision point list or tile page
    Then only active decision points are shown

  Scenario: Listing decision points when none exist
    Given a user is not logged in
    And no active decision points exist
    When the user requests the decision point list
    Then the page shows an empty result

  Scenario: Listing decision points when the system fails
    Given a user is not logged in
    When the user requests the decision point list and the operation fails
    Then the user receives an error message instead of an empty result

  Scenario: Listing several decision points at the same time
    Given several active decision points share the same deadline and timeline position
    When a user requests the public decision point list
    Then each decision point appears as a separate entry with its own faction scope and rating state

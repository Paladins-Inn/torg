Feature: Editing a campaign decision point
  As an orga or admin
  I want to modify decision point planning or published history
  So that its timeline, faction scope, and world history stay current

  Scenario Outline: Editing a decision point successfully
    Given a user is logged in with only the <role> role
    And the decision point is unrated and factions alpha and bravo exist
    When the user saves valid planning and deadline changes with the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    Then the planning changes and exactly those faction assignments are saved together
    And the decision point remains unrated without final XP assignments
    And other decision points remain unchanged

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Editing a rated decision point's published history
    Given a user is logged in as an orga or admin
    And the decision point is rated
    When the user saves valid changes to its published text and XP for factions within its scope
    Then the published text and faction XP changes are saved together
    And its underlying mission outcomes and reports remain unchanged

  Scenario: Changing a decision point's place in the timeline
    Given a user is logged in as an orga
    And two active decision points are in chronological order in the campaign
    When the user moves the later decision point before the earlier one
    Then the campaign timeline shows the new chronological order
    And both decision points retain their history descriptions and faction XP assignments

  Scenario Outline: Editing a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to modify a decision point
    Then access is denied and its history and faction XP assignments remain unchanged

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Editing a decision point anonymously
    Given a user is not logged in
    When the user attempts to modify a decision point
    Then authentication is required and the decision point remains unchanged

  Scenario Outline: Editing a decision point with invalid data
    Given a user is logged in as an orga or admin
    When the user saves a decision point with <invalid_data>
    Then the user receives validation errors
    And its planning, deadline, and faction scope remain unchanged

    Examples:
      | invalid_data         |
      | no assigned faction  |
      | an unknown faction   |
      | no public title      |
      | no planning timeline |
      | no deadline          |
      | an invalid deadline  |

  Scenario: Saving a decision point changed by another user
    Given a user is logged in as an orga or admin
    And the saved decision point has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a decision point when the system fails
    Given a user is logged in as an orga or admin
    When the user saves history and faction XP changes and the operation fails
    Then the user receives an error message and all saved decision point data remains unchanged

Feature: Creating a campaign decision point
  As an orga or admin
  I want to announce an upcoming decision point with a timeline and deadline
  So that I can later rate faction outcomes and publish an event in world history

  Scenario Outline: Creating a decision point with several factions
    Given a user is logged in with only the <role> role
    And factions alpha and bravo exist
    And the decision point has a public title, a planning timeline, and a future deadline
    When the user creates the decision point with the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    Then the active decision point is saved as unrated with exactly those factions
    And its selected planning data and deadline appear in the public campaign
    And no final history text or XP assignment is required yet

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Creating a decision point with one faction
    Given a user is logged in as an orga
    And faction alpha exists and the decision point data is valid
    When the user creates the upcoming decision point with faction alpha
    Then the unrated decision point is saved with exactly that faction assignment

  Scenario: Creating a decision point for all factions
    Given a user is logged in as an orga or admin
    And the upcoming decision point data is valid
    When the user selects all factions for the decision point
    Then every existing faction is in its rating scope
    And the public planning data identifies that all factions are involved

  Scenario: Creating a point whose planning timeline overlaps another
    Given a user is logged in as an orga or admin
    And an upcoming point already has a planning timeline
    And another upcoming point has valid data with an overlapping planning timeline
    When the user creates the other point
    Then it is saved as a separate unrated decision point without a scheduling conflict
    And both points retain their own deadlines and faction assignments

  Scenario Outline: Creating a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to create a decision point
    Then access is denied and no decision point or faction assignments are saved

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Creating a decision point anonymously
    Given a user is not logged in
    When the user attempts to create a decision point
    Then authentication is required and no decision point is created

  Scenario Outline: Creating a decision point with invalid data
    Given a user is logged in as an orga or admin
    When the user creates a decision point with <invalid_data>
    Then the user receives validation errors
    And no decision point or partial faction assignments are saved

    Examples:
      | invalid_data         |
      | no assigned faction  |
      | an unknown faction   |
      | no public title      |
      | no planning timeline |
      | no deadline          |
      | an invalid deadline  |

  Scenario: Creating a decision point when the system fails
    Given a user is logged in as an orga or admin
    When the user creates a decision point and the operation fails
    Then the user receives an error message
    And no partial decision point or faction assignments are saved

Feature: Creating a campaign decision point
  As an orga or admin
  I want to define a decision point with a time window and its factions
  So that the system assigns the missions and reports of that time and I can later rate the factions

  Scenario Outline: Creating a decision point with several factions
    Given a user is logged in with only the <role> role
    And factions alpha and bravo exist
    And the decision point has a name, a short description, an earliest start, and a target time in the future
    When the user creates the decision point with the following factions:
      | faction |
      | alpha   |
      | bravo   |
    Then the decision point is saved as open and unrated with exactly those factions
    And the history of the decision point has the entry "Created decision point"
    And no long text, no image, and no XP are required yet
    And the decision point is not visible to anonymous users, handlers, and commanders

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Creating a decision point with one faction
    Given a user is logged in as an orga
    And faction alpha exists and the decision point data is valid
    When the user creates the decision point with faction alpha
    Then the open decision point is saved with exactly that faction

  Scenario: Creating a decision point for all factions
    Given a user is logged in as an orga or admin
    And the decision point data is valid
    When the user selects all existing factions for the decision point
    Then the decision point is saved with every existing faction
    And no faction is added later when a new faction appears

  Scenario: Creating a decision point with an image
    Given a user is logged in as an orga or admin
    And an image of the shared image function exists
    And the decision point data is valid
    When the user creates the decision point with that image
    Then the decision point is saved with the ID of the image

  Scenario: Creating a decision point whose time window overlaps another
    Given a user is logged in as an orga or admin
    And a decision point already has a time window
    And another decision point has valid data with an overlapping time window
    When the user creates the other decision point
    Then it is saved as a separate decision point without a scheduling conflict
    And both points keep their own target times and factions
    And a mission or report of the overlap belongs to both points when its faction matches

  Scenario Outline: Creating a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to create a decision point
    Then access is denied and no decision point is saved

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
    And no decision point is saved

    Examples:
      | invalid_data                          |
      | no name                               |
      | a name of more than 100 characters    |
      | no short description                  |
      | a short description over 500 chars    |
      | a long text of more than 20000 chars  |
      | no earliest start                     |
      | no target time                        |
      | a target time not after the start     |
      | a target time in the past             |
      | no faction                            |
      | an unknown faction                    |
      | an unknown image                      |

  Scenario: Creating a decision point when the system fails
    Given a user is logged in as an orga or admin
    When the user creates a decision point and the operation fails
    Then the user receives an error message
    And no partial decision point is saved

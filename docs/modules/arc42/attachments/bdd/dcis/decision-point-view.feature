Feature: Viewing a campaign decision point
  As an anonymous or logged-in user
  I want to view a rated decision point with its evaluation and the faction experience points
  So that I can understand an event in the world's history

  Scenario: Viewing a rated decision point anonymously
    Given a user is not logged in
    And the decision point is active and rated
    When the user opens its detail page
    Then the page shows its name, image, long text, earliest start, and target time
    And it shows the evaluation of the debriefs and reports as two pie charts with tables
    And it shows the table of the factions with the XP of the rating and the XP balance after the booking
    And it shows only the published missions among the assigned missions
    And no management actions are shown

  Scenario Outline: Viewing an unrated decision point without the right to read it
    Given a user is logged in with only the <role> role
    And the decision point is active and unrated
    When the user opens its detail page
    Then the user receives a not-found message and no decision point data is shown

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario: Viewing an unrated decision point anonymously
    Given a user is not logged in
    And the decision point is active and unrated
    When the user opens its detail page
    Then the user receives the same not-found message as for a decision point that does not exist
    And no planning data, assigned object, or secret note association is shown

  Scenario Outline: Viewing an unrated decision point as judge, orga, or admin
    Given a user is logged in with only the <role> role
    And the decision point is active and unrated
    When the user opens its detail page
    Then the page shows its data and its state open or due
    And it shows the evaluation and the assigned missions, reports, and notes to operatives
    And edit and delete actions appear only for orga and admins

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario Outline: Viewing a rated decision point with any logged-in role
    Given a user is logged in with only the <role> role
    And the active rated decision point has the following awards:
      | faction | XP | balance |
      | alpha   | 2  | 12      |
      | bravo   | 5  | 5       |
    When the user opens its detail page
    Then the page shows its long text and exactly those awards
    And edit, delete, and rate actions appear only for orga and admins

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Viewing the secret parts of a rated decision point
    Given a user is logged in with only the handler role
    And the active decision point is rated
    When the user opens its detail page
    Then the page shows no list of reports, no rows, no operatives, and no notes to operatives
    And the note association stays secret

  Scenario: Viewing a decision point that does not exist
    Given a user is not logged in
    When the user opens a decision point that does not exist
    Then the user receives a not-found message

  Scenario: Viewing a deleted decision point without the right to read deleted entries
    Given a user is neither an orga, nor a judge, nor an admin
    And the decision point is deleted
    When the user opens its detail page
    Then the user receives a not-found message and no decision point data is shown

  Scenario Outline: Viewing a deleted decision point for restoration
    Given a user is logged in with only the <role> role
    And the decision point is deleted
    When the user opens its detail page
    Then the page shows its retained data, rating, and awards
    And it offers a restoration action only to orga and admins

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario: Viewing a decision point when the system fails
    Given a user is not logged in
    When the user opens its detail page and the operation fails
    Then the user receives an error message and no partial decision point data is shown

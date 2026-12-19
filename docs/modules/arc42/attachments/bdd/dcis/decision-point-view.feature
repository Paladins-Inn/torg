Feature: Viewing a campaign decision point
  As an anonymous or logged-in user
  I want to view a decision point and its faction experience points
  So that I can understand an event in the world's history

  Scenario: Viewing a decision point anonymously
    Given a user is not logged in
    And the decision point is active and rated
    When the user opens its detail page
    Then the page shows its title, history description, and place in the campaign timeline
    And it shows each assigned faction with its XP amount
    And no management actions are shown

  Scenario: Viewing an upcoming unrated decision point anonymously
    Given a user is not logged in
    And the decision point is active and unrated
    And it has assigned missions, secret note associations, and draft rating text
    When the user opens its detail page
    Then the page shows its public planning data, assigned factions, and deadline
    And it shows the public missions to be rated and the timeline leading up to the decision
    And only public mission data is shown, not access-controlled mission details
    And it identifies the decision point as unrated without showing unassigned XP as zero
    And it does not show draft text, private outcome analysis, or secret note associations

  Scenario Outline: Viewing a decision point with any logged-in role
    Given a user is logged in with only the <role> role
    And the active rated decision point has the following experience points:
      | faction | XP |
      | alpha   | 2  |
      | bravo   | 5  |
    When the user opens its detail page
    Then the page shows its history description and exactly those faction XP assignments
    And edit and delete actions appear only for orga and admins

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Viewing a decision point that does not exist
    Given a user is not logged in
    When the user opens a decision point that does not exist
    Then the user receives a not-found message

  Scenario: Viewing a deleted decision point without management permission
    Given a user is neither an orga nor an admin
    And the decision point is deleted
    When the user opens its detail page
    Then the user receives a not-found message and no decision point data is shown

  Scenario Outline: Viewing a deleted decision point for restoration
    Given a user is logged in with only the <role> role
    And the decision point is deleted
    When the user opens its detail page
    Then the page shows its retained history and faction XP assignments
    And it offers a restoration action

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Viewing a decision point when the system fails
    Given a user is not logged in
    When the user opens its detail page and the operation fails
    Then the user receives an error message and no partial decision point data is shown

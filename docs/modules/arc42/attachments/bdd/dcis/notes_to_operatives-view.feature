Feature: Viewing a note to operatives
  As an anonymous or logged-in user
  I want to read a public campaign rumour
  So that I can investigate informal information about the world's history

  Scenario: Viewing a note anonymously
    Given a user is not logged in
    And the note is active
    When the user opens the note detail page
    Then the page shows its title, public rumour content, and assigned factions
    And no management actions are shown

  Scenario Outline: Viewing a note with any logged-in role
    Given a user is logged in with only the <role> role
    And the note is active
    When the user opens the note detail page
    Then the page shows the same public rumour content available to anonymous users
    And edit and delete actions appear only for orga and admins

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Reading without an operative or activity registration
    Given a user has no operative and no activity registration
    And an active note is assigned to several factions
    When the user opens the note detail page
    Then the public rumour content is shown without faction membership or commander approval

  Scenario: Viewing a note that does not exist
    Given a user is not logged in
    When the user opens a note that does not exist
    Then the user receives a not-found message

  Scenario: Reading a note without revealing its decision point associations
    Given a user is not logged in
    And the public note is secretly assigned to upcoming decision points
    When the user opens the note detail page
    Then the public rumour content is shown
    And no secret decision point identifiers, links, or association metadata are shown

  Scenario: Viewing a deleted note without management permission
    Given a user is neither an orga nor an admin
    And the note is deleted
    When the user opens its detail page
    Then the user receives a not-found message and no note data is shown

  Scenario Outline: Viewing a deleted note for restoration
    Given a user is logged in with only the <role> role
    And the note is deleted
    When the user opens its detail page
    Then the page shows the retained rumour content and faction assignments
    And it offers a restoration action

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Viewing a note when the system fails
    Given a user is not logged in
    When the user opens the note detail page and the operation fails
    Then the user receives an error message and no partial note data is shown

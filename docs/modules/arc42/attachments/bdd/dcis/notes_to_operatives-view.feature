Feature: Viewing a note to operatives
  As an orga, judge, admin, handler, or commander
  I want to read a note to operatives that I may see
  So that I can investigate informal information about the world's history

  Scenario: Viewing a note anonymously
    Given a user is not logged in
    And the note is active
    When the user opens the note detail page
    Then the user is led to the home page with the notice that a login is needed

  Scenario Outline: Viewing a note as a manager
    Given a user is logged in with only the <role> role
    And the note is active
    And the note has a publish date in the future
    When the user opens the note detail page
    Then the page shows its title, content, assigned factions, and internal note
    And edit and delete actions and the assignment to further factions appear only for orga and admins

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario: Viewing a note as a handler of an assigned faction
    Given a user is logged in with only the handler role
    And the user has an active operative of a faction of the note
    And the publish date of the note has passed
    When the user opens the note detail page
    Then the page shows its title, content, and assigned factions
    And no internal note and no management actions are shown

  Scenario: Viewing a note as a handler before its publish date
    Given a user is logged in with only the handler role
    And the user has an active operative of a faction of the note
    And the publish date of the note has not passed
    When the user opens the note detail page
    Then the user is led to the home page with the notice that the page does not exist

  Scenario: Viewing a note as a handler without an operative of its factions
    Given a user is logged in with only the handler role
    And the user has no active operative of any faction of the note
    When the user opens the note detail page
    Then the user is led to the home page with the notice that the page does not exist

  Scenario: Viewing a note as a commander
    Given a user is logged in with only the commander role
    And the publish date of the note has passed
    When the user opens the note detail page
    Then the page shows its title, content, and assigned factions
    And no internal note and no management actions are shown

  Scenario: Viewing a note as a commander before its publish date
    Given a user is logged in with only the commander role
    And the publish date of the note has not passed
    When the user opens the note detail page
    Then the user is led to the home page with the notice that the page does not exist

  Scenario: Viewing a note as a user without further role
    Given a user is logged in with only the user role
    When the user opens the note detail page
    Then the user is led to the home page with the notice that the page does not exist

  Scenario: Viewing a note that does not exist
    Given a user is logged in as an orga, judge, or admin
    When the user opens a note that does not exist
    Then the user is led to the home page with the notice that the page does not exist

  Scenario: Reading a note without revealing its decision point associations
    Given a user is logged in with only the handler role
    And the user may see the note
    And the note is secretly assigned to upcoming decision points
    When the user opens the note detail page
    Then the note content is shown
    And no secret decision point identifiers, links, or association metadata are shown

  Scenario: Viewing a deleted note without management permission
    Given a user is neither an orga, a judge, nor an admin
    And the note is deleted
    When the user opens its detail page
    Then the user is led to the home page with the notice that the page does not exist

  Scenario Outline: Viewing a deleted note for restoration
    Given a user is logged in with only the <role> role
    And the note is deleted
    When the user opens its detail page
    Then the page shows the retained content and faction assignments
    And it offers a restoration action only to orga and admin users

    Examples:
      | role  |
      | orga  |
      | judge |
      | admin |

  Scenario: Viewing a note when the system fails
    Given a user is logged in as an orga, judge, or admin
    When the user opens the note detail page and the operation fails
    Then the user receives an error message and no partial note data is shown

  Scenario: Listing the reports of a note including deleted reports
    Given a user is logged in as a commander who may see the note
    And the note is answered by an active report and by a deleted report of the commander
    And the note is answered by a deleted report of another commander
    When the user lists the reports of the note including deleted entries
    Then the list shows the active report and the commander's own deleted report
    And the own deleted report shows no team and no note details
    And the deleted report of the other commander is not shown

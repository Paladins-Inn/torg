Feature: Editing a note to operatives
  As an orga or admin
  I want to edit a public campaign rumour
  So that its informal world history information stays current

  Scenario: Editing a public note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note exists as a public campaign document
    When the user saves valid changes to the note
    Then the changes are saved and remain publicly readable

  Scenario: Editing a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to edit the note
    Then access is denied and the note remains unchanged

  Scenario: Saving a note changed by another user
    Given a user is logged in
    And the user is an orga or admin
    And the saved note has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the note remains unchanged

  Scenario Outline: Changing note faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the note exists as a public campaign document
    And factions alpha and bravo exist
    When the user saves valid changes with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the note is saved with exactly those faction assignments
    And the note remains publicly readable

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Changing note faction assignments without orga or admin permission
    Given a user is logged in as a judge and is neither an orga nor an admin
    And the note has the following assigned factions:
      | faction |
      | alpha   |
    When the user replaces the note's assigned factions with the following list:
      | faction |
      | bravo   |
    Then access is denied and the note's faction assignments remain unchanged

  Scenario: Registering an operative from another faction for a note
    Given a user is logged in as the handler of an operative
    And the operative's faction is not among the note's assigned factions
    And the other participation and blocking checks pass
    When the user registers the operative for the note
    Then the registration is tentative and shows a special faction-mismatch note
    And the note's commander must explicitly approve before the operative participates

  Scenario: Approving a note registration from another faction
    Given a user is logged in as the commander of a note
    And an operative from another faction has a tentative note registration
    And the other participation and blocking checks pass
    When the commander reviews the faction-mismatch note and explicitly approves participation
    Then the registration becomes approved and the operative may participate
    And participation does not grant permission to edit the public note
    And reading the public note does not depend on registration or commander approval

  Scenario: Editing a note anonymously
    Given a user is not logged in
    When the user attempts to modify a public note
    Then authentication is required and the note remains unchanged

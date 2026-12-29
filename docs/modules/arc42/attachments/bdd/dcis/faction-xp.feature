Feature: Managing the XP balance of a faction
  As a judge, orga, or admin
  I want to set the XP balance of a faction directly
  So that corrections and awards outside a decision point are possible

  Scenario Outline: Viewing the XP balances
    Given a user is <user>
    And the factions alpha and bravo have the XP balances 13 and 5
    When the user opens the faction list or the faction details
    Then the page shows the XP balance of each faction

    Examples:
      | user                                |
      | not logged in                       |
      | logged in with only the user role   |
      | logged in with only the handler role |
      | logged in with only the commander role |
      | logged in with only the judge role  |
      | logged in with only the orga role   |
      | logged in with only the admin role  |

  Scenario: Starting a new faction with the balance 0
    Given a user is logged in as an orga or admin
    When the user creates a faction
    Then the XP balance of the faction is 0

  Scenario Outline: Setting the XP balance directly
    Given a user is logged in with only the <role> role
    And the XP balance of faction alpha is 13 and the page shows this balance
    When the user sets the balance to 20
    Then the balance of faction alpha is 20
    And the history of faction alpha has the public entry "Changed XP from 13 to 20"
    And a second submit of the same form is refused with a conflict and books nothing

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario: Setting the XP balance while a decision point books XP
    Given a user is logged in as a judge, orga, or admin
    And a rating books XP for faction alpha after the user opened the balance
    When the user sets the balance
    Then the user receives a conflict notification
    And the balance contains the XP of the rating only

  Scenario: Changing a faction while the XP balance changes
    Given a user is logged in as an orga or admin
    And a rating books XP for faction alpha while the user edits the faction
    When the user saves the changes of the faction
    Then the changes are saved without a conflict

  Scenario: Saving a balance changed by another user
    Given a user is logged in as a judge, orga, or admin
    And another user has changed the balance since the user opened it
    When the user saves the new balance
    Then the user receives a conflict notification
    And the balance of the other user stays

  Scenario Outline: Setting an invalid XP balance
    Given a user is logged in as a judge, orga, or admin
    When the user sets the balance to <invalid_data>
    Then the user receives validation errors
    And the balance and the history remain unchanged

    Examples:
      | invalid_data         |
      | no value             |
      | a non-numeric value  |
      | a decimal number     |
      | a negative number    |

  Scenario Outline: Setting the XP balance without permission
    Given a user is logged in with only the <role> role
    When the user attempts to set the XP balance of a faction
    Then access is denied and the balance remains unchanged

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario: Setting the XP balance anonymously
    Given a user is not logged in
    When the user attempts to set the XP balance of a faction
    Then authentication is required and the balance remains unchanged

  Scenario: Setting the XP balance of a faction that does not exist
    Given a user is logged in as a judge, orga, or admin
    When the user sets the XP balance of a faction that does not exist
    Then the user receives a not-found message

  Scenario: Setting the XP balance when the system fails
    Given a user is logged in as a judge, orga, or admin
    When the user sets the balance and the operation fails
    Then the user receives an error message
    And the balance and the history remain unchanged

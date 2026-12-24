Feature: Deleting a campaign decision point
  As an orga or admin
  I want to delete a decision point
  So that it no longer appears in the campaign

  Scenario Outline: Deleting a decision point successfully
    Given a user is logged in with only the <role> role
    And the decision point is active
    When the user deletes the decision point
    Then it is marked as deleted and excluded from all lists and the campaign timeline of users who may not read deleted entries
    And its data, factions, rating, and awards are retained for restoration
    And its history has the entry "Deleted decision point"

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Deleting a rated decision point books nothing
    Given a user is logged in as an orga or admin
    And the decision point is rated and the factions got XP from it
    When the user deletes the decision point
    Then the XP balances of the factions remain unchanged
    And the history of the factions has no new entry

  Scenario Outline: Deleting a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to delete a decision point
    Then access is denied and the decision point remains unchanged

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Deleting a decision point anonymously
    Given a user is not logged in
    When the user attempts to delete a decision point
    Then authentication is required and the decision point remains unchanged

  Scenario: Deleting a decision point that does not exist
    Given a user is logged in as an orga or admin
    When the user deletes a decision point that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting a decision point when the system fails
    Given a user is logged in as an orga or admin
    When the user deletes a decision point and the operation fails
    Then the user receives an error message and the decision point remains active

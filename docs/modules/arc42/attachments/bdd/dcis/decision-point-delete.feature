Feature: Deleting a campaign decision point
  As an orga or admin
  I want to delete a decision point
  So that it no longer appears in the active campaign history

  Scenario Outline: Deleting a decision point successfully
    Given a user is logged in with only the <role> role
    And the decision point is active
    When the user deletes the decision point
    Then it is marked as deleted and excluded from the public list and campaign timeline
    And its planning, deadline, rating state, history, and faction XP assignments are retained for restoration
    And its mission and secret note associations are retained without public disclosure

    Examples:
      | role  |
      | orga  |
      | admin |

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

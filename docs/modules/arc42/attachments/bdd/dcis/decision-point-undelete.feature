Feature: Undeleting a campaign decision point
  As an orga or admin
  I want to restore a deleted decision point
  So that its world history event is available again

  Scenario Outline: Undeleting a decision point successfully
    Given a user is logged in with only the <role> role
    And the decision point is deleted
    When the user undeletes the decision point
    Then it is active and visible again according to its state
    And its rating and awards are unchanged
    And its history has the entry "Restored decision point"

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Undeleting a rated decision point books nothing
    Given a user is logged in as an orga or admin
    And the decision point is rated and deleted
    When the user undeletes the decision point
    Then the XP balances of the factions remain unchanged
    And the history of the factions has no new entry

  Scenario Outline: Undeleting a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to undelete a decision point
    Then access is denied and the decision point remains deleted

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Undeleting a decision point anonymously
    Given a user is not logged in
    When the user attempts to undelete a decision point
    Then authentication is required and the decision point remains deleted

  Scenario: Undeleting a decision point that does not exist
    Given a user is logged in as an orga or admin
    When the user undeletes a decision point that does not exist
    Then the user receives an error stating that the decision point does not exist

  Scenario: Undeleting a decision point when the system fails
    Given a user is logged in as an orga or admin
    And the decision point is deleted
    When the user undeletes the decision point and the operation fails
    Then the user receives an error message and the decision point remains deleted

Feature: Approving participation across factions
  As the commander of a briefing or report
  I want to see a special faction-mismatch note before approving an operative
  So that I explicitly decide whether an operative from another faction may participate

  Scenario Outline: Approving an operative from another faction
    Given a user is logged in as the commander of the <activity>
    And an operative from another faction has a tentative registration for the <activity>
    And the other registration and blocking rules permit approval
    When the commander reviews the registration
    Then a special note identifies the operative's faction
    And the confirmation asks the commander to acknowledge the faction mismatch explicitly
    When the commander explicitly approves participation despite the faction mismatch
    Then the registration becomes approved
    And the operative may participate without changing faction

    Examples:
      | activity           |
      | briefing           |
      | report             |

  Scenario: Leaving a mismatched registration unapproved
    Given an operative from another faction has a tentative activity registration
    When the commander does not approve the registration
    Then the registration remains tentative
    And the operative cannot participate

  Scenario: Approving without the faction-mismatch note
    Given a user is logged in as the commander of an activity
    And an operative from another faction has a tentative registration
    When the user attempts to approve without acknowledging the faction mismatch
    Then approval is rejected with an error that names the faction of the operative and the faction of the activity
    And the registration remains tentative

  Scenario: Approving a mismatched registration without being its commander
    Given a user is logged in
    And the user is not the commander of the activity, even if the user is an orga, a judge, or an admin
    When the user attempts to approve an operative's mismatched registration
    Then access is denied and the registration remains tentative

  Scenario: Approving a mismatched registration when the system fails
    Given a user is logged in as the commander of an activity
    And the user has reviewed the faction-mismatch note
    When the user approves the registration and the operation fails
    Then the user receives an error message and the registration remains tentative

  Scenario Outline: Rechecking restrictions before cross-faction approval
    Given a user is logged in as the commander of the <activity>
    And an operative from another faction has a tentative registration
    And the user has reviewed the faction-mismatch note
    And the following participation restriction now applies:
      | restriction   |
      | <restriction> |
    When the commander explicitly approves the registration
    Then the commander receives a blocked-registration error
    And the registration remains tentative

    Examples:
      | activity           | restriction                    |
      | briefing           | inactive user profile          |
      | briefing           | user profile blacklist         |
      | briefing           | arbitration-blocklist          |
      | briefing           | briefing-specific handler block |
      | report             | user profile blacklist         |
      | report             | arbitration-blocklist          |

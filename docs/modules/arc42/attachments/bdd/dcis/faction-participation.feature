Feature: Registering operatives for faction activities
  As the handler of an operative
  I want to register my operative for briefings or reports
  So that participation follows the faction and commander approval rules

  Scenario: Registering an operative for a briefing of its faction
    Given a user is logged in as the handler of an operative
    And the operative and briefing belong to the same faction
    And the user meets the existing registration and blocking rules
    When the user registers the operative for the briefing
    Then the operative receives a tentative registration for the briefing

  Scenario: Joining a report of the operative's faction
    Given a user is logged in as the handler of an operative
    And the operative and report belong to the same faction
    And the user meets the existing report participation rules
    When the user joins the operative to the report
    Then the operative is recorded as an operator in the report

  Scenario Outline: Registering an operative for an activity of another faction
    Given a user is logged in as the handler of an operative
    And the operative belongs to a faction not assigned to the <activity>
    And the user meets the other registration and blocking rules
    When the user registers the operative for the <activity>
    Then the registration is tentative
    And a special note states that the operative belongs to another faction
    And the operative cannot participate until the activity's commander approves the registration
    And neither the operative's faction nor the activity's faction assignments change

    Examples:
      | activity           |
      | briefing           |
      | report             |

  Scenario: Registering another handler's operative without permission
    Given a user is logged in
    And the user is not the handler of the operative
    When the user attempts to register the operative for an activity of another faction
    Then access is denied and no registration is created

  Scenario: Joining an activity without an operative faction
    Given a user is logged in as the handler of an operative
    And the operative does not belong to a faction
    When the user attempts to join the operative to a briefing or report
    Then the user receives a faction-assignment error and no participation is recorded

  Scenario Outline: Registering across factions while a restriction applies
    Given a user is logged in as the handler of an operative
    And the operative's faction is not assigned to the <activity>
    And the following participation restriction applies:
      | restriction   |
      | <restriction> |
    When the user registers the operative for the <activity>
    Then the user receives a blocked-registration error and no registration is created

    Examples:
      | activity           | restriction                    |
      | briefing           | inactive user profile          |
      | briefing           | user profile blacklist         |
      | briefing           | arbitration-blocklist          |
      | briefing           | briefing-specific handler block |
      | report             | user profile blacklist         |
      | report             | arbitration-blocklist          |

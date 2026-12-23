Feature: Undeleting an operative
  As handler, judge, or admin
  I want to undelete an operative
  So that the operative is active again and can be used for new operations

  @planned
  Scenario: Undeleting an operative as handler successfully
    Given A user is logged in
    And the user is a handler of the operative
    When The user undeletes the operative
    Then The operative is marked as active and can be used for new operations again

  @planned
  Scenario: Undeleting an operative as judge or admin successfully
    Given A user is logged in
    And the user is a judge or admin
    When The user undeletes the operative
    Then The operative is marked as active and can be used for new operations again

  @planned
  Scenario: Undeleting an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is not a handler of this operative, judge, or admin
    When The user attempts to undelete the operative
    Then The undelete operation fails due to insufficient permissions

  @planned
  Scenario: Undeleting an operative fails due to a system error
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user attempts to undelete the operative
    And The undelete operation fails due to a system error
    Then An error message is returned to the user

  @planned
  Scenario: Undeleting an operative fails due to the operative not existing
    Given A user is logged in
    And the user is a handler of this operative, judge, or admin
    When The user attempts to undelete an operative that does not exist
    Then An error message is returned to the user indicating that the operative does not exist

Feature: create an operative
  As handler
  I want to create an operative
  So that the operative can be used for new operations

  Scenario: Creating an operative as handler successfully
    Given A user is logged in
    And there is no operative with the same name in the same fraction
    And there is no operative with the same id
    And the operator data is valid
    When The user creates the operative
    Then The operative is created and can be used for new operations

  Scenario: Creating an operative fails due to insufficient permissions
    Given A user is not logged in
    When The user attempts to create the operative
    Then An error message is returned to the user indicating that the user is not logged in

  Scenario: Creating an operative fails due to a system error
    Given A user is logged in
    When The user attempts to create the operative
    And The create operation fails due to a system error
    Then An error message is returned to the user
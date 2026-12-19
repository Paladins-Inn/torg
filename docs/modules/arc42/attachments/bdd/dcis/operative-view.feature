Feature: Viewing the detail data of an operative
  As an user
  I want to view the detail data of an operative
  So that I can see the data of an operative

  Scenario: View the detail data of an operative successfully
    Given A user is logged in
    When The user views the detail data of an operative
    Then The public detail data of the operative

  Scenario: View the detail data of an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is not a handler of this operative, judge, or admin
    When The user attempts to view the detail data of an operative
    Then the user will be redirected to the edit page for this operative

  Scenario: View the detail data of an operative when not logged in
    Given A user is not logged in
    When The user attempts to view the detail data of an operative
    And the operative is marked as being publicly visible
    Then The public detail data of the operative is displayed

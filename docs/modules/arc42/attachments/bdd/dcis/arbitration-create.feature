Feature: Creating an arbitration
  As a user involved in a conflict
  I want to request an arbitration
  So that a judge can decide the conflict

  Scenario: The handler of an operator challenges the debrief or report of a commander
    Given a user is logged in
    And the user is a handler of an operator
    And the operator is part of a debrief or report
    When the user challenges the debrief or report of a commander
    Then an arbitration is created
    And the commander is part of the arbitration

  Scenario: User challenges a judge
    Given a user is logged in
    And the user is part of an arbitration
    When the user challenges the judge of the arbitration
    Then an arbitration is created
    And the judge is part of the arbitration

  Scenario: User challenges a judge managed blocklist entry
    Given a user is logged in
    And the user is on the judge managed blocklist of an arbitration
    When the user challenges the judge managed blocklist entry of the arbitration
    Then an arbitration is created
    And the other user on the blocklist is part of the arbitration
    And the judge is part of the arbitration
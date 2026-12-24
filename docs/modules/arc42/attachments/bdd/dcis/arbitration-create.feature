Feature: Creating an arbitration
  As a user involved in a conflict or an orga managing the campaign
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

  Scenario Outline: Starting any available arbitration type as an orga
    Given a user is logged in with only the orga role
    And the <target> exists
    And an eligible judge is available and the other creation checks pass
    And the user is not an operator, owner, or party involved in the conflict
    When the user starts an arbitration about the <target>
    Then an arbitration is created for that target
    And the affected users and any challenged commander or judge are its parties
    And the normal judge assignment and eligibility checks still apply

    Examples:
      | target                      |
      | debrief                     |
      | report                      |
      | judge of an arbitration     |
      | arbitration-blocklist entry |

  Scenario: Starting an arbitration anonymously
    Given a user is not logged in
    When the user attempts to start an arbitration
    Then authentication is required and no arbitration is created

  Scenario: Starting an arbitration about an unknown target as an orga
    Given a user is logged in with only the orga role
    When the user starts an arbitration about a target that does not exist
    Then the user receives a not-found message and no arbitration is created

  Scenario: Starting an arbitration as an orga when the system fails
    Given a user is logged in with only the orga role
    When the user starts an arbitration and the operation fails
    Then the user receives an error message and no partial arbitration is saved

  Scenario: User challenges a judge managed blocklist entry
    Given a user is logged in
    And the user is on the judge managed blocklist of an arbitration
    When the user challenges the judge managed blocklist entry of the arbitration
    Then an arbitration is created
    And the other user on the blocklist is part of the arbitration
    And the judge is part of the arbitration

  Scenario: Starting an arbitration about a subject the user is not involved in
    Given a user is logged in without the orga role
    And the user is not involved in the debrief, report, arbitration, or blocklist entry
    When the user attempts to start an arbitration about it
    Then the user receives the same not-found message as for a subject that does not exist

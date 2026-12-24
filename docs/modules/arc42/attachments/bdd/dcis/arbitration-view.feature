Feature: Viewing an arbitration
  As a party to an arbitration, judge, or admin
  I want to view an arbitration
  So that I can follow the conflict and its decision

  Scenario: Viewing an arbitration successfully
    Given a user is logged in
    And the user is part of the arbitration, started it, or is a judge or admin
    When the user opens the arbitration detail page
    Then the page shows the arbitration data
    And edit actions appear only if the user is the preceding judge or an admin

  Scenario: Viewing an arbitration without permission
    Given a user is logged in
    And the user is not part of the arbitration, did not start it, and is not a judge or admin
    When the user opens the arbitration detail page
    Then access is denied and no arbitration data is shown

  Scenario: Viewing an arbitration that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user opens an arbitration that does not exist
    Then the user receives a not-found message

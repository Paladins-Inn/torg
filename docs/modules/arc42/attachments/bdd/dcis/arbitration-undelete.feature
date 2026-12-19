Feature: Undeleting an arbitration
  As the preceding judge or an admin
  I want to restore a deleted arbitration
  So that its handling can continue

  Scenario: Undeleting an arbitration successfully
    Given a user is logged in
    And the user is the preceding judge of the arbitration or is an admin
    And the arbitration is deleted
    When the user undeletes the arbitration
    Then the arbitration is active again and appears in the permitted active list

  Scenario: Undeleting an arbitration without permission
    Given a user is logged in
    And the user is not the preceding judge of the arbitration or an admin
    When the user attempts to undelete the arbitration
    Then access is denied and the arbitration remains unchanged

  Scenario: Undeleting an arbitration that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user undeletes an arbitration that does not exist
    Then the user receives an error stating that the arbitration does not exist

  Scenario: Undeleting an arbitration when the system fails
    Given a user is logged in
    And the user is the preceding judge of the arbitration or is an admin
    And the arbitration is deleted
    When the user undeletes the arbitration and the operation fails
    Then the user receives an error message and the arbitration remains deleted

Feature: Deleting an arbitration
  As the preceding judge or an admin
  I want to conclude or delete an arbitration
  So that it is no longer active

  Scenario: Concluding an arbitration as preceding judge
    Given a user is logged in
    And the user is the preceding judge of the arbitration
    When the user records the judgment of the arbitration
    Then the arbitration is marked as concluded
    And it is excluded from the active arbitration list

  Scenario: Deleting an arbitration successfully as admin
    Given a user is logged in
    And the user is an admin
    When the user deletes the arbitration
    Then the arbitration is marked as deleted
    And it is excluded from the active arbitration list

  Scenario: Deleting an arbitration without permission
    Given a user is logged in
    And the user is not an admin
    When the user attempts to delete the arbitration
    Then access is denied and the arbitration remains unchanged

  Scenario: Deleting an arbitration that does not exist
    Given a user is logged in
    And the user is an admin
    When the user deletes an arbitration that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting an arbitration when the system fails
    Given a user is logged in
    And the user is an admin
    When the user deletes the arbitration and the operation fails
    Then the user receives an error message and the arbitration remains unchanged

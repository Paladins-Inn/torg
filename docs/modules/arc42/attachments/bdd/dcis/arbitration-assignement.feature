Feature: Assigning a preceding judge to an arbitration
  As a party in the arbitration
  I want to have a judge assigned to the arbitration
  So the arbitration can move on.

  Scenario: Assigning a preceding judge successfully
    Given a user is logged in
    And the user is an admin
    And there is no preceding judge assigned to the arbitration
    And the judge to be assigned is not on the blocklist of any party of this arbitration
    And the judge to be assigned is not on the arbitration-blocklist of any other arbitration that is still active
    And the judge is not party of the arbitration
    When the user assigns a judge to the arbitration
    Then the arbitration is updated with the new preceding judge

  Scenario: Assigning a preceding judge with conflicts
    Given a user is logged in
    And the user is an admin
    And there is no preceding judge assigned to the arbitration
    And the user assigns a judge to the arbitration
    When the assigned judge is on the blocklist or arbitration-blocklist of any party of this arbitration or is party of the arbitration
    Then the user receives a conflict notification that this judge is barred from this arbitration without giving any further information

  Scenario: Assigning a preceding judge without permission
    Given a user is logged in
    And the user is not an admin
    When the user attempts to assign a preceding judge to the arbitration
    Then access is denied and the arbitration remains unchanged

  Scenario: Assigning a preceding judge when the system fails
    Given a user is logged in
    And the user is an admin
    When the user assigns a preceding judge and the operation fails
    Then the user receives an error message and the arbitration remains unchanged

  Scenario: Automatic assignement of a judge when the arbitration is created
    Given a new arbitration is created
    And all conflicting judges are removed from the list of judges
    When the arbitration is created
    Then the judge with the least number of active arbitrations (in case of a tie a random judge) is assigned as preceding judge

  Scenario: Reassigning the arbitrations of a judge who resigns
    Given a judge presides over one or more active arbitrations
    When the judge resigns the judge role or loses it
    Then every such arbitration loses the judge as preceding judge
    And all conflicting judges are removed from the list of judges
    And the judge with the least number of active arbitrations (in case of a tie a random judge) is assigned as preceding judge
    And the history of each arbitration records the change of the preceding judge

  Scenario: Reassigning the arbitrations of a resigning judge when no judge is available
    Given a judge presides over an active arbitration
    And no other judge is free of conflicts with the parties of the arbitration
    When the judge resigns the judge role or loses it
    Then the arbitration has no preceding judge anymore
    And the history of the arbitration records an error message that no judge could be assigned

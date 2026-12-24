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
    When the assigned judge is on the blacklist of a party, has a party on their own blacklist, forms a pair with a party on the arbitration-blocklist of an active arbitration, or is party of the arbitration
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
    Then the judge who has gone longest without an assignment (in case of a tie the judge with the smaller profile ID) is assigned as preceding judge

  Scenario: Reassigning the arbitrations of a judge who resigns
    Given a judge presides over one or more active arbitrations
    When the judge resigns the judge role or loses it
    Then every such arbitration loses the judge as preceding judge
    And all conflicting judges are removed from the list of judges
    And the judge who has gone longest without an assignment (in case of a tie the judge with the smaller profile ID) is assigned as preceding judge
    And the former judge never gets the arbitration back
    And the history of each arbitration records the change of the preceding judge

  Scenario: Reassigning the arbitrations of a resigning judge when no judge is available
    Given a judge presides over an active arbitration
    And no other judge is free of conflicts with the parties of the arbitration
    When the judge resigns the judge role or loses it
    Then the arbitration has no preceding judge anymore
    And the history of the arbitration records an error message that no judge could be assigned

  Scenario: Creating an arbitration when no judge is available
    Given no judge is free of conflicts with the parties of a new arbitration
    When the arbitration is created
    Then the arbitration has no preceding judge
    And the history of the arbitration records an error message that no judge could be assigned
    And an admin assigns a judge by hand

  Scenario: Every assignment counts for the order of the judges
    Given a judge was assigned to an arbitration by an admin, or to an arbitration that is deleted or concluded now
    When the automatic assignment chooses the judge of a new arbitration
    Then that assignment counts as the last assignment of the judge
    And judges who were never assigned come first

  Scenario: Replacing a judge who becomes barred by a change of the parties
    Given a judge presides over an active arbitration
    When the preceding judge or an admin changes the parties so that the judge is barred
    Then the arbitration loses the judge as preceding judge
    And the history of the arbitration records the removal without naming the conflict
    And the automatic assignment gives the arbitration another judge

  Scenario: Putting the preceding judge on their own blacklist
    Given a user is a party of an active arbitration
    And a judge presides over the arbitration
    When the user puts the judge on the blacklist of the own profile
    Then the judge stays the preceding judge of the arbitration
    And the history of the arbitration records the new blacklist entry of the party
    And the user sees a notification that the assignment of the judge stays

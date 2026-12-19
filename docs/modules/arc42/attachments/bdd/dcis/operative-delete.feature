Feature: deleting an operative
  As handler, judge, or admin
  I want to delete an operative
  So that the operative is not active anymore and cannot be used for new operations
  
  Scenario: Deleting an operative as handler successfully
    Given A user is logged in
    And the user is a handler of the operative
    When The user deletes the operative
    Then The operative is is marked as deleted and cannot be used for new operations anymore
    
  Scenario: Deleting an operative as judge or admin successfully
    Given A user is logged in
    And the user is a judge or admin
    When The user deletes the operative
    Then The operative is marked as deleted and cannot be used for new operations anymore
    
  Scenario: Deleting an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is not a handler of this operative, judge, or admin
    When The user attempts to delete the operative
    Then The delete operation fails due to insufficient permissions
    
  Scenario: Deleting an operative fails due to a system error
    Given A user is logged in
    And the user is a handler, judge, or admin
    When The user attempts to delete the operative
    And The delete operation fails due to a system error
    Then An error message is returned to the user
    
  Scenario: Deleting an operative fails due to the operative not existing
    Given A user is logged in
    And the user is a handler of this operative, judge, or admin
    When The user attempts to delete an operative that does not exist
    Then The system behaves as if the operation was successful
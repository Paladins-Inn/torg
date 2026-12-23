Feature: Deleting a briefing
  As the commander of a briefing, orga, judge, or admin
  I want to delete a briefing
  So that it is no longer offered to participants

  Scenario: Deleting a briefing successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user deletes the briefing
    Then the briefing is marked as deleted
    And it is excluded from the active list and calendar

  Scenario: Deleting a briefing without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user attempts to delete the briefing
    Then access is denied and the briefing remains unchanged

  Scenario: Deleting a briefing that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes a briefing that does not exist
    Then nothing changes
    And the user is led to the home page with the notification that the page does not exist

  Scenario: Deleting a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user deletes the briefing and the operation fails
    Then the user receives an error message and the briefing remains unchanged

  Scenario: Leaving a deleted briefing as its commander
    Given a user is logged in
    And the user is the commander of the briefing
    When the user deletes the briefing
    Then the user is led to the list of briefings
    And the browser does not open the deleted briefing

  Scenario: Staying on a deleted briefing as a manager
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user deletes the briefing
    Then the user is led to the deleted briefing, which offers the restore

Feature: Editing a debrief
  As the commander of a briefing, orga, judge, or admin
  I want to edit a debrief
  So that the recorded mission outcome is accurate

  Scenario: Editing a debrief successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user saves valid changes to the debrief
    Then the changes are saved
    And the debrief's faction remains derived from its briefing

  Scenario: Editing a debrief without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    When the user opens or submits the edit form of the debrief
    Then access is denied and the debrief remains unchanged

  Scenario: Saving a debrief changed by another user
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    And the saved debrief has changed since the user opened it
    When the user saves their changes
    Then the user receives the error page "Conflict", which asks the user to open the page again
    And the changes of the user are not saved

  Scenario: Editing a debrief when the system fails
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the debrief remains unchanged

  Scenario: Attempting to assign a debrief's faction independently
    Given a user is logged in as the commander of the briefing
    And the debrief belongs to a briefing with faction alpha
    When the user saves the debrief together with faction bravo
    Then the form offers no faction field and the DCIS ignores the faction bravo
    And the debrief keeps the faction alpha of its briefing

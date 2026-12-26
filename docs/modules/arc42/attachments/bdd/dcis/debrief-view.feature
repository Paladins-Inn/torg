Feature: Viewing a debrief
  As the commander of a briefing, a handler of an operative in it, an orga, a judge, or an admin
  I want to view a debrief
  So that I can review the mission outcome

  Scenario: Viewing a debrief successfully
    Given a user is logged in
    And the user is the commander of the briefing, handles an operative with a confirmed registration for it, or is an orga, judge, or admin
    When the user opens the debrief detail page
    Then the page shows the debrief data, the debriefs of the operatives that the user may see, and the related briefing
    And the page offers actions to edit the debrief only to the commander of the briefing or an orga, judge, or admin

  Scenario: Viewing a non-public debrief without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    And the user handles no operative with a confirmed registration for the briefing
    When the user opens the debrief detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no debrief data is shown

  Scenario: Viewing a debrief that does not exist
    Given a user is logged in
    When the user opens a debrief that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Viewing a deleted debrief as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the debrief is deleted
    When the user opens the debrief detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no debrief data is shown

  Scenario: Viewing a debrief anonymously
    Given a user is not logged in
    When the user opens the debrief detail page
    Then the user is led to the home page with the notification that a login is needed

  Scenario: Viewing only the personal ratings of the own operatives
    Given a user is logged in as a handler
    And the user is neither the commander of the briefing, an orga, a judge, nor an admin
    And the debrief rates a confirmed operative of the user and a confirmed operative of another handler
    When the user opens the debrief detail page
    Then the page shows the success level and the text of the operative of the user
    And the page shows no rating of the operative of the other handler

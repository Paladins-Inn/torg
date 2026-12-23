Feature: Inheriting a briefing's faction in a debrief
  As the commander of a briefing
  I want its debrief to inherit the briefing's faction
  So that the mission outcome is recorded for the correct faction

  Scenario: Creating a debrief with its briefing's faction
    Given a user is logged in as the commander of a briefing
    And the briefing belongs to one faction
    And its mission is assigned to several factions
    When the user creates the debrief for that briefing
    Then the debrief has the same faction as its briefing
    And no separate faction selection is required

  Scenario: Attempting to override the inherited faction
    Given a user is logged in as the commander of a briefing
    When the user submits a valid debrief together with a faction different from the briefing's faction
    Then the DCIS ignores that faction and the debrief keeps the faction of its briefing

  Scenario: Creating a debrief without a related briefing
    Given a user is logged in as a commander
    When the user opens the debrief form of a briefing that does not exist or that the user may not see
    Then the user is led to the home page with the notification that the page does not exist

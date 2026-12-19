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
    When the user submits a debrief with a faction different from the briefing's faction
    Then the user receives validation errors and no debrief is created

  Scenario: Creating a debrief without a related briefing
    Given a user is logged in as a commander
    When the user creates a debrief without identifying its briefing
    Then the user receives validation errors and no debrief is created

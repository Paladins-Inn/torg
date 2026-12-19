Feature: Unregistering an operative from a faction
  As the handler of an operative
  I want to unregister my operative from its faction
  So that the operative no longer belongs to that faction

  Scenario: Unregistering an operative from a faction successfully
    Given a user is logged in as the handler of an operative
    And the operative belongs to a faction
    When the user unregisters the operative from the faction
    Then the operative no longer belongs to a faction
    And the operative cannot make new registrations for briefings, notes to operatives, or reports without a faction

  Scenario: Unregistering another handler's operative without permission
    Given a user is logged in
    And the user is not the handler of the operative
    When the user attempts to unregister the operative from its faction
    Then access is denied and the operative remains unchanged

  Scenario: Unregistering an operative with approved briefing registrations
    Given a user is logged in as the handler of an operative
    And the operative has approved registrations for several briefings
    When the user unregisters the operative from its faction
    Then the operative no longer belongs to a faction
    And each existing briefing registration becomes tentative
    And each briefing's commander must approve that registration before further participation

  Scenario: Unregistering an operative when the system fails
    Given a user is logged in as the handler of an operative
    And the operative belongs to a faction
    When the user unregisters the operative and the operation fails
    Then the user receives an error message and the operative's faction remains unchanged

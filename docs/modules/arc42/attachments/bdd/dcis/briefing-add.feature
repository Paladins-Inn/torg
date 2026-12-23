Feature: Adding an operative to a briefing
  As the commander of a briefing, orga, judge, or admin
  I want to add an operative directly to the team
  So that I can fill reserved places without a registration

  Scenario: Adding an operative as the commander
    Given a user is logged in as the commander of the briefing
    And the briefing has one reserved place and an open place
    When the user adds an operative of the faction of the briefing
    Then the operative is a confirmed participant
    And the briefing has no reserved place any more
    And the history of the briefing reads "Added operative" with the operative

  Scenario: Adding an operative without a reserved place
    Given a user is logged in as the commander of the briefing
    And the briefing has no reserved place and one open place
    When the user adds an operative
    Then the operative is a confirmed participant
    And the briefing has no open place any more

  Scenario: Adding an operative of another faction
    Given a user is logged in as the commander of the briefing
    When the user adds an operative of another faction
    Then the operative is a confirmed participant

  Scenario: Adding an operative of another faction as a manager
    Given a user is logged in as an orga, judge, or admin who does not command the briefing
    When the user adds an operative of another faction
    Then access is denied and the team remains unchanged

  Scenario: Adding an operative as a manager
    Given a user is logged in as an orga, judge, or admin
    When the user adds an operative of the faction of the briefing
    Then the operative is a confirmed participant

  Scenario: Adding an operative without permission
    Given a user is logged in
    And the user is neither the commander of the briefing nor an orga, judge, or admin
    When the user attempts to add an operative
    Then access is denied and the team remains unchanged

  Scenario: Adding an operative to a full briefing
    Given a user is logged in as the commander of the briefing
    And the briefing has no reserved place and no open place
    When the user adds an operative
    Then the user receives the violation that the briefing has no open place
    And the team remains unchanged

  Scenario: Adding a retired operative
    Given a user is logged in as the commander of the briefing
    When the user adds a retired operative
    Then the user receives a validation error and the team remains unchanged

  Scenario: Offering the operatives that can be added
    Given a user is logged in as the commander of the briefing
    When the user opens the briefing
    Then the picker offers the operatives of the faction that are not confirmed participants yet
    And a user that may not edit the briefing sees no picker

  Scenario: Registering for a full briefing
    Given a user is logged in as the handler of an operative
    And the briefing has no open place
    When the user registers the operative for the briefing
    Then the user receives the violation that the briefing has no open place
    And the registration is not created

  Scenario: Confirming a registration for a full briefing
    Given a user is logged in as the commander of the briefing
    And the briefing has no open place
    And an operative has a tentative registration
    When the user confirms the registration
    Then the user receives the violation that the briefing has no open place
    And the registration stays tentative

  Scenario: Open places count confirmed participants only
    Given a briefing seeks 5 operatives and reserves 1 place
    And two operatives are confirmed and one is tentative
    Then the briefing shows 2 open places

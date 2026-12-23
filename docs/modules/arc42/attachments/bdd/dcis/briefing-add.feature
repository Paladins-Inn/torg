Feature: Adding an operative to a briefing
  As the commander of a briefing, judge, or admin
  I want to add an operative directly to the team
  So that I can fill reserved places without waiting for a registration of the handler

  Scenario: Adding an operative as the commander
    Given a user is logged in as the commander of the briefing
    And the briefing has one reserved place and an open place
    And the operative has no registration for the briefing
    When the user adds an operative of the faction of the briefing
    Then the operative is tentatively registered with the consent of the commander
    And the registration waits for the consent of the handler of the operative
    And the briefing has no reserved place any more, also while the registration waits
    And the history of the briefing reads "Added operative" with the operative

  Scenario: Adding an operative that its handler registered
    Given a user is logged in as the commander of the briefing
    And the briefing has no reserved place and one open place
    And the handler of the operative registered it tentatively for the briefing
    When the user adds the operative
    Then the operative is a confirmed participant, because both consents are given
    And the briefing has no open place any more

  Scenario: Adding the own operative as the commander
    Given a user is logged in as the commander of the briefing and the handler of the operative
    When the user adds the operative
    Then the operative is a confirmed participant, because both consents are given

  Scenario: Adding an operative with a declined registration
    Given a user is logged in as the commander of the briefing
    And the registration of the operative is declined
    When the user adds the operative
    Then the operative is tentatively registered anew with the consent of the commander only

  Scenario: Adding an operative of another faction
    Given a user is logged in as the commander of the briefing
    When the user adds an operative of another faction and acknowledges the faction mismatch
    Then the operative is tentatively registered with the consent of the commander
    And the handler of the operative confirms the registration with the acknowledgement of the mismatch
    When the user adds an operative of another faction without acknowledging the faction mismatch
    Then the user receives the violation that the mismatch must be approved explicitly and the team remains unchanged

  Scenario Outline: Adding an operative of another faction as an orga, judge, or admin
    Given a user is logged in as an <role> who does not command the briefing
    When the user adds an operative of another faction and acknowledges the faction mismatch
    Then <result>

    Examples:
      | role  | result                                                  |
      | judge | the operative is a confirmed participant                |
      | admin | the operative is a confirmed participant                |
      | orga  | access is denied and the team remains unchanged         |

  Scenario: A used reserved place stays used after a decline or a removal
    Given the commander added an operative and the addition used up a reserved place
    When the handler declines or removes the registration
    Then the reserved place stays used up

  Scenario: Adding an operative as a judge or an admin
    Given a user is logged in as a judge or an admin
    When the user adds an operative of the faction of the briefing
    Then the operative is a confirmed participant

  Scenario: Adding an operative as an orga
    Given a user is logged in as an orga who does not command the briefing
    When the user attempts to add an operative
    Then access is denied and the team remains unchanged, because an orga never confirms a registration

  Scenario: Adding an operative without permission
    Given a user is logged in
    And the user is neither the commander of the briefing nor a judge or an admin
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
    Then the picker offers the operatives of the faction of the briefing that are not confirmed participants yet
    And after them the operatives of the other factions, grouped by faction
    And the form offers the acknowledgement of the faction mismatch when operatives of other factions are offered
    And a user who is neither the commander of the briefing nor a judge or an admin sees no picker

  Scenario: Registering for a full briefing
    Given a user is logged in as the handler of an operative
    And the briefing has no open place
    When the user registers the operative for the briefing
    Then the user receives the violation that the briefing has no open place
    And the registration is not created

  Scenario: Confirming a registration for a full briefing
    Given a user is logged in as the commander of the briefing
    And the briefing has no open place
    And an operative has a tentative registration of its handler
    When the user confirms the registration
    Then the user receives the violation that the briefing has no open place
    And the registration stays tentative

  Scenario: Open places count confirmed participants only
    Given a briefing seeks 5 operatives and reserves 1 place
    And two operatives are confirmed and one is tentative
    Then the briefing shows 2 open places

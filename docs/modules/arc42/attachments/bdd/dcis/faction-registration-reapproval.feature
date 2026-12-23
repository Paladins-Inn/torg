Feature: Reapproving briefing registrations after a faction transfer
  As the commander of a briefing
  I want to approve an operative's registration again after a faction transfer
  So that I decide whether the operative may still participate

  Scenario: Making an approved registration tentative after a transfer
    Given an operative has an approved registration for a briefing of its faction
    When its handler transfers the operative to another faction
    Then the registration becomes tentative
    And the previous commander approval no longer authorises participation
    And the registration awaits approval by the briefing's commander

  Scenario: Reapproving an existing registration despite a faction mismatch
    Given a user is logged in as the commander of a briefing
    And an operative's existing registration became tentative after a faction transfer
    And the operative now belongs to a different faction from the briefing
    And the existing registration and blocking rules permit approval
    When the commander reviews that registration
    Then a special note identifies the operative's faction and the briefing's faction
    When the commander explicitly approves that registration again despite the faction mismatch
    Then the registration becomes approved despite the faction mismatch
    And the operative may participate in that briefing

  Scenario: Reapproving a registration without being its commander
    Given a user is logged in
    And the user is neither the commander of the briefing, nor a judge, nor an admin
    And an operative's registration became tentative after a faction transfer
    When the user attempts to approve the registration
    Then access is denied and the registration remains tentative

  Scenario: Returning to the original faction without commander approval
    Given an operative's registration became tentative after a faction transfer
    When its handler transfers the operative back to the briefing's faction
    Then the registration remains tentative
    And the briefing's commander must approve it again

  Scenario: Creating a new mismatched registration after a transfer
    Given an operative belongs to a different faction from a briefing
    And the operative has no existing registration for that briefing
    When its handler registers the operative for the briefing
    Then the new registration is tentative
    And a special note states that the operative belongs to another faction
    And the briefing's commander must explicitly approve participation despite the faction mismatch

  Scenario: Reapproving a registration when the system fails
    Given a user is logged in as the commander of a briefing
    And an operative's registration became tentative after a faction transfer
    And the commander has reviewed any faction-mismatch note
    When the commander approves the registration and the operation fails
    Then the commander receives an error message and the registration remains tentative

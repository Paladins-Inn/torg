Feature: Preview a draft with simulated ownership
  As an editor
  I want to see a draft as readers with chosen ownership would see it
  So that I check the censoring before saving

  Scenario: Previewing with the free tier
    Given A draft with a conditional block exists
    When The editor previews it with no ownership
    Then The block is censored

  Scenario: Previewing with simulated ownership
    Given The editor selects a publication that the draft assigns or names in a condition
    When The editor previews it
    Then The block is visible
    And The output equals the real reader output for that role

  Scenario: Preview has no side effects
    Given The editor previews a draft
    When The preview ends
    Then The security context, the saved data, URLs, and caches are unchanged

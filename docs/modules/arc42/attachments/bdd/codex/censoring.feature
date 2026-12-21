Feature: Censor ownership-dependent passages
  As a reader
  I want to see only the passages my ownership grants
  So that the content of products I do not own stays protected

  Scenario: The same markup renders differently for two ownership states
    Given A text contains a conditional block for a product
    When It is rendered for an anonymous reader
    And It is rendered for an owner of the product
    Then The anonymous output lacks the block
    And The owner output contains the block

  Scenario: Ownership comes from the security context only
    Given A reader signs in with OIDC, an API key, or not at all
    When The text is rendered
    Then Only the ROLE_<codex-id> authorities of the security context decide

  Scenario: Rendered output is sanitised
    Given A text contains raw HTML with a script
    When It is rendered
    Then The script is removed before the output is cached

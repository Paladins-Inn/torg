Feature: Read an article
  As a reader
  I want to read the articles of the Codex
  So that I learn about the rules, the setting, and the Codex itself

  Scenario: Reading a public article as anonymous reader
    Given No user is signed in
    When The reader opens an article
    Then The article is shown
    And Passages of unowned products are censored

  Scenario: Reading an article as owner shows more
    Given A reader owns the product a passage is bound to
    When The reader opens the same article
    Then The passage of the owned product is visible

  Scenario: Reading an article without a variant in the language of the session
    Given An article has no variant in the language of the session
    When The reader opens it
    Then The English variant is shown
    And A note says that the article is not available in the language of the session

  Scenario: Reading an unknown article
    Given No article with the requested slug exists
    When The reader opens it
    Then The not-found page is returned with status 404

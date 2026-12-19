Feature: Listing internal notes for an operative
  As an orga or admin
  I want to list an operative's internal notes
  So that I can review the recorded information

  Scenario: Listing internal notes successfully
    Given a user is logged in
    And the user is an orga or admin
    And the operative exists in the selected faction
    When the user requests the operative's note list
    Then the list contains only active internal notes for that operative
    And permitted edit and state-change actions are available

  Scenario: Listing internal notes without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user requests the operative's note list or tile page
    Then access is denied and no internal note data is shown

  Scenario: Listing deleted internal notes
    Given a user is logged in
    And the user is an orga or admin
    When the user requests the operative's note list including deleted entries
    Then the list includes active and deleted notes for the operative in the selected faction

  Scenario: Viewing internal note tiles
    Given a user is logged in
    And the user is an orga or admin
    And the operative exists in the selected faction
    When the user requests the operative's note tile page
    Then the page shows tiles instead of a list
    And each tile contains internal note data and permitted actions

  Scenario: Listing notes for an operative outside the selected faction
    Given a user is logged in
    And the user is an orga or admin
    And the operative belongs to another faction
    When the user requests its notes through the selected faction
    Then the user receives a not-found message and no note data is shown

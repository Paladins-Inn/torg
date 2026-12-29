Feature: Factions and cosms of the Torg Codex
  As a player
  I want to find the factions and cosms of the Torg Codex in the DCIS
  So that both systems name the same factions

  Scenario Outline: Taking a change over
    Given the DCIS receives the events of the Torg Codex
    When an editor <action> a faction in the Torg Codex
    Then the DCIS <result>
    And a history entry without an author records the change
    And the XP balance of the faction stays the same

    Examples:
      | action  | result                                                       |
      | creates | shows the new faction and offers it for new operatives       |
      | changes | shows the new name, texts, and images                        |
      | deletes | no longer shows the faction if it has no active operatives   |

  Scenario: Deleting a faction with active operatives
    Given a faction of the DCIS has an active operative
    When an editor deletes the faction in the Torg Codex
    Then the page of the faction shows that the faction is withdrawn
    And the operative stays in its faction
    And no form and no select box offers the faction

  Scenario: A faction that must be bought
    Given a faction of the Torg Codex belongs only to a publication that must be bought
    When an editor changes the faction
    Then the DCIS takes the name and the images over
    And the DCIS keeps its own description, system name, and cosm of the faction

  Scenario: An older or a repeated event
    Given the DCIS knows a revision of a faction
    When an event with an older revision arrives, or the same event arrives again
    Then the faction and its history stay as they are

  Scenario: An image that cannot be loaded
    Given an event of the Torg Codex names a new image of a faction
    When the DCIS cannot load the image
    Then the DCIS takes the texts over and keeps its former image
    And the next event of the faction tries the image again

  Scenario: Nobody maintains factions in the DCIS
    Given a user is logged in as orga or admin
    When the user opens the list or the page of a faction
    Then the page names the Torg Codex as the place to change the faction
    And the page offers only the change of the XP balance

  Scenario: A free faction becomes bound
    Given the DCIS shows the description that the Torg Codex sent for a free faction
    When an editor binds the faction to a publication that must be bought
    Then no page, no API, and no history of the DCIS shows that description
    And the DCIS shows the description again after the faction is free again

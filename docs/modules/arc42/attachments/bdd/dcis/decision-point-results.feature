Feature: Reviewing faction outcomes for a decision point
  As an orga or admin
  I want mission success results and faction statistics for a decision point
  So that I can judge faction performance before deciding its history and XP

  Scenario Outline: Reviewing eligible outcomes as a list or statistics
    Given a user is logged in with only the <role> role
    And the decision point is assigned to factions alpha and bravo
    And its assigned activities have the following reported outcomes:
      | source  | reference | faction | success result |
      | mission | first     | alpha   | success        |
      | mission | second    | alpha   | failure        |
      | report  | third     | bravo   | success        |
      | report  | fourth    | charlie | success        |
    When the user opens the decision point's outcome <presentation>
    Then only the alpha and bravo outcomes are included
    And the presentation contains <data>
    And the included outcomes have the following counts:
      | faction | success | failure |
      | alpha   | 1       | 1       |
      | bravo   | 1       | 0       |
    And the results do not automatically assign XP or publish a rating

    Examples:
      | role  | presentation | data                                   |
      | orga  | list         | source references and faction outcomes |
      | orga  | statistics   | counts by faction and success result   |
      | admin | list         | source references and faction outcomes |
      | admin | statistics   | counts by faction and success result   |

  Scenario: Including reported outcomes of assigned missions and rumour investigations
    Given a user is logged in as an orga or admin
    And an assigned mission has a debrief with a faction success result
    And a secretly assigned note investigation has a report with a faction success result
    And both result factions are in the decision point's scope
    When the user reviews the decision point's outcome list
    Then the debrief and report outcomes are available as evidence for rating
    And the secret note association remains visible only in the management view

  Scenario: Reviewing outcomes for a decision point assigned to all factions
    Given a user is logged in as an orga or admin
    And the decision point is assigned to all factions
    When the user reviews reported outcomes of its assigned activities
    Then outcomes from every existing faction are eligible
    And the statistics group the outcomes by faction and success result

  Scenario: Rechecking faction scope after an outcome changes faction
    Given a user is logged in as an orga or admin
    And the decision point is assigned only to faction alpha
    And a previously eligible report now belongs to faction bravo
    When the user reviews the decision point's outcomes
    Then that report is excluded from its rating evidence and statistics

  Scenario: Reviewing a point without reported outcomes
    Given a user is logged in as an orga or admin
    And none of the decision point's activities has eligible reported outcomes
    When the user opens the outcome list or statistics
    Then the management view states that no eligible outcomes are available
    And the user may still rate the point using their own judgement once its deadline is reached

  Scenario: Reviewing outcome analysis without management permission
    Given a user is logged in with neither orga nor admin permission
    When the user requests the decision point's outcome list or statistics
    Then access is denied
    And no private outcome analysis or secret note association is disclosed

  Scenario: Reviewing outcome analysis anonymously
    Given a user is not logged in
    When the user requests the decision point's outcome list or statistics
    Then authentication is required
    And no private outcome analysis or secret note association is disclosed

  Scenario: Reviewing outcomes when the system fails
    Given a user is logged in as an orga or admin
    When the user opens the outcome analysis and the operation fails
    Then the user receives an error message instead of empty statistics

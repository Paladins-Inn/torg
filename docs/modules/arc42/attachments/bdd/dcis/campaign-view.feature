Feature: Viewing the shared campaign timeline
  As an anonymous or logged-in user
  I want to view the campaign as a timeline of decision points
  So that I can follow the history of the whole world

  Scenario: Viewing the campaign anonymously
    Given a user is not logged in
    And the campaign contains the following decision points:
      | decision point | event order | faction | rating state | state   |
      | later          | 2           | bravo   | unrated      | active  |
      | earlier        | 1           | alpha   | rated        | active  |
      | removed        | 3           | alpha   | rated        | deleted |
    When the user opens the campaign timeline
    Then the timeline shows the following decision points in chronological order:
      | decision point |
      | earlier        |
      | later          |
    And each event links to its selected planning data or published history and faction XP
    And no management actions are shown

  Scenario Outline: Viewing the same campaign with any logged-in role
    Given a user is logged in with only the <role> role
    And active decision points exist for several factions
    When the user opens the campaign timeline
    Then the timeline contains the same active decision points available to anonymous users
    And it is not restricted to the user's operative faction
    And decision point management actions appear only for orga and admins

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Managing the campaign through its decision points
    Given a user is logged in as an orga or admin
    When the user opens the campaign timeline
    Then the page offers creation, management, outcome analysis, and rating of decision points
    And deleted decision points can be managed through the decision point list

  Scenario: Viewing the timeline leading to an upcoming decision
    Given a user is not logged in
    And an unrated decision point has public planning events, assigned missions, and a deadline
    And public rumour notes are secretly assigned to the point
    When the user opens the campaign timeline
    Then the planning events and missions lead up to the decision point's published deadline
    And the point's faction scope and unrated state are shown
    And no secret note association, draft text, or private outcome statistics are shown
    And access-controlled mission details remain protected

  Scenario: Viewing concurrent decision points
    Given several active decision points share the same deadline
    When a user opens the campaign timeline
    Then each point is shown separately with its own faction scope and public mission assignments

  Scenario: Viewing overlapping planning timelines
    Given the public campaign contains the following upcoming points:
      | decision point | planning start       | deadline             |
      | first          | 2026-12-20T00:00:00Z | 2026-12-26T00:00:00Z |
      | second         | 2026-12-22T00:00:00Z | 2026-12-28T00:00:00Z |
    When a user opens the campaign timeline
    Then both planning timelines are shown, including their overlapping period
    And each point keeps its own missions, faction scope, deadline, and rating

  Scenario: Keeping internal campaign records private
    Given a user is not logged in
    And non-public briefings, debriefs, and reports exist
    When the user opens the campaign timeline
    Then the timeline shows only active decision point history
    And it does not disclose those internal or non-public records

  Scenario: Viewing a campaign without decision points
    Given a user is not logged in
    And no active decision points exist
    When the user opens the campaign timeline
    Then the page shows an empty timeline

  Scenario: Viewing the campaign when the system fails
    Given a user is not logged in
    When the user opens the campaign timeline and the operation fails
    Then the user receives an error message instead of an empty timeline

Feature: Viewing the shared campaign timeline
  As an anonymous or logged-in user
  I want to view the campaign as a timeline of rated decision points
  So that I can follow the history of the whole world

  Scenario: Viewing the campaign anonymously
    Given a user is not logged in
    And the campaign contains the following decision points:
      | decision point | target time | state   | deleted |
      | later          | 2           | rated   | no      |
      | earlier        | 1           | rated   | no      |
      | due            | 3           | due     | no      |
      | open           | 4           | open    | no      |
      | removed        | 5           | rated   | yes     |
    When the user opens the campaign timeline
    Then the timeline shows the following decision points in chronological order of their target time:
      | decision point |
      | earlier        |
      | later          |
    And each entry links to the detail page of its decision point with the world history and the faction XP
    And no management actions are shown

  Scenario Outline: Viewing the same campaign with any logged-in role
    Given a user is logged in with only the <role> role
    And rated decision points exist for several factions
    When the user opens the campaign timeline
    Then the timeline contains the same rated decision points available to anonymous users
    And it is not restricted to the user's operative faction
    And no management actions are shown

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario Outline: Viewing the campaign with the roles that read everything or manage it
    Given a user is logged in with only the <role> role
    And open, due, rated, and deleted decision points exist
    When the user opens the campaign timeline
    Then the timeline contains the open, due, and rated decision points, and the open and due ones show their state
    And deleted decision points appear only in the decision point list
    And no management actions are shown

    Examples:
      | role  |
      | judge |
      | orga  |
      | admin |

  Scenario: Keeping unrated decision points out of the public timeline
    Given a user is not logged in
    And an open decision point has missions, reports, and notes to operatives assigned by time and faction
    When the user opens the campaign timeline
    Then the timeline does not show the decision point, its planning data, or its assigned objects
    And no secret note association is shown

  Scenario: Viewing concurrent decision points
    Given several rated decision points share the same target time
    When a user opens the campaign timeline
    Then each point is shown as an entry of its own with its own factions
    And the entries do not overlap

  Scenario: Viewing overlapping time windows
    Given the campaign contains the following rated decision points:
      | decision point | earliest start       | target time          |
      | first          | 2026-12-20T00:00:00Z | 2026-12-26T00:00:00Z |
      | second         | 2026-12-22T00:00:00Z | 2026-12-28T00:00:00Z |
    When a user opens the campaign timeline
    Then both points are shown in the order of their target time
    And each point keeps its own factions

  Scenario: Showing the entries on the time axis in the colour of their factions
    Given the campaign contains rated decision points of factions with different cosms
    When a user opens the campaign timeline on a wide screen
    Then the entries sit on a horizontal axis at the position of their target time
    And the ticks of the axis are years, months, weeks, or days, depending on the span of the entries
    And the entries alternate above and below the axis, with stems of different lengths, so that no entries overlap
    And each entry shows its name and the date of its target time in the time zone of the user
    And each entry has the colour of the cosm of its leading faction, or the dark brand colour without one
    And each entry shows a small logo badge for each faction, and a logo that several factions share only once
    And each badge names its factions as text alternative, and a faction without a logo is a text badge

  Scenario: Opening a decision point from the timeline
    Given the timeline shows a rated decision point
    When the user selects its entry with the mouse or the keyboard
    Then the detail page of the decision point opens

  Scenario: Viewing the timeline on a phone
    Given the campaign contains rated decision points
    When a user opens the campaign timeline on a phone
    Then the entries are stacked along a vertical axis in chronological order
    And the page does not scroll sideways

  Scenario: Keeping internal campaign records private
    Given a user is not logged in
    And non-public briefings, debriefs, and reports exist
    When the user opens the campaign timeline
    Then the timeline shows only rated decision points
    And it does not disclose those internal or non-public records

  Scenario: Viewing a campaign without rated decision points
    Given a user is not logged in
    And no rated decision points exist
    When the user opens the campaign timeline
    Then the page shows a short text instead of the timeline

  Scenario: Viewing the campaign when the system fails
    Given a user is not logged in
    When the user opens the campaign timeline and the operation fails
    Then the user receives an error message instead of an empty timeline

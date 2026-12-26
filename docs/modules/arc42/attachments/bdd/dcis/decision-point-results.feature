Feature: Evaluating a decision point
  As an orga, admin, or judge
  I want the results of the debriefs and reports of a decision point as numbers, rows, and operatives
  So that I can judge the performance of the factions before I rate the decision point

  Scenario Outline: Counting the debriefs of the assigned missions per success level
    Given a user is logged in with only the <role> role
    And the decision point has the assigned missions first, second, third, and fourth
    And the missions have the following debriefs:
      | mission | debrief result |
      | first   | success        |
      | first   | good           |
      | second  | outstanding    |
      | third   | failed         |
    When the user opens the evaluation of the decision point
    Then the evaluation of the missions shows the following numbers:
      | result         | count |
      | failed         | 1     |
      | success        | 1     |
      | good           | 1     |
      | outstanding    | 1     |
      | without result | 1     |
    And the total of the debriefs is 4
    And the debriefs of single operatives are not counted

    Examples:
      | role  |
      | orga  |
      | admin |
      | judge |

  Scenario: Leaving the missions without a debrief out of the chart
    Given a user is logged in as an orga, admin, or judge
    And an assigned mission has no debrief
    When the user opens the evaluation of the decision point
    Then the table shows the row "without result" with the number of those missions
    And the chart of the debriefs has no slice for "without result"

  Scenario: Counting the assigned reports per success level
    Given a user is logged in as an orga, admin, or judge
    And the decision point has assigned reports with the following results:
      | result      | count |
      | failed      | 1     |
      | success     | 2     |
      | good        | 3     |
      | outstanding | 4     |
    When the user opens the evaluation of the decision point
    Then the evaluation of the reports shows exactly those numbers
    And the total of the reports is 10

  Scenario: Counting only the debriefs of the factions of the decision point
    Given a user is logged in as an orga, admin, or judge
    And an assigned mission has the factions alpha and bravo
    And the decision point has the faction alpha
    And the mission has a debrief of a briefing of faction alpha and one of faction bravo
    When the user opens the evaluation of the decision point
    Then only the debrief of the briefing of faction alpha is counted

  Scenario: Evaluating a decision point of several factions together
    Given a user is logged in as an orga, admin, or judge
    And the decision point has the factions alpha and bravo
    When the user opens the evaluation of the decision point
    Then the numbers contain the data of both factions together

  Scenario: Showing the evaluation as charts and tables
    Given a user is logged in as an orga, admin, or judge
    When the user opens the evaluation of the decision point
    Then one chart shows the debriefs and one chart shows the reports
    And each slice shows its percentage and its count as text
    And each slice has a pattern in addition to its colour
    And a table with the values and the total is next to each chart

  Scenario: Evaluating a decision point without debriefs and reports
    Given a user is logged in as an orga, admin, or judge
    And the decision point has no assigned debrief and no assigned report
    When the user opens the evaluation of the decision point
    Then all numbers are 0 and the totals are 0
    And the user may still rate the decision point after its target time

  Scenario: Keeping the evaluation of a rated decision point current
    Given a user is logged in as an orga, admin, or judge
    And the decision point is rated
    When a commander writes a late debrief for an assigned mission
    Then the evaluation shows the new debrief
    And the awards of the rating remain unchanged

  Scenario Outline: Listing the rows of the debriefs and reports
    Given a user is logged in with only the <role> role
    And the decision point has assigned debriefs and reports
    When the user opens the rows of the decision point
    Then the page lists the debriefs and reports as rows, newest first
    And each row shows its source, its result, and its date
    And the list is paged with the standard pager
    And the outcome of a row is the result of the debrief or report

    Examples:
      | role  |
      | orga  |
      | admin |
      | judge |

  Scenario Outline: Filtering the rows
    Given a user is logged in as an orga, admin, or judge
    And the decision point has assigned debriefs and reports
    When the user filters the rows by <filter>
    Then the list shows only the rows that match the filter
    And the paging counts only the matching rows

    Examples:
      | filter                              |
      | the success level                   |
      | the source mission                  |
      | the source report                   |
      | one specific mission                |
      | one specific report                 |
      | a success level and a source        |

  Scenario: Listing the operatives of the debriefs and reports
    Given a user is logged in as an orga, admin, or judge
    And an assigned debrief has an operative with a debrief of their own
    And an assigned report has an operative with a confirmed registration
    When the user opens the operatives of the decision point
    Then the list shows both operatives with their own success level
    And operatives without a debrief of their own and without a confirmed registration are not listed

  Scenario: Filtering the operatives by their own success level
    Given a user is logged in as an orga, admin, or judge
    And the operatives have success levels of their own that differ from the results of their debriefs and reports
    When the user filters the operatives by the success level "good"
    Then the list shows only the operatives whose own success level is "good"
    And the result of the debrief or report is not used for this filter

  Scenario Outline: Reading the evaluation of a rated decision point without the right to read the lists
    Given a user is logged in with only the <role> role
    And the decision point is rated
    When the user opens the evaluation, the reports, the rows, and the operatives of the decision point
    Then the user sees the evaluation numbers
    And access to the reports, the rows, and the operatives is denied

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario: Reading the evaluation of a rated decision point anonymously
    Given a user is not logged in
    And the decision point is rated
    When the user opens the evaluation of the decision point
    Then the user sees the evaluation numbers
    And no row, no operative, and no secret note association is disclosed

  Scenario Outline: Reading the evaluation of an unrated decision point without the right to read it
    Given a user is logged in with only the <role> role
    And the decision point is unrated
    When the user opens the evaluation of the decision point
    Then the user receives a not-found message and no number is disclosed

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario: Counting unpublished missions for all readers
    Given a user is not logged in
    And the decision point is rated
    And an assigned mission is not published and has a debrief
    When the user opens the evaluation of the decision point
    Then the number of the debriefs includes the debrief of the unpublished mission
    And the mission itself is not listed

  Scenario: Evaluating a decision point when the system fails
    Given a user is logged in as an orga, admin, or judge
    When the user opens the evaluation and the operation fails
    Then the user receives an error message instead of empty numbers

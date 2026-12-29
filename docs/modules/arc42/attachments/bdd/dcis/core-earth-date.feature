Feature: Core Earth Date of the data objects
  As a player of the campaign
  I want to see on which day of the game world something happens
  So that I can follow the story

  Scenario Outline: The preset of a new object
    Given the campaign has the Core Earth Date 2018-03-31
    When a user creates a <object> without a Core Earth Date
    Then the <object> has the Core Earth Date <date>

    Examples:
      | object              | date                 |
      | mission             | 2018-03-31           |
      | briefing            | 2018-03-31           |
      | report              | 2018-03-31           |
      | note to operatives  | 2018-03-31           |
      | decision point      | 2018-03-31           |
      | debrief             | that of its briefing |

  Scenario: A change without a Core Earth Date
    Given a mission has the Core Earth Date 2018-03-10
    When a user saves the mission without a Core Earth Date
    Then the mission still has the Core Earth Date 2018-03-10

  Scenario: The display
    Given a mission has a Core Earth Date and a start
    When a user opens the list of the missions
    Then the tile shows the Core Earth Date first
    And the start follows in smaller letters with its label

  Scenario: The assignment to a decision point
    Given a report has a real date in the time window of a decision point
    When a user changes only the Core Earth Date of the report
    Then the report still belongs to the decision point

Feature: Taking the faction of a report from the sidebar
  As a commander
  I want a report to belong to the faction selected in the sidebar
  So that the reported operation belongs to that faction

  Scenario: Handing in a report for the selected faction
    Given a user is logged in as a commander
    And the report data is valid
    And a faction is selected in the sidebar
    When the user hands in the report
    Then the report is saved with exactly that faction

  Scenario: Handing in a report after a faction switch
    Given a user is logged in as a commander and has opened the form for a new report
    When the user switches the faction in the sidebar and then hands in the report
    Then the user receives an error that the faction has changed and no report is saved

  Scenario: Changing the faction of a stored report
    Given a user is logged in as the commander of a report
    When the user edits the report
    Then the form shows the faction of the report as text and the report keeps its faction

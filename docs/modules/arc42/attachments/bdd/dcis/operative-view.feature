Feature: Viewing the detail data of an operative
  As a visitor of the DCIS
  I want to view the detail data of an operative
  So that I can see the data of an operative

  Scenario: View the detail data of an operative successfully
    Given A user is logged in
    When The user views the detail data of an operative
    Then The page shows the public detail data of the operative
    And The page offers the tab "Personnel file" with the briefings and reports of the operative
    And The page offers the tab "History"

  Scenario: View the detail data of an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, an orga, a judge, nor an admin
    When The user views the detail data of the operative
    Then The page shows the public detail data of the operative read-only
    And The page shows neither the player nor the internal notes of the operative
    And The page offers no action to edit the operative
    And Opening the edit page of the operative leads to the page "Access denied"

  Scenario: View the detail data of an operative when not logged in
    Given A user is not logged in
    When The user views the detail data of an operative
    Then The page shows the public detail data of the operative: portrait, name, cosm, occupation, XP with clearance, status, the dates hired, last modified, and retired, and the description
    And The page shows neither the player nor the internal notes of the operative
    And The page offers neither an action to edit the operative nor the tab "Personnel file"

  Scenario: View the detail data of an own operative
    Given A user is logged in
    And the user is the handler of the operative
    When The user views the detail data of the operative
    Then The page shows the public detail data and the player of the operative
    And The page offers the action to edit the operative

  Scenario: View the detail data of an operative as orga or admin
    Given A user is logged in
    And the user is an orga or admin
    When The user views the detail data of an operative
    Then The page shows the public detail data, the player, and the internal notes of the operative
    And The page offers the action to edit the operative

  Scenario: View the detail data of a retired operative
    Given The operative is retired
    When A user views the detail data of the operative, logged in or not
    Then The page shows the detail data of the operative with the status "Retired" and the retirement date

  Scenario: View the detail data of an operative that does not exist
    Given A user is logged in or not
    When The user views the detail data of an operative that does not exist, or names another faction than the one of the operative
    Then The user is led to the home page with the notice that the page does not exist

  Scenario: View the detail data of an operative as judge
    Given A user is logged in with the role judge
    And the user is not the handler of the operative
    When The user views the detail data of the operative
    Then The page shows the public detail data and the player of the operative
    And The page shows no internal notes of the operative
    And The page offers no action to edit the operative
    And The REST API shows the owner as the id and the name of its user profile

  Scenario: Add a manual history entry to a frozen operative
    Given The operative is pseudonymized and retired
    And A user is logged in with the role admin, judge, or orga
    When The user adds a manual history entry of a type that the role may add
    Then The history of the operative shows the entry
    And The operative itself stays unchanged and frozen

  Scenario: A handler adds no manual history entry to a frozen operative
    Given The operative is pseudonymized and retired
    And A user is logged in as a handler without the role admin, judge, or orga, the former handler included
    When The user opens the tab "History" of the operative
    Then The tab offers no form to add an entry
    When The user attempts to add an entry anyway
    Then The REST API answers 409 and the history stays unchanged

  Scenario: Viewing the personal ratings in the personnel file
    Given A user is logged in as the handler of the operative
    And the operative has a confirmed registration for a debriefed briefing and for a debriefed report
    When The user opens the tab "Personnel file" of the operative
    Then Each tile shows the success level and the text of the rating of the operative
    And The briefing tile offers the button "Request arbitration about the debrief"
    And The report tile offers the button "Request arbitration about the report"
    And The button opens the start form of an arbitration about the whole debrief or report
    And Another handler sees the tiles without the rating and without the button

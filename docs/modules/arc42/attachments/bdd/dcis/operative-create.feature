Feature: create an operative
  As a logged-in user
  I want to create an operative
  So that the operative can be used for new operations

  Scenario: Creating an operative as handler successfully
    Given A user is logged in
    And the user has no other operative with the same name
    And the operative data is valid
    When The user creates the operative with the button "Register New Operative" of the operative list
    Then The operative is created in the faction chosen in the form, which presets the Delphi Council
    And The operative belongs to the user profile of the user
    And The operative starts with 0 XP and without internal notes
    And The user is led to the detail page of the new operative

  Scenario: Creating an operative with XP and internal notes as an orga or admin
    Given A user is logged in with the role orga or admin
    When The user creates an operative with XP and internal notes
    Then The operative is created with these XP and internal notes
    And The operative belongs to the user profile of the user

  Scenario: Creating an operative fails due to insufficient permissions
    Given A user is not logged in
    When The user attempts to open the form to create an operative
    Then The user is led to the home page with the notice that a login is needed
    And No operative is created

  Scenario: Creating an operative with invalid data
    Given A user is logged in
    When The user submits the form with invalid operative data
    Then The form shows the errors and keeps the input
    And No operative is created

  Scenario: Creating an operative after the faction was switched in another window
    Given A user is logged in
    And The user opened the form to create an operative for faction alpha
    And The user selected faction bravo in the sidebar since then
    When The user submits the form
    Then The user receives the error that the faction has changed
    And No operative is created

  Scenario: Creating an operative fails due to a system error
    Given A user is logged in
    When The user attempts to create the operative
    And The create operation fails due to a system error
    Then An error message is returned to the user

  Scenario: Creating an operative fails because the user already has an operative with this name
    Given A user is logged in
    And the user has another operative with the same name
    When The user attempts to create the operative
    Then The form is shown again with the entered values and an error at the name field
    And no operative is created

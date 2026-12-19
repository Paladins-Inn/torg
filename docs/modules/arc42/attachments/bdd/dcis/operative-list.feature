Feature: List operators in the system
  As a user of the system
  I want to list all operators in the system
  So I can handle them according to my permitted actions.

  Scenario: Listing of operators when an user is not logged in
    Given A user is not logged in
    When The user requests a list of all operators
    Then Then the user gets a list of all active operators flagged to be visible to the public containing the public data.
    And the list does not contain means to edit details of the operators or modify their state.

  Scenario: Listing of operators when an user is logged in but is no handler, judge, or admin
    Given A user is logged in
    And the user does not handle any operators
    When The user requests a list of all operators
    Then Then the user gets a list of all active operators´
    And the list does not contain means to edit details of the operators or modify their state.

  Scenario: Listing of operators when an user is a handler of some operators
    Given A user is logged in
    And the user is the handler of some operators
    When The user requests a list of all operators
    Then Then the user gets a list of all active operators
    And the list contain operations to edit details or change the state of the operators the user handles.

  Scenario: Listing of operators when the user is a judge or admin
    Given A user is logged in
    And the user is a judge or admin
    When The user requests a list of all operators
    Then Then the user gets a list of all active operators´
    And has full rights to edit details of the operators or modify their state.

  Scenario: Listing inactive operators when the user is a judge or admin
    Given A user is logged in
    And the user is a judge or admin
    When The user requests a list of all operators including inactive ones
    Then Then the user gets a list of all operators including inactive ones
    And has full rights to edit details of the operators or modify their state.

  Scenario: Viewing operator tiles when not logged in
    Given a user is not logged in
    When the user requests the operator tile page
    Then the page shows a tile with public data for each active operator marked as publicly visible
    And the page does not show other operators
    And the tiles do not offer actions to edit operators or change their state

  Scenario: Viewing operator tiles without a handler, judge, or admin role
    Given a user is logged in
    And the user is not a handler, judge, or admin
    When the user requests the operator tile page
    Then the page shows a tile with permitted data for each active operator
    And the tiles do not offer actions to edit operators or change their state

  Scenario: Viewing operator tiles as a handler
    Given a user is logged in
    And the user handles some operators
    When the user requests the operator tile page
    Then the page shows a tile with permitted data for each active operator
    And the tiles for operators the user handles offer actions to edit them or change their state
    And the other tiles do not offer those actions

  Scenario: Viewing operator tiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the operator tile page
    Then the page shows a tile with permitted data for each active operator
    And each tile offers actions to edit the operator or change their state

  Scenario: Viewing inactive operator tiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the operator tile page including inactive operators
    Then the page shows a tile with permitted data for each operator, including inactive operators
    And each tile offers actions to edit the operator or change their state

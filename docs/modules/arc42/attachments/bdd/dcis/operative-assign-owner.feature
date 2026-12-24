Feature: Assigning a new owner to an operative without owner
  As a judge or an admin
  I want to give an active operative without owner the user profile of a handler as new owner
  So that a pseudonymized operative that was reactivated can be played again

  Scenario Outline: Assigning a new owner as judge or admin successfully
    Given A user is logged in with the role <role>
    And the operative is active and has no owner, for example a pseudonymized operative after its reactivation
    When The user opens the page "Assign a new owner" from the detail page of the operative
    And the user chooses the user profile of a handler and saves
    Then The operative belongs to the chosen user profile
    And The operative keeps its name until the new owner changes it
    And The history of the operative has the entry "Assigned operative to a new owner" or the text of the user
    And The entry does not name the new owner

    Examples:
      | role  |
      | judge |
      | admin |

  Scenario: Assigning a new owner fails due to insufficient permissions
    Given A user is logged in
    And the user is neither a judge nor an admin, for example an orga or the former handler
    When The user attempts to assign a new owner to an operative without owner
    Then The detail page offers no action "Assign owner"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative stays without owner

  Scenario: Assigning a new owner fails because the operative has an owner or is retired
    Given A user is logged in with the role judge or admin
    And the operative has an owner, or it is retired, also when it is pseudonymized and retired
    When The user attempts to assign a new owner to the operative
    Then The detail page offers no action "Assign owner"
    And The user receives the page "Owner not assigned" and the REST API answers 409
    And The operative stays unchanged

  Scenario: Assigning a new owner fails because the chosen profile is no active handler
    Given A user is logged in with the role judge or admin
    And the operative is active and has no owner
    When The user saves without a profile, with an unknown or deactivated profile, or with a profile without the role handler
    Then The page is shown again with the error at the field "New owner" and the entered text of the history entry
    And The REST API answers 422
    And The operative stays without owner

  Scenario: Assigning a new owner fails because the new owner has an operative of the same name
    Given A user is logged in with the role judge or admin
    And the chosen handler owns another operative with the name of the operative
    When The user saves the new owner
    Then The page is shown again with the error that the name is taken
    And The operative stays without owner

  Scenario: Assigning a new owner fails due to the operative not existing
    Given A user is logged in with the role judge or admin
    When The user attempts to assign a new owner to an operative that does not exist, or names another faction than the one of the operative
    Then The user is led back with the notice that the page does not exist
    And The REST API answers 404

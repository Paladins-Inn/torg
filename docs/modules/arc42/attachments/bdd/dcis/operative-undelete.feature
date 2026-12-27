Feature: Undeleting an operative
  As the handler of an operative, a judge, or an admin
  I want to reactivate a retired operative
  So that the operative is active again and can be used for new operations

  Scenario: Undeleting an operative as handler successfully
    Given A user is logged in
    And the user is the handler of the retired operative
    When The user reactivates the operative on its detail page
    Then The operative is marked as active and can be registered for briefings and reports again
    And The detail page of the operative shows the status "Active"
    And The history of the operative has the entry "Restored operative"

  Scenario Outline: Undeleting an operative as judge or admin successfully
    Given A user is logged in with the role <role>
    And the user is not the handler of the retired operative
    When The user reactivates the operative on its detail page
    Then The operative is marked as active and can be registered for briefings and reports again

    Examples:
      | role  |
      | judge |
      | admin |

  Scenario: Undeleting an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, a judge, nor an admin, for example an orga
    When The user attempts to reactivate the operative
    Then The detail page offers no button "Reactivate"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative remains retired

  Scenario: Undeleting an operative fails due to a system error
    Given A user is logged in
    And the user is the handler of the operative, a judge, or an admin
    When The user attempts to reactivate the operative
    And The reactivation fails due to a system error
    Then An error message is returned to the user
    And The operative remains retired

  Scenario: Undeleting an operative fails due to the operative not existing
    Given A user is logged in
    And the user is a handler, a judge, or an admin
    When The user attempts to reactivate an operative that does not exist
    Then The user is led to the home page with the notice that the page does not exist
    And The REST API answers 404

  Scenario: Undeleting the own pseudonymized operative as handler
    Given A user is logged in
    And the user is the handler of the operative
    And the operative is pseudonymized and retired
    When The user reactivates the operative on its detail page
    Then The operative is a normal active operative of the user again, with its pseudonym as its name
    And The removed description and portrait are not restored
    And The history of the operative has the entry "Restored operative"

  Scenario: Giving the own operative a new name and description after the reactivation
    Given A user is logged in
    And the user has reactivated the own pseudonymized operative
    When The user enters a name and a description on the edit page and saves
    Then The operative has the new name and the new description

  Scenario: Undeleting the pseudonymized operative of another handler is refused
    Given A user is logged in as a handler without the role judge or admin
    And the operative is pseudonymized and retired and belongs to another handler
    When The user attempts to reactivate the operative
    Then The detail page offers no button "Reactivate"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative stays pseudonymized, retired, and assigned to its handler

  Scenario Outline: Undeleting a pseudonymized operative as judge or admin
    Given A user is logged in with the role <role>
    And the operative is pseudonymized and retired
    When The user reactivates the operative on its detail page
    Then The operative is a normal active operative again, with its pseudonym as its name
    And The operative stays assigned to its handler, or stays without an owner if it had none
    And The removed description and portrait are not restored
    And The history of the operative has the entry "Restored operative"
    And The operative can be changed under the normal rules again

    Examples:
      | role  |
      | judge |
      | admin |

  Scenario: Undeleting an active operative changes nothing
    Given A user is logged in
    And the user is the handler of the active operative, a judge, or an admin
    When The user sends the reactivation of the operative with the REST API
    Then The REST API answers 204 without a body
    And The operative remains unchanged, and its history gets no entry

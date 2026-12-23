Feature: Retiring and deleting an operative
  As the handler of an operative, an orga, or an admin
  I want to retire an operative or delete it by pseudonymizing it
  So that the operative is not active anymore and cannot be used for new operations

  Scenario: Retiring an operative as handler successfully
    Given A user is logged in
    And the user is the handler of the operative
    When The user retires the operative on its edit page and confirms it
    Then The operative is marked as retired with the retirement date and cannot be registered for briefings or reports anymore
    And The detail page of the operative stays readable for everyone and shows the status "Retired"
    And The operative list shows the operative only with the filter "Include retired"

  Scenario Outline: Retiring an operative as orga or admin successfully
    Given A user is logged in with the role <role>
    And the user is not the handler of the operative
    When The user retires the operative on its edit page and confirms it
    Then The operative is marked as retired and cannot be registered for briefings or reports anymore

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Deleting an operative as handler by pseudonymizing it
    Given A user is logged in
    And the user is the handler of the operative
    When The user pseudonymizes the operative on its edit page and confirms it
    Then The operative belongs to the organisation and no longer to the user
    And The operative has the name "pseudonym-<id>" and neither a description nor a portrait
    And An uploaded portrait is deleted
    And The operative is retired
    And The history entries of the former handler lose their creator and read "Removed by pseudonymization"

  Scenario Outline: Deleting an operative as orga or admin by pseudonymizing it
    Given A user is logged in with the role <role>
    And the user is not the handler of the operative
    When The user pseudonymizes the operative on its edit page and confirms it
    Then The operative belongs to the organisation, has a pseudonym as its name, and is retired

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Retiring or deleting an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, an orga, nor an admin
    When The user attempts to retire or pseudonymize the operative
    Then The user receives the page "Access denied"
    And The operative remains unchanged

  Scenario: Retiring or deleting an operative without a login
    Given A user is not logged in
    When The user attempts to retire or pseudonymize the operative
    Then The user is led to the home page with the notice that a login is needed
    And The operative remains unchanged

  Scenario: Deleting an operative fails due to a system error
    Given A user is logged in
    And the user is the handler of the operative, an orga, or an admin
    When The user attempts to delete the operative
    And The delete operation fails due to a system error
    Then An error message is returned to the user

  Scenario: Deleting an operative fails due to the operative not existing
    Given A user is logged in
    And the user is a handler, an orga, or an admin
    When The user attempts to retire or pseudonymize an operative that does not exist
    Then The user is led to the home page with the notice that the page does not exist
    And The REST API answers 404

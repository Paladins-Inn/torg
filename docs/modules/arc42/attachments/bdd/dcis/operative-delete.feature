Feature: Retiring and deleting an operative
  As the handler of an operative, an orga, a judge, or an admin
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
    When The user pseudonymizes the operative on its detail page and confirms it
    Then The operative has the name "pseudonym-<id>" and neither a description nor a portrait
    And An uploaded portrait is deleted
    And The operative is retired
    And The operative stays assigned to the user profile of the user
    And The history entries stay, but the texts that the user wrote read "Removed at the deletion of the operative"

  Scenario Outline: Deleting an operative as judge or admin by pseudonymizing it
    Given A user is logged in with the role <role>
    And the user is not the handler of the operative
    When The user pseudonymizes the operative on its detail page and confirms it
    Then The operative has a pseudonym as its name and neither a description nor a portrait, and is retired
    And The operative stays assigned to the user profile of its handler

    Examples:
      | role  |
      | judge |
      | admin |

  Scenario: The handler finds the own deleted operative again
    Given A user is logged in
    And the user has deleted an own operative by pseudonymizing it
    When The user opens the detail page of the operative
    Then The page shows the pseudonym, the status "Retired", and the user as the player
    And The page offers the button "Reactivate"

  Scenario: Nobody else learns whose operative was deleted
    Given The operative is pseudonymized and retired and still has its handler
    When A user who is neither its handler, an orga, a judge, nor an admin views the operative, logged in or not
    Then The detail page, the list, and the REST API show the pseudonym and no player

  Scenario: Retiring an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, an orga, nor an admin
    When The user attempts to retire the operative
    Then The user receives the page "Access denied"
    And The operative remains unchanged

  Scenario: Deleting an operative fails due to insufficient permissions
    Given A user is logged in
    And the user is neither the handler of this operative, a judge, nor an admin, for example an orga
    When The user attempts to pseudonymize the operative
    Then The detail page offers no button "Pseudonymize"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative remains unchanged

  Scenario: Retiring or deleting an operative without a login
    Given A user is not logged in
    When The user attempts to retire or pseudonymize the operative
    Then The user is led to the home page with the notice that a login is needed
    And The operative remains unchanged

  Scenario: Deleting an operative fails due to a system error
    Given A user is logged in
    And the user is the handler of the operative, a judge, or an admin
    When The user attempts to delete the operative
    And The delete operation fails due to a system error
    Then An error message is returned to the user

  Scenario: Deleting an operative fails due to the operative not existing
    Given A user is logged in
    And the user is a handler, an orga, a judge, or an admin
    When The user attempts to retire or pseudonymize an operative that does not exist
    Then The user is led to the home page with the notice that the page does not exist
    And The REST API answers 404

  Scenario: Changing a pseudonymized operative that is still retired is refused
    Given A user is logged in
    And the user may change the operative under the rules above
    And the operative is pseudonymized and retired
    When The user attempts to edit, retire, or pseudonymize the operative
    Then The detail page offers neither the button "Edit" nor the button "Pseudonymize", also to the handler of the operative
    And The user receives the page "Operative pseudonymized", which says that the operative must be reactivated first
    And The REST API answers 409
    And The operative remains unchanged

  Scenario Outline: The deletion removes the texts of the owner from the history
    Given The history of the operative has an entry <entry>
    When The owner, a judge, or an admin deletes the operative by pseudonymizing it
    Then The entry keeps its creator, its type, and its time
    And The text of the entry <text>

    Examples:
      | entry                                         | text                                            |
      | with a text that the present owner wrote      | reads "Removed at the deletion of the operative" |
      | of the present owner with a default text      | stays                                           |
      | with a text that a former owner wrote         | stays                                           |
      | with a text that an orga or a judge wrote     | stays                                           |

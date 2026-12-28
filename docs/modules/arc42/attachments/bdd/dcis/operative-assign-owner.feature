Feature: Assigning an operative to another handler
  As an orga, a judge, or an admin
  I want to assign an operative to the user profile of another handler
  So that the campaign decides who plays an operative, and no player can take one over

  Scenario Outline: Assigning a new owner successfully
    Given A user is logged in with the role <role>
    And the operative is <state> and <owner>
    When The user opens the page "Assign a new owner" from the detail page of the operative
    And the user chooses the user profile of a handler and saves
    Then The operative belongs to the chosen user profile and no longer to a former owner
    And The operative keeps its name, its description, and its status
    And The history of the operative has the public entry "Assigned operative to a new owner" or the text of the user, which names no owner
    And The history of the operative has a private entry with the UUID of the user profile of the former owner, or "none", and the UUID of the one of the new owner

    Examples:
      | role  | state                     | owner            |
      | orga  | active                    | has an owner     |
      | judge | active                    | has an owner     |
      | admin | active                    | has an owner     |
      | orga  | active                    | has no owner     |
      | judge | retired                   | has an owner     |
      | orga  | pseudonymized and retired | has an owner     |
      | judge | pseudonymized and retired | has an owner     |
      | admin | pseudonymized and retired | has an owner     |
      | admin | pseudonymized and retired | has no owner     |

  Scenario Outline: Reading who owned the operative before and after an assignment
    Given An orga, a judge, or an admin has assigned the operative to another handler
    When <user> opens the tab "History" of the operative or reads the history with the REST API
    Then The history <shows> the UUIDs of the user profiles of the former and the new owner
    And The history shows no name of either of them

    Examples:
      | user                               | shows           |
      | an orga                            | shows           |
      | a judge                            | shows           |
      | an admin                           | shows           |
      | the new owner                      | shows           |
      | the former owner                   | does not show   |
      | another handler                    | does not show   |
      | a user without a login             | does not show   |

  Scenario: The assignment appears in the history of both user profiles
    Given The operative has an owner
    When An orga, a judge, or an admin assigns the operative to another handler
    Then The history of the user profile of the former owner has the entry "Handed over an operative" with the UUID of the operative
    And The history of the user profile of the new owner has the entry "Took over an operative" with the UUID of the operative
    And Neither entry names the other handler
    And Both entries name the orga, the judge, or the admin as their creator

  Scenario: Taking over an operative without an owner
    Given The operative has no owner
    When An orga, a judge, or an admin assigns the operative to a handler
    Then The history of the user profile of the new owner has the entry "Took over an operative" with the UUID of the operative
    And No other user profile gets an entry

  Scenario: A refused assignment leaves no trace in the histories
    Given An orga, a judge, or an admin attempts to assign an operative
    When The assignment is refused, fails, or names the present owner
    Then Neither the history of the operative nor the history of a user profile gets an entry

  Scenario: The UUID of an owner in the history leads to the user profile
    Given A user is logged in with the role orga, judge, or admin
    And the history of the operative names the UUID of an owner
    When The user searches the list of the user profiles for this UUID
    Then The list shows the user profile of this owner
    And The list is empty if the user profile has been deleted after its retention period

  Scenario: The new owner continues with a deleted operative
    Given The operative is pseudonymized and retired
    And an orga, a judge, or an admin has assigned it to the user profile of a handler
    When The new owner reactivates the operative and enters a name and a description
    Then The operative is an active operative of the new owner with the new name and the new description
    And The data that the deletion removed is not restored

  Scenario: The former owner has no rights after the assignment
    Given An orga, a judge, or an admin has assigned the operative to another handler
    When The former owner attempts to edit, retire, delete, or reactivate the operative
    Then The user receives the page "Access denied" and the REST API answers 403
    And The operative remains unchanged

  Scenario: A player cannot take over an operative
    Given A user is logged in as a handler without the role orga, judge, or admin
    When The user attempts to assign an operative to the own user profile, active or deleted, with or without an owner
    Then The detail page offers no action "Assign owner"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative keeps its owner, or stays without one

  Scenario: The owner cannot pass on the own operative
    Given A user is logged in as the handler of the operative without the role orga, judge, or admin
    When The user attempts to assign the operative to another user profile
    Then The detail page offers no action "Assign owner"
    And The user receives the page "Access denied" and the REST API answers 403
    And The operative stays assigned to the user

  Scenario: Assigning a new owner without a login
    Given A user is not logged in
    When The user attempts to assign a new owner to an operative
    Then The user is led to the home page with the notice that a login is needed, and the REST API answers 401
    And The operative remains unchanged

  Scenario: Assigning the present owner again changes nothing
    Given A user is logged in with the role orga, judge, or admin
    When The user chooses the present owner of the operative and saves
    Then The operative remains unchanged, and its history gets no entry

  Scenario: Assigning a new owner fails because the chosen profile is no active handler
    Given A user is logged in with the role orga, judge, or admin
    When The user saves without a profile, with an unknown or deactivated profile, or with a profile without the role handler
    Then The page is shown again with the error at the field "New owner" and the entered text of the history entry
    And The REST API answers 422
    And The operative keeps its owner, or stays without one

  Scenario: Assigning a new owner fails because the new owner has an operative of the same name
    Given A user is logged in with the role orga, judge, or admin
    And the chosen handler owns another operative with the name of the operative
    When The user saves the new owner
    Then The page is shown again with the error that the name is taken
    And The operative keeps its owner, or stays without one

  Scenario: Assigning a new owner fails due to the operative not existing
    Given A user is logged in with the role orga, judge, or admin
    When The user attempts to assign a new owner to an operative that does not exist, or names another faction than the one of the operative
    Then The user is led back with the notice that the page does not exist
    And The REST API answers 404

  Scenario: The new owner gets a copy of a portrait that somebody else still uses
    Given The uploaded portrait of the operative is also the image of another operative, a mission, a report, or a note to operatives
    When An orga, a judge, or an admin assigns the operative to another handler
    Then The operative shows a copy of the portrait that belongs to the new owner
    And The original image stays with its owner
    And The original image is still shown after the new owner has deleted the operative

  Scenario Outline: Reading the private history from before an assignment
    Given The history of the operative has private entries of the former owner from before the assignment
    And An orga, a judge, or an admin has assigned the operative to another handler
    When <user> opens the tab "History" of the operative or reads the history with the REST API
    Then The history <private> the private entries of the former owner from before the assignment that are no legal entries
    And The history <creator> who wrote the public entries from before the assignment

    Examples:
      | user             | private       | creator       |
      | the new owner    | does not show | does not show |
      | another handler  | does not show | does not show |
      | an orga          | shows         | shows         |
      | a judge          | shows         | shows         |
      | an admin         | shows         | shows         |
      | the former owner | shows         | shows         |

  Scenario: The same handler gets an operative back
    Given An operative was assigned from a first handler to a second handler and then back to the first handler
    When The first handler opens the tab "History" of the operative
    Then The history shows the private entries since the last assignment and the private entries that the first handler wrote
    And The history shows no private entry that the second handler wrote

Feature: Assigning activities to an upcoming decision point
  As an orga or admin
  I want to preassign missions and secretly link notes to an unrated decision point
  So that their reported outcomes can inform its later rating

  Scenario Outline: Preassigning missions for the published planning
    Given a user is logged in with only the <role> role
    And the upcoming unrated decision point is assigned to factions alpha and bravo
    And the following missions belong to those factions:
      | mission | faction |
      | first   | alpha   |
      | second  | bravo   |
    When the user assigns those missions to the decision point
    Then the assignments are saved
    And the public decision point lists those missions as activities to be rated

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario Outline: Secretly preassigning public rumour notes
    Given a user is logged in with only the <role> role
    And an upcoming unrated decision point and public rumour notes exist
    When the user assigns the following notes to the decision point:
      | note   |
      | first  |
      | second |
    Then the assignments are saved and visible only to orga users and admins
    And the notes remain public rumour documents
    And their associations are absent from public decision point and note lists, tiles, and details

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Assigning a mission outside the decision point's faction scope
    Given a user is logged in as an orga or admin
    And the decision point is assigned to faction alpha
    And a mission is assigned only to faction bravo
    When the user assigns that mission to the decision point
    Then the user receives a faction-scope validation error and the assignments remain unchanged

  Scenario: Assigning a multi-faction mission with a matching faction
    Given a user is logged in as an orga or admin
    And the decision point is assigned to faction alpha
    And a mission is assigned to factions alpha and bravo
    When the user assigns the mission to the decision point
    Then the mission assignment is saved
    And only outcomes for faction alpha are eligible for this decision point's rating

  Scenario Outline: Assigning activities without permission
    Given a user is logged in with neither orga nor admin permission
    When the user attempts to assign a <activity> to a decision point
    Then access is denied
    And no assignment is saved or secret note association disclosed

    Examples:
      | activity           |
      | mission            |
      | note to operatives |

  Scenario Outline: Assigning activities anonymously
    Given a user is not logged in
    When the user attempts to assign a <activity> to a decision point
    Then authentication is required and no assignment is saved
    And no secret note association is disclosed

    Examples:
      | activity           |
      | mission            |
      | note to operatives |

  Scenario: Assigning an unknown activity
    Given a user is logged in as an orga or admin
    When the user assigns an activity that does not exist
    Then the user receives a not-found message and no assignment is saved

  Scenario: Assigning activities when the system fails
    Given a user is logged in as an orga or admin
    When the user saves activity assignments and the operation fails
    Then the user receives an error message and the saved assignments remain unchanged

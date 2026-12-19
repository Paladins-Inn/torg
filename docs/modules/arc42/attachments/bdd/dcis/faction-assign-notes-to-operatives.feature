Feature: Assigning notes to operatives to factions
  As an orga or admin
  I want to assign a note to operatives to one or more factions
  So that the note is associated with those factions

  Scenario: Assigning a note to a faction successfully
    Given a user is logged in as an orga or admin
    And the note to operatives and faction exist
    When the user assigns the note to the faction
    Then the note is associated with the selected faction

  Scenario Outline: Assigning a note to another faction
    Given a user is logged in as <role>
    And the following factions exist:
      | faction |
      | alpha   |
      | bravo   |
      | charlie |
    And the note to operatives is already assigned to faction alpha
    When the user assigns the note to the following factions:
      | faction |
      | bravo   |
      | charlie |
    Then the note has exactly the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
      | charlie |

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Assigning a note without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to assign a note to a faction
    Then access is denied and the note's faction assignments remain unchanged

  Scenario: Assigning a note with an unknown faction in the list
    Given a user is logged in as an orga or admin
    And faction alpha exists but faction missing does not
    When the user assigns the note to the following factions:
      | faction |
      | alpha   |
      | missing |
    Then the user receives a faction-validation error
    And none of the requested faction assignments is saved

  Scenario: Assigning a note when the system fails
    Given a user is logged in as an orga or admin
    When the user assigns a note to a faction and the operation fails
    Then the user receives an error message and the note's faction assignments remain unchanged

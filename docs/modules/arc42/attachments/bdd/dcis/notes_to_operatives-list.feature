Feature: Listing notes to operatives
  As an anonymous or logged-in user
  I want to browse public campaign rumours as a list or tiles
  So that I can discover informal hooks in the world's history

  Scenario: Listing notes anonymously
    Given a user is not logged in
    When the user requests the note list
    Then the list contains active public campaign notes
    And each entry shows its title, rumour summary, and assigned factions
    And no management actions are shown

  Scenario Outline: Browsing notes with any logged-in role
    Given a user is logged in with only the <role> role
    When the user requests the note <presentation>
    Then the page shows active public notes regardless of the user's operative or faction
    And management actions appear only for orga and admins

    Examples:
      | role      | presentation |
      | user      | list         |
      | handler   | list         |
      | commander | list         |
      | judge     | list         |
      | orga      | list         |
      | admin     | list         |
      | user      | tiles        |
      | handler   | tiles        |
      | commander | tiles        |
      | judge     | tiles        |
      | orga      | tiles        |
      | admin     | tiles        |

  Scenario: Viewing note tiles anonymously
    Given a user is not logged in
    When the user requests the note tile page
    Then the page shows tiles instead of a list
    And each tile shows public rumour data and assigned factions
    And no management actions are shown

  Scenario Outline: Listing deleted notes for management
    Given a user is logged in with only the <role> role
    When the user requests the note list including deleted entries
    Then the list includes active and deleted notes
    And deleted notes offer restoration actions

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Excluding deleted notes from public browsing
    Given a user is neither an orga nor an admin
    And active and deleted notes exist
    When the user requests the public note list or tile page
    Then only active notes are shown

  Scenario: Browsing notes without revealing secret decision point associations
    Given a user has neither orga nor admin permission
    And active public notes are secretly assigned to upcoming decision points
    When the user requests the note list or tile page
    Then public rumour data is shown without secret decision point association metadata

  Scenario: Listing notes when none exist
    Given a user is not logged in
    And no active notes exist
    When the user requests the note list
    Then the page shows an empty result

  Scenario: Listing notes when the system fails
    Given a user is not logged in
    When the user requests the note list and the operation fails
    Then the user receives an error message instead of an empty result

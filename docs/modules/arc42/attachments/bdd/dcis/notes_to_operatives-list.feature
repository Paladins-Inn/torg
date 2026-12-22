Feature: Listing notes to operatives
  As an orga, judge, admin, handler, or commander
  I want to browse the notes to operatives that I may see as a list or tiles
  So that I can discover informal hooks in the world's history

  Scenario: Listing notes anonymously
    Given a user is not logged in
    When the user requests the note list
    Then access is denied and no note is listed

  Scenario Outline: Browsing notes as a manager
    Given a user is logged in with only the <role> role
    And active notes exist with publish dates in the past and in the future
    When the user requests the note <presentation>
    Then the page shows all active notes, including those before their publish date
    And each entry shows its internal note
    And management actions appear only for orga and admins

    Examples:
      | role  | presentation |
      | judge | list         |
      | orga  | list         |
      | admin | list         |
      | judge | tiles        |
      | orga  | tiles        |
      | admin | tiles        |

  Scenario Outline: Browsing notes as a handler
    Given a user is logged in with only the handler role
    And the user has an active operative of faction alpha
    And active notes exist for faction alpha and for faction bravo
    When the user requests the note <presentation>
    Then the page shows only the notes of faction alpha whose publish date has passed
    And no internal note and no management actions are shown

    Examples:
      | presentation |
      | list         |
      | tiles        |

  Scenario Outline: Browsing notes as a handler without a fitting operative
    Given a user is logged in with only the handler role
    And the user has no active operative of any faction of the notes
    When the user requests the note <presentation>
    Then the page shows no note

    Examples:
      | presentation |
      | list         |
      | tiles        |

  Scenario Outline: Browsing notes as a commander
    Given a user is logged in with only the commander role
    And active notes exist with publish dates in the past and in the future
    When the user requests the note <presentation>
    Then the page shows the notes whose publish date has passed
    And no internal note and no management actions are shown

    Examples:
      | presentation |
      | list         |
      | tiles        |

  Scenario: Browsing notes as a user without further role
    Given a user is logged in with only the user role
    When the user requests the note list
    Then the page shows no note

  Scenario Outline: Listing deleted notes for management
    Given a user is logged in with only the <role> role
    When the user requests the note list including deleted entries
    Then the list includes active and deleted notes
    And deleted notes offer restoration actions only to orga and admin users

    Examples:
      | role  |
      | orga  |
      | judge |
      | admin |

  Scenario: Excluding deleted notes from browsing without management permission
    Given a user is neither an orga, a judge, nor an admin
    And active and deleted notes exist
    When the user requests the note list or tile page
    Then only active notes that the user may see are shown

  Scenario: Browsing notes without revealing secret decision point associations
    Given a user has neither orga nor admin permission
    And visible notes are secretly assigned to upcoming decision points
    When the user requests the note list or tile page
    Then the note data is shown without secret decision point association metadata

  Scenario: Listing notes when none exist
    Given a user is logged in as an orga, judge, or admin
    And no active notes exist
    When the user requests the note list
    Then the page shows an empty result

  Scenario: Listing notes when the system fails
    Given a user is logged in as an orga, judge, or admin
    When the user requests the note list and the operation fails
    Then the user receives an error message instead of an empty result

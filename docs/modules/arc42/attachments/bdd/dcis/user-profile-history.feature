Feature: The history of a user profile
  As a user profile owner, judge, orga, or admin
  I want to read the history of a user profile and to add entries to it
  So that changes and notes are traceable, and every reader sees only the entries meant for the reader

  Scenario: The history records the events of the profile
    Given a user profile
    When the profile is created, renamed, or given other roles, locked, unlocked, closed, restored, linked to Discord, or given, changed, or relieved of an API key
    Then the history gets one entry for each event with its type, its time, and its creator, if there is one
    And a role synchronisation without a difference writes no entry

  Scenario Outline: Reading entries by their visibility
    Given a history entry with the visibility <visibility>
    When <reader> opens the history of the user profile
    Then the entry is <result>

    Examples:
      | visibility | reader                                               | result |
      | public     | every reader of the history                          | shown  |
      | private    | the owner of the user profile                        | shown  |
      | private    | the creator of the entry                             | shown  |
      | private    | an admin, a judge, or an orga                        | shown  |
      | private    | a viewer of the public profile who is none of these  | hidden |
      | secret     | an admin, a judge, or an orga                        | shown  |
      | secret     | the owner of the user profile                        | hidden |
      | secret     | the creator of the entry, who is none of these roles | hidden |

  Scenario: Reading the history of a public user profile anonymously
    Given a user is not logged in
    And the user profile is publicly visible
    When the user opens the history of the user profile
    Then the history shows the public entries only

  Scenario: Reading the history of a user profile that the user may not see
    Given a user is logged in
    And the user may not see the user profile
    When the user requests the history of the user profile
    Then the user profile is reported as not found

  Scenario Outline: Adding a manual entry
    Given a user is logged in
    And the user has the <role> role
    When the user adds an entry with the visibility <visibility> and a text to the history of a user profile that the user may read
    Then the entry is <result>

    Examples:
      | role      | visibility | result                     |
      | admin     | public     | stored                     |
      | admin     | private    | stored                     |
      | admin     | secret     | stored                     |
      | judge     | public     | stored                     |
      | judge     | private    | stored                     |
      | judge     | secret     | stored                     |
      | orga      | private    | stored                     |
      | orga      | secret     | stored                     |
      | orga      | public     | refused with access denied |
      | handler   | public     | stored                     |
      | handler   | private    | stored                     |
      | handler   | secret     | refused with access denied |
      | commander | private    | refused with access denied |

  Scenario: Adding an entry with invalid data
    Given a user is logged in
    And the user may add an entry to the history of a user profile
    When the user sends an entry without a visibility, without a text, or with a text that is too long
    Then the form shows the errors at the fields, keeps the input, and answers 422
    And no entry is stored

  Scenario: Adding an entry to the history of a user profile that the user may not read
    Given a user is logged in
    And the user may not read the history of the user profile
    When the user attempts to add an entry
    Then the user profile is reported as not found, and nothing changes

  Scenario: Existing entries survive the switch to the shared history
    Given the history entries of the user profiles, with their visibility and their manual entries
    When the DCIS runs on the shared history of torg-security
    Then every entry is readable in the history of its profile with the same visibility
    And the entries of the other data objects stay in their own history

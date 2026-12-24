Feature: Creating a mission
  As an orga or admin
  I want to create an official mission
  So that headquarters can coordinate the operation

  Scenario: Creating a mission successfully
    Given a user is logged in
    And the user is an orga or admin
    And the mission data is valid
    And at least one faction exists
    When the user creates the mission with at least one faction
    Then the mission is created and available for planning
    And the user is led to the detail page of the mission

  Scenario: Creating a mission without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user opens or submits the form for a new mission
    Then access is denied and no mission is created
    And the mission list shows the user no create button

  Scenario: Creating a mission with invalid data
    Given a user is logged in
    And the user is an orga or admin
    When the user submits invalid mission data
    Then the form shows the validation errors and no mission is created

  Scenario: Creating a mission when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user creates the mission and the operation fails
    Then the user receives an error message and no partial mission is saved

  Scenario Outline: Creating a mission with faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the mission data is valid
    And factions alpha and bravo exist
    When the user creates a mission with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the mission is created with exactly those faction assignments

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario Outline: Creating a mission as a judge or another user without orga or admin permission
    Given a user is logged in as <role> and is neither an orga nor an admin
    When the user creates a mission with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then access is denied and no mission or faction assignments are created

    Examples:
      | role   |
      | judge  |
      | player |

  Scenario Outline: Creating a mission without a faction
    Given a user is logged in as <role>
    And the mission data is valid
    When the user creates a mission <faction_set>
    Then the user receives a validation error stating that a mission needs at least one faction
    And no mission is created

    Examples:
      | role  | faction_set                  |
      | orga  | without any faction          |
      | orga  | with an empty faction list   |
      | admin | without any faction          |
      | admin | with an empty faction list   |

  Scenario: Entering the start of a mission as a date
    Given a user is logged in as an orga
    When the user creates a mission with the start 1 January 2027
    Then the mission starts at 00:00 of 1 January 2027 in the time zone of the user
    And the start is stored in UTC

  Scenario Outline: Choosing the period of a mission with the period picker
    Given a user is logged in as an orga
    When the user enters <months> months, <weeks> weeks, and <days> days
    Then the mission is stored with the period <period>
    And the form shows the end of the mission for the start and the period

    Examples:
      | months | weeks | days | period |
      | 3      | 0     | 0    | P3M    |
      | 0      | 2     | 0    | P14D   |
      | 1      | 1     | 3    | P1M10D |

  Scenario Outline: Choosing a period with a quick pick
    Given a user is logged in as an orga
    And JavaScript is available
    When the user chooses the quick pick <pick>
    Then the fields months, weeks, and days show <months>, <weeks>, and <days>
    And the end of the mission is shown and announced through the live region

    Examples:
      | pick     | months | weeks | days |
      | 1 week   | 0      | 1     | 0    |
      | 2 weeks  | 0      | 2     | 0    |
      | 1 month  | 1      | 0     | 0    |
      | 3 months | 3      | 0     | 0    |

  Scenario: Creating a mission with an empty or invalid period
    Given a user is logged in as an orga
    When the user enters a period whose months, weeks, and days are all zero, or a field that is no whole number of zero or more
    Then the form shows the error at the period and no mission is created

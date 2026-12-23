Feature: Managing the shared campaign as an orga
  As an orga
  I want the same campaign record permissions as an admin
  So that I can manage the shared campaign without being an admin

  Scenario Outline: Managing campaign records without ownership
    Given a user is logged in with only the orga role
    And the <record> has valid data and the state required for <operation>
    And the user is not its owner or mission commander
    And all other validation, faction, and participation checks pass
    When the user performs <operation> on the <record>
    Then the operation succeeds with the same result available to an admin

    Examples:
      | record             | operation |
      | mission            | create    |
      | mission            | view      |
      | mission            | edit      |
      | mission            | delete    |
      | mission            | undelete  |
      | note to operatives | create    |
      | note to operatives | view      |
      | note to operatives | edit      |
      | note to operatives | delete    |
      | note to operatives | undelete  |
      | briefing           | create    |
      | briefing           | view      |
      | briefing           | edit      |
      | briefing           | delete    |
      | briefing           | undelete  |
      | debrief            | create    |
      | debrief            | view      |
      | debrief            | edit      |
      | debrief            | delete    |
      | debrief            | undelete  |
      | report             | create    |
      | report             | view      |
      | report             | edit      |
      | report             | delete    |
      | report             | undelete  |
      | faction            | create    |
      | faction            | edit      |

  Scenario Outline: Browsing all campaign records
    Given a user is logged in with only the orga role
    And active and deleted <record> records exist
    When the user requests the list of the <record> records including deleted entries
    Then all permitted active and deleted records are shown as tiles as they would be for an admin
    And the page offers the same record management actions

    Examples:
      | record             |
      | mission            |
      | note to operatives |
      | briefing           |
      | debrief            |
      | report             |

  Scenario: Scheduling without bypassing participant restrictions
    Given a user is logged in with only the orga role
    And a user blacklist, arbitration-blocklist, or briefing-specific handler block prevents participation
    When the user schedules the briefing's gaming session
    Then the user receives a blocked-participation error
    And the saved schedule remains unchanged

  Scenario: Keeping privileges outside campaign management unchanged
    Given a user is logged in with only the orga role
    And the user has no separate permission to manage another user's profile
    When the user attempts to modify that user's private profile
    Then the profile is reported as not found, like a missing one, and remains unchanged
    And a publicly visible profile of another user answers with the page "Access denied" instead

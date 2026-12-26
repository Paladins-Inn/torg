Feature: Linking a user profile to a Discord account
  As the owner of an active user profile
  I want to link my Discord account to my user profile with a one-time code
  So that the bot of the DCIS knows me and can send me messages

  Scenario: Creating a link code
    Given a user is logged in
    And the user owns an active user profile
    When the user chooses "Create link code" in the section Discord of the own user profile
    Then the page shows the code and the command "/link <code>" once
    And the code is valid for ten minutes and works once
    And the DCIS stores only a keyed digest of the code, and a new code replaces the earlier one

  Scenario: Linking with the code
    Given a user created a link code
    When the user sends the command /link with the code to the Discord application of the DCIS
    Then the user profile stores the Discord ID, encrypted, with a keyed digest for the lookup
    And the bot answers privately that the account is linked, in the language that Discord sends with the interaction
    And the code is deleted, and the history of the user profile records "Discord account linked"
    And the profile page shows "Linked to the Discord account" for the owner and for an admin only

  Scenario Outline: Refusing a link
    Given a user sends the command /link to the Discord application of the DCIS
    When the code is <code>
    Then the bot answers privately that the link failed, and the user profile stays unchanged

    Examples:
      | code                                                       |
      | malformed, unknown, or used already                        |
      | expired                                                    |
      | issued for a user profile that is locked or closed         |
      | sent from a Discord account that another user profile uses |

  Scenario: Removing the link
    Given a user is logged in
    And the own user profile is linked to a Discord account
    When the user chooses "Remove link"
    Then the Discord ID is removed from the user profile
    And the history of the user profile records "Discord link removed"

  Scenario: An admin removes the link of another user profile
    Given a user is logged in
    And the user is an admin
    When the admin removes the Discord link of another user profile
    Then the Discord ID is removed, and a judge never sees or removes it

  Scenario: Creating a link code without permission
    Given a user is logged in
    And the user does not own the user profile, or the user profile is locked or closed
    When the user attempts to create a link code for the user profile
    Then access is denied, or the user profile is reported as not found if the user may not see it
    And no code is created

  Scenario: Using the interactions endpoint without the profile discord-bot
    Given the DCIS runs without the profile discord-bot
    When Discord or any client sends a request to /discord/interactions
    Then the endpoint answers 404

  Scenario: Using the interactions endpoint with an invalid request
    Given the DCIS runs with the profile discord-bot
    When a client sends a request without a valid Ed25519 signature, a replayed request, or a body larger than 64 KiB
    Then the endpoint refuses the request, and a body that is too large answers 413 before the signature is verified

  Scenario: Notifications go to the linked account
    Given the notifications of the arbitrations are switched on
    And the user profile is linked to a Discord account and active
    When the DCIS notifies the user
    Then the bot sends the message to the linked account
    And a locked or closed user profile gets no message by Discord

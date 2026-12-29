Feature: Consenting to the naming of an operative in Core Earth News
  As the handler of an operative
  I want to decide whether the articles of Core Earth News may name my operative
  So that my operative appears in the news only with my consent, and I can end the consent at any time

  Scenario Outline: The consent is off by default
    Given An operative that <origin>
    When The handler of the operative opens its detail page
    Then The page shows that Core Earth News may not name the operative
    And The history of the operative has no legal entry about a consent

    Examples:
      | origin                                                     |
      | a handler has just created                                 |
      | an orga or admin has just created for the own user profile |
      | was created with a REST request that contains a consent    |
      | existed before the DCIS knew the consent                   |

  Scenario: Consenting as the handler with the declaration
    Given A user is logged in as the handler of the operative
    And the operative has no consent
    When The user opens the form of the consent on the detail page
    Then The form shows the current declaration in the language of the user, with its version
    And The checkbox of the declaration is not selected
    When The user selects the checkbox and confirms the form
    Then A toast confirms the action
    And The consent exists from now on, and the detail page shows it with its date and the version of the declaration
    And The history of the operative has the legal entry of the consent
    And The evidence of the consent is stored

  Scenario Outline: Consenting without the declaration is refused
    Given A user is logged in as the handler of the operative
    And the operative has no consent
    When The user consents <way>
    Then The form is shown again with an error at the declaration, and the REST API answers 422
    And The operative has no consent, no legal entry, and no evidence

    Examples:
      | way                                                           |
      | in the form without selecting the checkbox of the declaration |
      | with a REST request that does not confirm the declaration     |
      | with a REST request that names no version of the declaration  |

  Scenario Outline: Only the handler consents, and only the handler and an admin withdraw
    Given An operative with a handler
    When <user> attempts to <action> the consent of the operative
    Then The request is <result>

    Examples:
      | user                                   | action   | result                                |
      | the handler of the operative           | grant    | carried out                           |
      | the handler of the operative           | withdraw | carried out                           |
      | an admin who is the handler            | grant    | carried out                           |
      | an admin who is the handler            | withdraw | carried out                           |
      | an admin who is not the handler        | grant    | refused with access denied            |
      | an admin who is not the handler        | withdraw | carried out on request of the handler |
      | an orga who is not the handler         | grant    | refused with access denied            |
      | an orga who is not the handler         | withdraw | refused with access denied            |
      | a judge who is not the handler         | grant    | refused with access denied            |
      | a judge who is not the handler         | withdraw | refused with access denied            |
      | another handler or a commander         | grant    | refused with access denied            |
      | another handler or a commander         | withdraw | refused with access denied            |
      | the former handler after an assignment | grant    | refused with access denied            |
      | the former handler after an assignment | withdraw | refused with access denied            |
      | a user without a login                 | grant    | refused, because a login is needed    |
      | a user without a login                 | withdraw | refused, because a login is needed    |

  Scenario: Nobody consents for an operative without a handler
    Given The operative has no owner
    When An orga, a judge, or an admin attempts to consent for the operative
    Then The detail page offers no action to consent
    And The user receives the page "Access denied" and the REST API answers 403

  Scenario: Consenting for a deleted operative is refused
    Given A user is logged in as the handler of the operative
    And the operative is pseudonymized and retired
    When The user attempts to consent
    Then The detail page offers no action to consent, and the REST API answers 409
    And The operative remains unchanged

  Scenario: Granting or withdrawing the consent of an operative that does not exist
    Given A user is logged in
    When The user attempts to grant or withdraw the consent of an operative that does not exist
    Then The user is led to the home page with the notice that the page does not exist
    And The REST API answers 404

  Scenario: Editing an operative never changes the consent
    Given A user is logged in as the handler of the operative, an orga, or an admin
    When The user saves the operative on its edit page, or sends an update with the REST API that contains a consent
    Then The consent of the operative stays as it was
    And The history of the operative gets no legal entry

  Scenario: Withdrawing the consent as the handler
    Given A user is logged in as the handler of the operative
    And the operative has a consent
    When The user chooses "Withdraw consent" on the detail page
    Then The page asks for a confirmation and says that published articles stay
    When The user confirms
    Then The consent ends at once, without a reason and without a declaration
    And The history of the operative has the legal entry of the withdrawal
    And The evidence keeps the time of the consent and gets the time of its end

  Scenario: Withdrawing the consent as an admin on request of the handler
    Given A user is logged in with the role admin
    And the user is not the handler of the operative
    And the operative has a consent
    When The user withdraws the consent and confirms that the handler requested it
    Then The consent ends at once
    And The history of the operative has the legal entry of the withdrawal on request, with the admin as its creator

  Scenario: Consenting again after a withdrawal
    Given A user is logged in as the handler of the operative
    And the user has withdrawn the consent of the operative
    When The user consents again
    Then The form asks for the declaration again, and its checkbox is not selected
    And The new consent has a legal entry and an evidence of its own
    And The evidence of the former consent stays unchanged

  Scenario Outline: Repeating a consent or a withdrawal changes nothing
    Given A user is logged in as the handler of the operative
    And the operative has <state>
    When The user sends <request> with the REST API
    Then The REST API answers 204 without a body
    And The operative remains unchanged, and its history gets no entry

    Examples:
      | state                                          | request                        |
      | a consent with the present declaration         | a consent with the declaration |
      | no consent                                     | a withdrawal                   |

  Scenario: The assignment to another handler ends the consent
    Given The operative has a consent
    When An orga, a judge, or an admin assigns the operative to another handler
    Then The consent of the operative ends with the assignment
    And The history of the operative has the legal entry of the end by the assignment, which names neither handler
    And The new handler sees that Core Earth News may not name the operative
    And Only a consent of the new handler with the declaration allows it again

  Scenario: An assignment that changes nothing keeps the consent
    Given The operative has a consent
    When An orga, a judge, or an admin chooses the present owner again, or the assignment is refused
    Then The consent of the operative stays as it was
    And The history of the operative gets no legal entry

  Scenario Outline: The deletion of an operative ends the consent
    Given The operative has a consent
    When <user> deletes the operative by pseudonymizing it
    Then The consent of the operative ends with the deletion
    And The history of the operative has the legal entry of the end by the deletion

    Examples:
      | user                         |
      | the handler of the operative |
      | a judge                      |
      | an admin                     |

  Scenario: The consent is off after the reactivation of a deleted operative
    Given The operative had a consent when it was deleted by pseudonymizing it
    When The handler, a judge, or an admin reactivates the operative
    Then Core Earth News may not name the operative
    And Only a new consent of the handler with the declaration allows it again

  Scenario: Retiring an operative keeps the consent
    Given The operative has a consent
    When The handler, an orga, or an admin retires the operative without deleting it
    Then The consent of the operative stays as it was, also after a reactivation
    And The handler can withdraw it while the operative is retired

  Scenario Outline: Closing the account ends the consents
    Given Several operatives of a handler have a consent
    When <user> closes the account of the handler
    Then The consent of each of these operatives ends with the closing
    And The history of each operative has the legal entry of the end by the closing
    And The consents stay off if the account is opened again

    Examples:
      | user        |
      | the handler |
      | an admin    |

  Scenario: The deletion of the user profile ends a consent that still exists
    Given The operative still has a consent, although the account of its handler is closed
    And the retention period of the closed account is over and no retention hold applies
    When The deletion of the user profile runs
    Then The consent of the operative ends
    And The history of the operative has the legal entry of the end by the deletion, without a creator
    And The legal entries that the user wrote lose their creator and keep their text and their time

  Scenario Outline: Every beginning and every end of a consent has a legal entry
    Given An operative
    When <event>
    Then The history of the operative has a private legal entry with the text "<entry>" and its time
    And The creator of the entry is <creator>
    And The entry contains no name, no email address, and no text of a user

    Examples:
      | event                                         | entry                                                                            | creator            |
      | the handler consents                          | Granted the consent to be named in Core Earth News, declaration <version>        | the handler        |
      | the handler confirms a new declaration        | Renewed the consent to be named in Core Earth News, declaration <version>        | the handler        |
      | the handler withdraws the consent             | Withdrew the consent to be named in Core Earth News                              | the handler        |
      | an admin withdraws the consent                | Withdrew the consent to be named in Core Earth News on request of the handler    | the admin          |
      | the operative is assigned to another handler  | Ended the consent to be named in Core Earth News: assigned to another handler    | the assigning user |
      | the operative is deleted by pseudonymizing it | Ended the consent to be named in Core Earth News: operative deleted              | the deleting user  |
      | the account of the handler is closed          | Ended the consent to be named in Core Earth News: account of the handler closed  | the closing user   |
      | the user profile of the handler is deleted    | Ended the consent to be named in Core Earth News: operative deleted              | nobody             |

  Scenario Outline: Without its legal entry, the action does not take place
    Given The operative has <state>
    And the legal entry or the evidence cannot be written
    When A user who may do so attempts to <action>
    Then The user gets an error message that the action did not take place
    And The operative, its owner, its consent, its history, and the evidence remain unchanged
    And No event about the action leaves the DCIS

    Examples:
      | state      | action                                    |
      | no consent | grant the consent                         |
      | a consent  | withdraw the consent                      |
      | a consent  | assign the operative to another handler   |
      | a consent  | delete the operative by pseudonymizing it |
      | a consent  | close the account of the handler          |

  Scenario: Nobody writes, changes, or removes a legal entry by hand
    Given The history of the operative has legal entries about the consent
    When A user, also an admin, looks for a way to add, change, or remove a legal entry
    Then Neither the web UI nor the REST API offers one
    And A text of the user for the history of an assignment replaces only the public entry, never the legal entry

  Scenario Outline: Who sees whether an operative has a consent
    Given An operative, with or without a consent
    When <user> opens the detail page of the operative or reads it with the REST API
    Then The answer <shows> whether the operative has a consent

    Examples:
      | user                         | shows         |
      | the handler of the operative | shows         |
      | an orga                      | shows         |
      | a judge                      | shows         |
      | an admin                     | shows         |
      | another handler              | does not show |
      | a commander                  | does not show |
      | a user without a login       | does not show |

  Scenario Outline: Who reads the legal entries about a consent
    Given The history of the operative has legal entries about the consent
    When <user> opens the tab "History" of the operative or reads the history with the REST API
    Then The history shows <entries>

    Examples:
      | user                                   | entries                                     |
      | the handler who always owned it        | all legal entries                           |
      | the new handler after an assignment    | all legal entries, without older creators   |
      | an orga                                | all legal entries                           |
      | a judge                                | all legal entries                           |
      | an admin                               | all legal entries                           |
      | the former handler after an assignment | only the legal entries that this user wrote |
      | another handler                        | no legal entry                              |
      | a user without a login                 | no legal entry                              |

  Scenario: The evidence of a consent
    Given A user is logged in as the handler of the operative
    When The user consents with the declaration
    Then The evidence holds the time, the UUID of the user profile, the UUID of the operative, the version and the language of the declaration, and the name and the email address of the user
    And The email address is stored only encrypted
    And A later change of the name or the email address in the user profile does not change the evidence
    And The wording of every version of the declaration that a user confirmed stays available

  Scenario Outline: Only an admin reads the evidence
    Given The evidence of a consent
    When <user> attempts to read it
    Then The evidence is <result>

    Examples:
      | user                         | result    |
      | an admin                     | shown     |
      | the handler of the operative | not shown |
      | an orga                      | not shown |
      | a judge                      | not shown |
      | another handler              | not shown |
      | a user without a login       | not shown |

  Scenario Outline: The evidence stays for three years after the deletion of the user profile
    Given A user who <consent>
    When The user profile is deleted after its retention on <deletion>
    Then The evidence <evidence>
    And All other data of the user profile is deleted as without a consent

    Examples:
      | consent                                | deletion   | evidence                                                            |
      | gave a consent that existed until then | 2030-03-15 | stays until 2033-12-31, and the first run after that day deletes it |
      | gave a consent and withdrew it before  | 2030-03-15 | stays until 2033-12-31, and the first run after that day deletes it |
      | gave a consent that existed until then | 2030-12-31 | stays until 2033-12-31, and the first run after that day deletes it |
      | never gave a consent                   | 2030-03-15 | does not exist                                                      |

  Scenario Outline: An admin holds the deletion of an evidence
    Given The evidence of a consent
    When <user> attempts to hold its deletion, or to lift the hold
    Then The request is <result>

    Examples:
      | user                         | result      |
      | an admin                     | carried out |
      | the handler of the operative | refused     |
      | an orga                      | refused     |
      | a judge                      | refused     |
      | a user without a login       | refused     |

  Scenario: A held evidence stays after its period
    Given The period of an evidence is over, and an admin holds its deletion
    When The daily run deletes the evidences
    Then The held evidence stays
    And After an admin has lifted the hold, the next daily run deletes it

  Scenario: A failed deletion of an evidence is repeated
    Given The period of several evidences is over
    When The deletion of one of them fails
    Then The others are deleted anyway
    And The next daily run deletes the remaining one

  Scenario: A new version of the declaration keeps the existing consents
    Given The operative has a consent with the declaration of an earlier version
    When The DCIS uses a new version of the declaration
    Then The consent stays with the version and the content that the handler confirmed
    And The detail page shows the handler the confirmed version and offers the new one to confirm
    And The handler can withdraw the consent without confirming the new version

  Scenario: Confirming a new version of the declaration
    Given A user is logged in as the handler of the operative
    And the operative has a consent with the declaration of an earlier version
    When The user confirms the declaration of the new version
    Then The consent has the new version
    And The history of the operative has the legal entry of the renewal
    And The renewal has an evidence of its own, and the earlier evidence stays with its version

  Scenario: The declaration changed while its form was open
    Given A user is logged in as the handler of the operative
    And the user has opened the form of the consent with the declaration of an earlier version
    When The user confirms the form after the DCIS has started to use a new version
    Then The consent is not stored
    And The form shows the new declaration with the message that the text has changed, and its checkbox is not selected
    And The REST API answers 409 to a consent with an earlier version

  Scenario: Other systems learn only whether a consent exists
    Given An operative
    When The consent of the operative begins or ends
    Then The DCIS sends the event of the changed operative after the change is stored, with the present state of the consent
    And The event contains neither the evidence, the version of the declaration, nor the reason of the end

  Scenario: The event of a changed consent is sent again
    Given The consent of an operative began or ended
    When Two hours have passed, and again every two hours until 24 hours after the change
    Then One of the replicas of the DCIS sends the event with the present state of the operative again
    And The history of the operative gets no entry
    And A receiver that has processed a later version of the operative ignores the event

  Scenario Outline: Sending all consents again
    Given Several operatives have a consent, and others have none
    When <user> lets the DCIS send all consents again
    Then The request is <result>
    And The DCIS sends the event of every operative with a consent again only if the request is carried out
    And The history of the operatives gets no entry

    Examples:
      | user                        | result      |
      | an admin                    | carried out |
      | an admin for the second time | carried out |
      | the handler of an operative | refused     |
      | an orga                     | refused     |
      | a judge                     | refused     |
      | a user without a login      | refused     |

  Scenario: The declaration covers Discord
    Given A user is logged in as the handler of the operative
    When The user opens the form of the consent
    Then The declaration says that Core Earth News may publish the articles in full on its website and on Discord
    And The declaration says that Torganized Play can change or withdraw articles on Discord only while it has access to the channels

  Scenario: A consent to an earlier declaration
    Given The operative has a consent to the version 2026-12-28 of the declaration
    When The handler of the operative opens its detail page
    Then The page shows that the consent exists, with the version 2026-12-28
    And The page offers to confirm the new declaration
    And The consent stays valid for the content of its version, without the publication on Discord, until the handler confirms the new one

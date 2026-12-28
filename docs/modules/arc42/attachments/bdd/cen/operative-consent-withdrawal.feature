Feature: Ending the consent to name an operative
  As the handler of an operative in the DCIS
  I want Core Earth News to respect the end of my consent
  So that no new article names my operative, and the editors know about it

  Scenario Outline: The end of the consent in every state of an article about the operative
    Given The operative had a consent, and the article about it is <article>
    When Core Earth News receives the event that the operative has no consent any more
    Then The article is <result>
    And The editors of its faction get <notice>

    Examples:
      | article                        | result                                              | notice                            |
      | a draft that no editor changed | deleted                                             | no notice                         |
      | in the state "IN_EDIT"         | kept with its text, and it cannot be released       | the notice that the consent ended |
      | in the state "RELEASED"        | kept, and readers still see it                      | the notice that the consent ended |
      | in the state "WITHDRAWN"       | kept with its text, and it cannot be released again | the notice that the consent ended |

  Scenario Outline: The end of the consent in articles about other objects
    Given An article about a <source> links to the operative and is in the state "<state>"
    When Core Earth News receives the event that the operative has no consent any more
    Then The article keeps its text and its state and gets the notice that the consent ended
    And <result>

    Examples:
      | source             | state     | result                                                          |
      | mission            | IN_EDIT   | An editor can release the article only without the link         |
      | report             | RELEASED  | Readers still see the article                                   |
      | note to operatives | WITHDRAWN | An editor can release the article again only without the link   |

  Scenario Outline: Every end of a consent has the same effect
    Given The operative had a consent
    When The consent ends in the DCIS because <reason>
    Then Core Earth News removes the name, the description, the XP, and the address of the portrait from its copy
    And The unedited draft about the operative is deleted
    And The link picker does not offer the operative any more

    Examples:
      | reason                                         |
      | the handler withdrew it                        |
      | an admin withdrew it on request of the handler |
      | the operative was assigned to another handler  |
      | the operative was deleted by pseudonymizing it |
      | the account of the handler was closed          |
      | the user profile of the handler was deleted    |

  Scenario: The deletion of the operative gives the stronger notice
    Given The operative had a consent, and an edited article about it exists
    When Core Earth News receives the event that the operative is pseudonymized and has no consent any more
    Then The article gets the notice that the data of a person was removed, and not the one that the consent ended
    And The article cannot be released

  Scenario: Acknowledging the notice does not replace the consent
    Given An edited article about the operative has the notice that the consent ended
    When An editor acknowledges the notice
    Then The notice is removed
    And The article still cannot be released without a consent

  Scenario: Editing a released article after the end of the consent
    Given The article about the operative was released while the consent existed
    And The consent has ended
    When An editor changes the text of the released article and saves
    Then The change is stored, and the article stays released

  Scenario: Withdrawing a released article after the end of the consent
    Given The article about the operative was released while the consent existed
    And The consent has ended
    When An editor withdraws the article
    Then Readers do not see the article any more
    And No editor can release it again without a new consent

  Scenario: The end of the consent meets an editor who saves the draft
    Given An editor has opened the unedited draft about the operative
    When The event of the end of the consent and the change of the editor arrive at the same moment
    Then Either the draft is deleted and the editor gets the own text back, or the edited article stays with the notice
    And The article cannot be released

  Scenario: A repeated or an outdated event changes nothing
    Given Core Earth News has processed the end of the consent
    When The same event or an earlier event of the operative arrives
    Then The operative still has no consent in Core Earth News
    And No article gets a second notice, and no draft is created

  Scenario Outline: The end of the consent meets an editor of a released article
    Given An editor adds the link to an operative with a consent to a released article
    When The event of the end of the consent and the change of the editor arrive at the same moment, and <first> is first
    Then <result>

    Examples:
      | first      | result                                                                    |
      | the editor | The change is stored, and the article gets the notice that the consent ended |
      | the event  | The change is refused, and readers see the article as before              |

  Scenario: A repeated event finds an article that missed the end of the consent
    Given A released article links to an operative without a consent and never got the notice that the consent ended
    When The event without a consent arrives again
    Then The article gets the notice that the consent ended
    And An article whose notice an editor has acknowledged gets no second notice

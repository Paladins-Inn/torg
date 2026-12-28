Feature: Naming operatives in articles only with a consent
  As the handler of an operative in the DCIS
  I want Core Earth News to use my operative only with my consent
  So that nobody makes news of my operative against my will

  Scenario Outline: An operative without a consent makes no news
    Given Core Earth News has not received the operative of a listed faction before
    When Core Earth News receives an event of the operative that <consent>
    Then No faction gets a draft about the operative
    And Core Earth News stores of the operative only its ID, its version, its faction, its times, and the missing consent

    Examples:
      | consent                                                   |
      | says that the operative has no consent                    |
      | says nothing about a consent, because the field is missing |

  Scenario: An operative with a consent gets a draft
    Given Core Earth News has no article about the operative of a listed faction
    When Core Earth News receives the first event that says that the operative has a consent
    Then The copy of the operative holds its name, its description, its XP, and the address of its portrait
    And The faction of the operative gets a draft about it

  Scenario Outline: The link picker offers only operatives with a consent
    Given An editor edits an article about <source>
    When The editor searches the link picker for the name of an operative that <state>
    Then The link picker <result> the operative

    Examples:
      | source               | state          | result         |
      | a mission            | has a consent  | offers         |
      | a mission            | has no consent | does not offer |
      | a report             | has no consent | does not offer |
      | a note to operatives | has no consent | does not offer |
      | another operative    | has no consent | does not offer |

  Scenario Outline: Releasing an article that is about an operative or links to one
    Given An article is in the state "IN_EDIT" and <relation>
    And The operative <consent>
    When An editor of the faction releases the article
    Then The article is <result>

    Examples:
      | relation                                                | consent                             | result                                                      |
      | is about the operative                                  | has a consent                       | released                                                    |
      | is about the operative                                  | has no consent                      | not released, and the page names the missing consent        |
      | is about a mission and links to the operative           | has a consent                       | released                                                    |
      | is about a mission and links to the operative           | has no consent                      | not released, and the page names the link without a consent |
      | links to the operative only in one language variant     | has no consent                      | not released, and the page names the link without a consent |
      | is about a mission and links to the operative           | is unknown to Core Earth News       | not released, and the page names the link without a consent |

  Scenario: Adding a link to an operative without a consent to a released article
    Given An article about a mission is released
    When An editor adds the link to an operative without a consent and saves
    Then The change is refused, and the form keeps the text of the editor
    And Readers see the article as before

  Scenario: A name without a link stays the responsibility of the editor
    Given An editor writes the name of an operative without a link into a text
    When The editor releases the article
    Then Core Earth News does not recognise the name
    And The editing page has told the editor to name operatives only with a consent

  Scenario: Consenting again after a withdrawal without an article
    Given The end of the consent has deleted the draft about the operative
    When Core Earth News receives the event of a new consent
    Then The copy of the operative holds its publishable data again
    And The faction of the operative gets a new draft from the present data

  Scenario Outline: Consenting again after a withdrawal with an article
    Given The article about the operative is in the state "<state>" and has the notice that the consent ended
    When Core Earth News receives the event of a new consent
    Then The article keeps its text and its state, and the faction gets no second article
    And The notice that the consent ended becomes the notice that the source may have changed, or that it was deleted
    And An editor <action>

    Examples:
      | state     | action                                                        |
      | IN_EDIT   | can release the article                                       |
      | WITHDRAWN | can edit the article and release it again                     |
      | RELEASED  | can acknowledge the notice; readers saw the article all along  |

  Scenario Outline: Operatives that Core Earth News knew before the consent existed
    Given Core Earth News stored an operative before it knew the consent
    And The article about the operative is <article>
    When Core Earth News starts to apply the consent
    Then The operative counts as an operative without a consent until an event of the DCIS says otherwise
    And <result>

    Examples:
      | article                 | result                                                       |
      | an unedited draft       | The draft is deleted                                         |
      | edited and not released | The article gets the notice and cannot be released           |
      | released                | The article gets the notice, and the editors decide about it |

  Scenario Outline: Every link that readers can follow counts
    Given An editor writes the address of the page of an operative without a consent as <spelling>
    When The editor releases the article
    Then The article is not released, and the page names the link without a consent

    Examples:
      | spelling                                                      |
      | a link with percent-encoded letters or HTML entities          |
      | a link with backslashes before punctuation characters         |
      | a reference link whose address stands elsewhere in the text   |
      | a link with the path segments "." and ".."                    |

  Scenario: The first event of an unknown operative has a consent
    Given An article about a mission links to an operative that is unknown to Core Earth News
    And The article has the notice that the consent ended
    When Core Earth News receives the first event of the operative, and it has a consent
    Then The notice becomes the notice that the source may have changed, or that it was deleted
    And The faction of the operative gets a draft about it

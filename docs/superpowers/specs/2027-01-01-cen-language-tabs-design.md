# CEN: Language Tabs, Translation Proposals, Article Deletion, and AI Label

## Intent

Translations of the AI service got lost: they waited as proposals in a separate area, and the language flags were
plain links. Editors want one click per language, and they confirm the save themselves, as for the English text. They
also want to delete an article from the editing page, and they want the AI label next to the headline, also on the
teaser tiles.

## Decisions

- The language versions are tabs above the text fields, in the style of the other tabs. A tab is a button of the
  editing form: it shows the chosen language. The page works without JavaScript.
- Opening a tab proposes a translation of the English text, also an unsaved one, for every empty field of that
  language. Existing text is never replaced. To translate a field again, the editor empties it and opens the tab
  again.
- A button **In all languages** beside the tabs does the same for every language.
- No tab saves. The unsaved texts of the other languages travel with the form in one hidden field. **Save** stores
  every unsaved language as one change. A tab with unsaved text says so.
- A new translation checks the switch of the AI label again.
- The select box and the translate button of each field and the area of the proposals disappear.
- The formulation of the English text stays as before: it goes into the unsaved form.
- A button **Delete article** on the editing page leads to the existing question page.
- The AI label stands next to the headline of the article page and of each teaser tile of the article.

## Approaches

1. **Chosen:** server-rendered tabs as submit buttons, and the unsaved texts of the other languages in the form. The
   page keeps one set of fields, nothing is stored before the editor saves, and nothing expires.
2. The unsaved texts in the session. The page stays smaller and the texts survive leaving it, but they expire with
   the session, two windows of one article overwrite each other, and the server keeps unconfirmed text. The project
   owner chose the form.
3. Tabs in the browser with all four languages in one form. Changing the tab is instant, but the page needs eight
   Markdown editors, new rules for the preview, and JavaScript.

## Consequences

- One run for all languages sends up to 12 requests (four fields, three languages). The limit of `torg.ai` is 60
  requests per hour and replica.
- All drafts are one field of the form, because the web server accepts at most 50 parts in a sent form.
- The privacy policy names that a translation sends the English text of the empty fields, also an unsaved one. The
  project owner approves the wording before the release.

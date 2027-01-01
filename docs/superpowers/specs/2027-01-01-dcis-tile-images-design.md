# DCIS: Images on Briefing and Report Tiles

## Intent

Briefing tiles show the image of their mission. A report tile without an image of its own shows the image of the note to
operatives (NTO) that the report answers.

## Decisions

- A tile looks the same everywhere: briefing list, home page, the Briefings tab of a mission, the tabs of operatives and
  commanders, the report list, and the Reports tab of an NTO. The calendar views stay without images.
- The image follows the visibility of the briefing or report. It appears even if the reader may not see the mission or
  the NTO (decision of the project owner). Only the image is taken over, no other data of the mission or NTO.
- Without any image, a tile stays as before.

## Approaches

1. **Chosen:** `dcis-application` delivers the image URL with the data that the tiles already load (`BriefingTeaser`,
   `Activity`, and a lookup by ids for `Briefing` and `Report`). The lookup ignores the visibility of the mission and NTO.
2. Each web controller loads the mission or NTO for every tile. Less change, but one query per tile, and the visibility
   rules of the queries would hide the image.

## Left to the Builder

The exact ports, batch queries, and the documentation texts (user pages of the DCIS).

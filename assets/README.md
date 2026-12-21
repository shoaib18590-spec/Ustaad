# USTAAD replaceable image assets

The app is deliberately built so owner-supplied artwork can replace placeholders without changing screen layouts.

## Player portraits
- Shoaib: replace `app/src/main/res/drawable-nodpi/player_shoaib.xml` with `player_shoaib.png` (remove the XML first).
- Naeem: replace `app/src/main/res/drawable-nodpi/player_naeem.xml` with `player_naeem.png` (remove the XML first).

Use square PNGs with transparent backgrounds where possible. The app should crop to a circle without stretching the face.

## Branding PNGs
Reserved resource names:
- `ustaad_logo.png` (place at `app/src/main/res/drawable-nodpi/ustaad_logo.png`; the app automatically uses it in place of the text-and-crown placeholder)
- `ustaad_crown.png` (replace `app/src/main/res/drawable-nodpi/ustaad_crown.xml` with this PNG; remove the XML first)
- `ustaad_wreath.png`
- `snooker_cues.png`

## Ball artwork
Reserved names:
- `ball_red.png`
- `ball_yellow.png`
- `ball_green.png`
- `ball_brown.png`
- `ball_blue.png`
- `ball_pink.png`
- `ball_black.png`
- `ball_white.png`

Place ball PNGs in `app/src/main/res/drawable-nodpi/` using the names above. The app detects each optional resource automatically and uses it in place of the Compose-rendered ball. Ball artwork should be square, centred, transparent PNGs with consistent light direction and margins. The white cue-ball image is overlaid with the visit-handover glyph.

## Rules
- Never flatten a whole screen into an image.
- Never stretch player portraits or logos.
- Preserve alpha transparency.
- Missing optional artwork must never prevent the app from launching.

# RAMISA: your people, always around you

For whoever builds the next screen. Rendered screens are in [`design/`](design/), and [`prototype-v3.html`](prototype-v3.html) opens in any browser for the motion. The prototype is a mock-up: nothing in it sends or stores anything.

## The idea

SOS is the sun. Each trusted person is a planet with its own look, so "who would come?" is the first thing on the screen.

| Planet | `LinkState` | Means |
|---|---|---|
| dotted outline | `Off` | nobody there, switched off, or not confirmed |
| pulsing outline | `Waiting` | on its way, no receipt yet |
| lit, own colour | `Sent` | before an alert: will be told. During one: the network confirmed it |
| gold | `Delivered` | their phone has it |

When everyone has the message, the planets line up and the red sky settles into dusk.

**Never show a state the data can't prove.** `Sent` needs a network receipt and `Delivered` needs a delivery receipt. The words always say the same thing as the picture.

`StatusLine` is the same idea for steps and countdowns. Anything AI wrote gets the dashed `draftEdge` until a person confirms it.

## Holding SOS

Hold for 1.5 s to send. The orbits straighten, then each planet goes round once, one after another, drawing its line closed behind it, so it is clear how much longer to hold. The sky turns red with it. A tap, an early release or sliding off sends nothing.

Swirling, flicking or pressing the orbits makes the planets race. That is only for fun and can never send. With animations turned off in the phone's settings, nothing moves.

## Colour

One gradient (`Sky`) lies behind the whole app and moves between moods. A screen asks for one with `UseMood`, or `moodFor(route)` picks it in the nav graph.

- **Resting:** the person's own colour (`OwnColor`: pink, coral, violet, sky), picked on Welcome or in Settings.
- **Something needs you:** `Need`. **Going somewhere:** `Way`. **A question:** `Ask`. **Over:** `Safe`. **Weather:** `Flood`.
- **`Alarm` red is only ever an SOS.** `Known` is dusk, when everyone has been told.
- `Plain` has no brand colour. It is for the calculator disguise, which must not look like RAMISA.

`MoodContrastTest` checks text, links and warnings against the gradient. Add new moods there. Dense screens use `mood.quiet()`. Warning text on the sky uses `AlarmInk`, because plain alarm red is too pale on pink. For chips use `ui/design/FilterChip`; Material's own selected tint disappears on the sky.

## Type and words

Baloo Da 2 for headings and Anek Bangla for text. Both are SIL OFL and cover Bangla and Latin. Each screen opens with one true sentence, such as "Nobody's with you yet." Actions use words a person would say. Avoid feature names, "AI-powered" and unexplained percentages.

## Where the 20 features go

Home has a few swipe cards for situations, so new features don't become new tiles. The rest are reached from the SOS screen and Tools. "Theme only" means the old layout with the new colours and type.

| # | Feature | Where it lives | Interface |
|---|---|---|---|
| 1 | Universal SOS | dock, `EmergencyScreen` | redrawn |
| 2 | Medical mode | SOS > Show my medical card, `MedicalCardFace` | card redrawn, rest theme only |
| 3 | Crash detection | Tools, `AreYouOkLayout` | prompt redrawn, rest theme only |
| 4 | Fire and disaster alerts | SOS > Fire, flood or cyclone | theme only; `DisasterLayout` is ready but not used |
| 5 | Check-in timer | Home > Check on me in a while | theme only |
| 6 | Live location | Home > I'm heading out | theme only |
| 7 | Vehicle breakdown | Home > My vehicle broke down | theme only |
| 8 | Missing person | Home > Someone is missing | theme only |
| 9 | Nearby services | Home > I need a safe place nearby | theme only |
| 10, 17 | Hazard reports, duplicates | map; `StatusLine` shortens as a report expires | status line added |
| 11 | Scam analyser | Home > A message is scaring me | theme only; `DraftLayout` is ready but not used |
| 12 | Bangla distress phrase | Tools > Sound monitor | theme only; suits `AreYouOkLayout` |
| 13, 14, 18 | Voice report, photo hazard, evidence | SOS and Tools | theme only; suit `DraftLayout` |
| 15 | Assistant | Tools | theme only |
| 16 | Classification | chips on the SOS screen | redrawn |
| 19 | Offline mode | SOS > Help that works offline | theme only |
| 20 | After an incident | Home and SOS > It's over. What now? | theme only |

**Flags:** `DisasterLayout(flags = 1..3)` is the Cyclone Preparedness Programme's real signal. Use it only for an official cyclone alert. Pass 0 for everything else. The alerts in the app today are offline demo advisories, so they must not show flags.

## Still to do

- The night palette is there, but several older screens hard-code day colours. Redraw those before changing the default in `RamisaTheme`.
- Screens marked "theme only" still have long explanations and small text.

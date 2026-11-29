# Design

Beam's interface style is called **Beamline**. It is light by default with a dark theme, and it
is shared by the web app, the Android app and the website. The tokens live in `packages/ui`
(`tokens.ts`); the Android app mirrors them in its Compose theme (`android/app/.../ui/theme`),
and `BeamColorsTest` fails if the two palettes drift apart. Android can't read the web's WOFF2
fonts, so `tools/android-fonts.py` turns the same `@fontsource` files into the app's TTFs.

## The idea: the beam is the interface

Every screen shows the connection itself: a line between this device and the other one. Its
state is the app's state, so people can tell what Beam is doing without reading anything.

| State     | How the beam looks                                     | When                           |
| --------- | ------------------------------------------------------ | ------------------------------ |
| Linked    | Solid laser line, a slow pulse now and then            | A trusted device is connected  |
| In flight | Thicker line, fast pulses, a speed gauge in the middle | Files are moving               |
| Searching | Marching laser dashes from a dashed (ghost) device     | Waiting for a device to appear |
| Held      | The beam stops at a gate halfway                       | Incoming files wait for a yes  |
| Lost      | Grey line with a gap                                   | The link dropped; retrying     |
| Off       | No line; the other device is a dashed outline          | Nothing paired yet             |

## Principles

1. **One job per screen.** Each screen has one primary action. Everything else is secondary.
2. **Status is always visible.** The beamline sits at the top of the app on every screen.
3. **Motion means something.** Animation shows a state or a change of state, never decoration.
   With `prefers-reduced-motion`, or the in-app switch off, everything is still (states stay
   distinct through colour, dashes and labels).
4. **Plain words.** Sentence case, short, no jargon. Buttons say what happens: "Receive 3
   items", not "OK". Errors say what went wrong and what to do next.
5. **Readouts are mono.** Speeds, sizes, codes and times use the mono font, so digits line up
   and are easy to compare.
6. **Respect people's time.** The game layer (below) never blocks a task, never punishes, and
   can be switched off.
7. **Private by design.** Fonts are bundled with the app. No trackers, no third-party requests.

## Accessibility

- Text meets WCAG AA (4.5:1). Meaningful graphics and control outlines meet 3:1. The tests in
  `packages/ui/src/contrast.test.ts` check every pair the components use, in both themes.
- Everything clickable is at least 44 × 44 px.
- Everything works with a keyboard. Focus is always visible (2 px `focus` ring, 2 px offset).
- State changes of the beam are announced to screen readers through a polite live region.
- Colour is never the only signal: every state also has a label.
- Layouts work from 320 px wide to large desktops, and at 200 % zoom.

## Colour

Monochrome with one accent, the **laser**. Use the laser for the beam and for the single action
that sends something across it ("Beam it", "Receive 3 items", "Open the beam"). Primary actions
that stay on this device use ink.

| Token       | Use                                                     |
| ----------- | ------------------------------------------------------- |
| `ground`    | Page background                                         |
| `paper`     | Cards, dialogs, app bar                                 |
| `sunken`    | Wells and tracks inside a card                          |
| `hairline`  | Dividers and card outlines                              |
| `border`    | Ghost button outlines                                   |
| `control`   | Outlines that identify a control: text fields, switches |
| `ink`       | Text, primary buttons                                   |
| `text2`     | Secondary text                                          |
| `muted`     | Hints and captions                                      |
| `label`     | Uppercase mono labels                                   |
| `laser`     | The beam, laser buttons (with `onLaser` text)           |
| `laserText` | Laser-coloured text, on `paper` or `laserTint`          |
| `danger`    | Errors and destructive actions                          |

## Type

- **Instrument Sans** (400, 500, 600) for the interface. Body 15 px, line height 1.45.
  Headlines are 600 weight with tight tracking (−0.045 em at display sizes).
- **Martian Mono** (400, 500, 600) for readouts and labels. Labels are 10.5 px, uppercase,
  0.08 em tracking, `label` colour.

## Layout

- **Web, wide screens:** app bar, then the beamline (120 px), then a 272 px sidebar and the
  content area. The sidebar's navigation is drawn as a beam splitter: a trunk with one branch
  per feature, lit for features that are on, dashed for features coming later.
- **Web, narrow screens (under 760 px):** the beamline shrinks to a strip, and the sidebar
  becomes a bottom bar.
- **Android:** a beamline strip at the top and a bottom bar where the beam runs along the bar
  and lights the current tab.
- Radii: 10 (small controls), 12 (buttons, fields), 18 (cards), 28 (large panels), full (pills).

## Components

- **Buttons:** primary (ink fill), laser (laser fill, the one cross-device action per screen),
  ghost (outline). 44 px minimum height. Hover lifts by 1 px; press settles back.
- **Fields:** `control` outline, 12 px radius, label above, hint or error below.
- **Switches:** labelled on the left, state readable without colour (the knob moves).
- **Cards:** `paper` on `ground`, `hairline` outline, 18 px radius, no heavy shadows.

## Motion

- Hover and press feedback: 120 ms. Panels entering: 240 ms. Beam state changes: 400 ms.
- A pulse takes 1.6 s to travel the beam. Faster pulses mean faster transfers.
- Easing: `out` for things settling, `inOut` for things moving between places.
- Nothing flashes more than three times a second.

## The game layer

Beam rewards use, quietly: **levels** (Spark, Glow, Gleam, Ray, Laser, Pulsar), **XP**, a daily
**streak** and **milestones** (First light, Round trip, Gigabeam, Lightspeed, Seven straight,
25 GB). Rules:

- It never gets in the way of a task, and it never takes anything away (missing a day ends the
  streak, nothing else).
- It can be switched off in Settings, and then it disappears completely.
- It is computed on the device. Nothing is sent anywhere.

The names are a first proposal and the XP rules are not designed yet.

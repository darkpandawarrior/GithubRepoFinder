# Trove DESIGN.md

> Inherits: house design standard (AgentHarness skill `design-md`). This file wins on conflict.
> Also inherits the shared token layer: kmp-toolkit `DESIGN.md`. Spacing, sizes, shapes, elevation,
> motion and the adaptive ladder come from `external/kmp-toolkit/designsystem`.
> The full product spec, with positioning, screens, states and accessibility targets, is
> [docs/DESIGN.md](docs/DESIGN.md). This file is the short token sheet agents read before touching UI.
> Dial: ENERGY 3 / RHYTHM 5 / MOTION 3

## Overview

Trove keeps the GitHub repositories you want to come back to, with their READMEs, on your device. The
reader is a developer who finds repositories faster than they read them, often on a bad connection.
The visual reference is a library reading room, not a dashboard: warm paper, one cool ink, and a single
gold object (the gem) that means "kept". References: Readwise Reader (long text, calm chrome), Things
(one accent, strong list rows), Linear's issue list (dense rows that still breathe).

## Colors

Source of truth: `cmp-brand/src/commonMain/kotlin/com/pandalai/trove/brand/TrovePalette.kt`. Two
`ThemeSchemeSpec` values fed through the toolkit's theme API. Contrast ratios are pinned by
`PaletteContrastTest`.

| Role | Day | Night |
|---|---|---|
| canvas | `#F6F4EF` | `#121311` |
| surface | `#FFFFFF` | `#1A1B18` |
| text | `#1B1A17` | `#ECEAE3` |
| accent (verdigris) | `#0B6B63` | `#4FD1C0` |
| keep (gold) | `#8F5F00` | `#F2B84B` |
| danger | `#A3291E` | `#E2685C` |

Rules: one filled accent button per screen. Gold means kept and nothing else. Status is a pill with a
dot and a word. Text sits on canvas, surface or surfaceRaised, never on surfaceHighest.

## Typography

Space Grotesk (Regular, Medium, Bold) for all text and JetBrains Mono (Regular) for figures, both SIL OFL
and bundled in `cmp-brand` as Compose resources. The scale is the toolkit's Paper scale mapped onto
Space Grotesk. Figures (counts, percentages, budgets) use `TextStyle.figures()`.

## Layout

Toolkit spacing (4dp scale) and the adaptive ladder. `AdaptiveNavigationShell` gives a bottom bar on
compact windows and a rail on wider ones. Three tabs: Discover, Trove, Settings.

## Elevation & Depth

Flat. A surface step plus a hairline, as in the toolkit. No shadows, no glow, no gradients on surfaces.

## Shapes

`TroveShapes` in `TroveTheme.kt`: 6, 10, 14, 18 and 24dp. Cards use the toolkit `Shape.card`.

## Components

Toolkit primitives first. App components live in `ui/Components.kt`: `RepoRow`, `Monogram`,
`LanguageBar`, `SyncChips`, `SyncStrip`, `RelativeBar`, `Stat`. Brand pieces live in `cmp-brand`:
`TroveGem`, `TroveWordmark`, `TroveTheme`.

## Motion

Only the toolkit scale: 120, 220 and 420 ms (`DesignTokens.Motion`), and `LocalReducedMotion`
snapping every animation. Keep colours 220, language bars 420, screen enter and exit 220.

## Standards

- Reference library: `~/Tools/DevTools/AgentHarness/docs/design-references/`. No new screen, flow or
  motion without 2-3 real-app references named in the PR body.
- Already wired, do not regress: edge-to-edge with `safeDrawingPadding()` insets, predictive back, system dark
  theme with an in-app override, reduced motion from the platform, 48dp touch targets, haptics.

## Do's and Don'ts

- Do take spacing, radius and duration from the toolkit tokens.
- Do keep both faces working; every screen has a day and a night baseline in `cmp-shared/screenshots`.
- Do say what is wrong and what still works in every error state.
- Don't fetch images from the network. Nothing leaves the device but requests to api.github.com.
- Don't copy hex values here by hand: read them from `TrovePalette.kt`.

## Agent notes

- The code wins on any value here. If a hex differs, fix this file.
- Run the `antislop` skill as the filter on any UI diff and report its Delivery Gate result.
- Regenerate icons and the wordmark with `scripts/brand/gen_brand.py`; never edit `WordmarkData.kt`.

## Changelog

| Date | Change | Why | Source |
|---|---|---|---|
| 2026-10-09 | Initial version, distilled from the code token files and existing design docs | Establish design direction for agents | DESIGN.md rollout |
| 2026-12-10 | Rewritten for Trove: palette, type, identity, motion | The showcase became a product | docs/DESIGN.md |

## Evolving this file

Agents: when you change UI and find this file wrong or silent, fix it in the same change and add a Changelog row. Code token files win over this file; when they disagree, correct the doc. A user correction of a visual choice with a stated reason becomes a rule here immediately. Lessons that apply beyond this repo go to the LEARNINGS log of the `design-md` skill in AgentHarness.

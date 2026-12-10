# Trove design spec

Status: approved by the owner's 10 December ruling (GithubRepoFinder becomes a product, not a reskin).
This file is the source for the build, the screenshots and the README. If the app and this file
disagree, fix whichever is wrong in the same change.

## 1. Positioning

Trove is a box for the GitHub repositories you want to come back to: find them, read them properly,
keep them on your device with a note, and open them again on a plane with no account and no signal.

## 2. Who it is for

- Developers who find repositories faster than they read them. They star on impulse, never open the
  star list again, and lose the good ones.
- People who read on trains, flights and bad connections, and want the README, not only the link.
- People who would rather not sign in to look at public code. Trove has no account, no analytics and
  no server of its own.

It is not for people who want a GitHub client (issues, pull requests, notifications). Trove never
tries to be one.

## 3. The core loop

1. **Discover.** Trending repositories, topics, languages and search, inside GitHub's free
   10-searches-a-minute budget.
2. **Inspect.** A repository page that is worth reading: README rendered, language bar, recent
   activity, numbers, topics, a link out.
3. **Collect.** One press on Keep. The repository, its README and its numbers are written to the
   device in the same transaction as the sync operation. Put it on a shelf, add a note.
4. **Come back offline.** The Trove opens with no network. Everything kept is readable, shelves and
   notes are editable, and compare works. Changes that need GitHub wait in a visible queue.

"Trending" needs one honest sentence in the app: GitHub's search has no stars-gained sort, so
Trending means repositories created in the chosen window, ranked by total stars. The caption on the
screen says exactly that.

## 4. Information architecture

Three tabs, everything else is pushed on top of one of them.

```
Discover (tab)
  Results(query, label)            search, topic or language results, 10 a page
  Repo(owner, name)                the repository page, shared by every list
Trove (tab)
  Repo(owner, name)
  Compare(names, 2 or 3)
Settings (tab)
  About
    Under the hood
      Module(id)                   16 live toolkit module screens
```

Rules:

- Repo is one route reachable from Discover, Results, Trove and deep links, so a repository looks and
  behaves the same wherever you meet it.
- Under the hood is two taps from Settings (Settings, About, Under the hood). It is never a tab. All
  16 module screens stay, unchanged in what they prove.
- The back stack is a plain list the deep-link parser can build (Navigation 3, as today).
- Compact windows get a bottom bar. Medium and expanded windows get a navigation rail through the
  toolkit's `AdaptiveNavigationShell`. A list-detail split for the Trove on expanded windows is a
  stretch goal, not part of v1.
- Content never grows past 840 dp (`ContentMaxWidth`, the Material expanded breakpoint). Wider windows
  centre one column of that width beside the rail, so rows and the Repo page keep a readable measure.

### Deep links

| Link | Opens |
|---|---|
| `trove://repo/{owner}/{name}` | Repo, over Discover |
| `trove://trove` (alias `trove://saved`) | Trove tab |
| `trove://discover` | Discover tab |
| `trove://settings` | Settings tab |
| `trove://under-the-hood` (alias `trove://modules`) | Under the hood |
| `https://github.com/{owner}/{name}` | Repo, over Discover |

The old `githubrepofinder://` scheme keeps working with the same paths. An unknown link opens the app
normally. Owner and name are validated against GitHub's character set before they reach a route.

## 5. Screens

| Screen | Its one job |
|---|---|
| Discover | Get from "I want something" to a promising repository in under ten seconds. Search field, trending with window and language chips, topic grid, a "Your topics" row built from what you keep. |
| Results | Show one search honestly: the real total, what GitHub will serve (cap 1,000), the sort, the page, and what the search budget has left. |
| Repo | Decide "keep it or not" by reading. README, language bar, activity, numbers, topics, Keep, Open on GitHub. Once kept, the same page shows the shelf and the note. |
| Trove | Be the thing you come back to. Shelves, local filter, sort, sync chips, notes at a glance, select two or three to compare. |
| Compare | Put two or three kept repositories side by side on the facts that decide between them, marking the leader per row in words as well as colour. |
| Settings | The few choices there are: appearance, GitHub starring and the token, network budgets, about. |
| About | Version, licence, privacy summary in plain words, and the door to Under the hood. |
| Under the hood | Prove the toolkit: a list of the 16 module screens, each one live, plus the list of toolkit modules deliberately without a screen and why. |

### Discover in detail

- Search field at the top. Submitting pushes Results. A draft is never sent as you type, because every
  request spends the budget.
- Trending: window chips Today (created in the last day), This week, This month; language chips
  (Any, Kotlin, Swift, Rust, Go, TypeScript, Python and the rest the user adds by search). One search
  per window and language, cached in memory for five minutes, so flipping chips back and forth is
  free. Query shape: `created:>{date} language:{x}` sorted by stars, high to low.
- Topics: a grid of 16 curated topics (android, kotlin-multiplatform, compose, cli, self-hosted,
  llm, rust, game-dev and so on). A tap runs `topic:{x}` sorted by stars. "Your topics" sits above the
  grid and is the most common topics among kept repositories, so it works offline.
- Budget meter: shown only when 5 or fewer of the 10 searches remain, as "3 searches left this
  minute". When it is spent, the next slot time counts down and the chips disable.

### Repo in detail

Section order, top to bottom:

1. Header: monogram tile (owner initials on a tint from the name; no network images, so nothing leaks
   and nothing is missing offline), `owner / name`, description.
2. Actions: Keep (primary) or Kept (tonal, tap to remove), Open on GitHub (outlined).
3. Numbers: stars, forks, open issues and the time of the last push, with figures in the mono face.
4. Topics: chips. A tap runs the topic search.
5. Languages: a segmented bar and a legend with percentages and names. The bar has a text
   alternative for screen readers.
6. Recent activity: the last five commits (first line, author, relative time).
7. README: rendered by the toolkit's `MarkdownText`, first 1,200 characters, then "Read the full
   README".
8. When kept: Shelf chips and a Note field above the README.
9. Star on GitHub: a collapsed card. Off by default. Needs the switch in Settings and a token.

Cost: a repository page spends up to three requests of GitHub's 60-an-hour anonymous core budget
(README, languages, commits). Trove counts them with its own limiter and shows the remainder in
Settings. Below 10 remaining the page drops the languages and activity sections to the repository's
primary language and says so. A kept repository costs nothing to reopen, because the README, the
language breakdown and the last five commits are stored with it.

### Trove in detail

- Header: "Your Trove", the count, and the sync summary.
- Sync strip: shown only when the outbox has entries. It reuses the OutboxStrip pattern from the
  field-ops sample (a status pill, a count, a "Sync now" action). It is built in the app on the
  toolkit's `StatusPill`, because the toolkit does not export the strip.
- Shelves: a row of chips. All, then the user's shelves (suggested on first use: To read, To try,
  Reference), then Unshelved. A repository sits on at most one shelf. Shelves are text, created by
  typing a name, and disappear when empty.
- Local filter field and a sort menu (Recently kept, Most stars, Name).
- Row: name, two lines of description, language, stars, shelf chip, sync chip, first line of the note.
- Select mode: long-press (touch) or a checkbox (pointer) selects; at two or three selected, the
  Compare action appears. A fourth is refused with a message, not silently.
- Each row's sync chip is one of: "On this device" (neutral), "Waiting for GitHub" (warning, a star
  not yet sent), "Set aside" (danger, the engine gave up; tap to retry or discard), "Starred" (info).
  Saving, shelving and noting are device-only and never show a waiting state.

### Compare in detail

Columns are the repositories, rows are: stars, forks, open issues, language, licence, created, last
push, topics in common. On compact windows the table scrolls sideways under a pinned label column.
The best value in a numeric row gets a bold figure and the words "most" or "fewest"; the colour is a
second signal, never the only one. Compare reads only from the kept snapshot, so it works offline.

## 6. Visual identity

### Name and idea

A trove is a collection of valuable things found. The product is the collection, not the searching, so
the identity is a kept object: a cut gem.

### Palette, built on the toolkit palette layer

Trove does not add a variant to the toolkit's `ThemeVariant` enum. It declares two
`ThemeSchemeSpec` values (day and night) in the app and feeds them through the toolkit's public theme
API: `ThemeSchemeSpec.toColorScheme`, `.semanticColors()`, `.roleColors()`, provided through
`LocalSemanticColors` and `LocalRoleColors`. Status pills use the toolkit `StatusTone`.

Accent: **verdigris**, the green-blue of weathered copper. Neutrals: **warm stone**, a paper-like
ramp, so long reading in a README is easy on the eye. One extra colour, **keepsake gold**, is reserved
for the single meaning "kept", and appears nowhere else.

Day:

| Role | Hex | Notes |
|---|---|---|
| canvas | `#F6F4EF` | page |
| surface and card | `#FFFFFF` | cards, fields |
| surfaceRaised | `#EFECE4` | chips, secondary fills |
| surfaceHighest | `#E5E1D6` | fills only, never behind text |
| border | `#D8D3C5` | hairlines |
| text | `#1B1A17` | 17.4:1 on surface |
| textMuted | `#66615A` | 6.1:1 on surface |
| accent | `#0B6B63` | 6.4:1 on surface, white text on it 6.4:1 |
| accentContainer / onAccentContainer | `#D5EBE7` / `#06322E` | 11.2:1 |
| keep | `#8F5F00` | 5.5:1 on surface |
| warning, danger, info, success | `#8A5A0A`, `#A3291E`, `#1D5FA8`, `#1B7A43` | 5.4 to 7.3:1 on surface |

Night (a hand-tuned face, not an inversion):

| Role | Hex | Notes |
|---|---|---|
| canvas | `#121311` | warm near-black |
| surface and card | `#1A1B18` | |
| surfaceRaised | `#22231F` | |
| surfaceHighest | `#2C2D28` | fills only |
| border | `#34352F` | hairlines |
| text | `#ECEAE3` | 14.4:1 on surface |
| textMuted | `#A5A199` | 6.7:1 on surface |
| accent | `#4FD1C0` | 9.2:1 on surface, `#04201C` text on it 9.1:1 |
| accentContainer / onAccentContainer | `#0F3A35` / `#BDF2EA` | 10.2:1 |
| keep | `#F2B84B` | 9.7:1 on surface |
| warning, danger, info, success | `#E0A64B`, `#E2685C`, `#6FA6DD`, `#5FBE84` | 5.3 to 8.0:1 on surface |

Contrast was computed from the hex values above (WCAG relative luminance). Every text pair on
canvas, surface and surfaceRaised clears 4.5:1; borders are 1.4 to 1.5:1 on purpose, since they are
hairlines and carry no meaning alone.

Neutral ramp (warm stone), for reference when a screen needs a step the roles do not name: day
`#FFFFFF #F6F4EF #EFECE4 #E5E1D6 #D8D3C5 #B9B3A4 #8C8678 #66615A #3E3B35 #1B1A17`; night
`#ECEAE3 #CFCCC3 #A5A199 #7B7870 #54554D #34352F #2C2D28 #22231F #1A1B18 #121311`.

Rules: one filled accent button per screen. Gold means kept and only kept. Status is a pill with a dot
and a word, never a colour alone. No gradients on surfaces; elevation is the surface ramp plus a
hairline, as in the toolkit.

Language colours: the language bar uses an eight-colour ramp drawn from the palette (the accent, gold,
info, success, warning, danger and two stone tints), chosen per language by a stable hash, and every
segment is named in the legend.

### Typography

Two faces, both under the SIL Open Font License, so the files can sit in a public repository:

- **Space Grotesk** (Regular 400, Medium 500, Bold 700) for headlines, titles, labels and body.
  Its geometry matches the wordmark.
- **JetBrains Mono** (Regular) for figures: star counts, percentages, the budget meter, version
  strings.

Scale: the toolkit's Paper type scale, remapped to these families (display and headline in Bold,
titles in Medium, body in Regular). Sizes follow the sp scale so system font size and iOS Dynamic
Type apply. The toolkit never bundles fonts, so the app supplies them through `Typography` on its own
theme root.

Considered and not shipped: Satoshi from Fontshare, which is a closer fit for body text. Its licence
allows embedding in an app but not republishing the file, and a public GPL repository republishes it.

### Wordmark

Lower-case "trove" in Space Grotesk Bold, converted to outlines, with the "o" replaced by the gem
glyph. One path set serves the README (SVG), the app (Compose `Path`) and the web favicon. Clear
space around it is the height of the "t" crossbar. Minimum width 72dp.

### App icon

A faceted gem in a gold ramp on a verdigris tile.

- Geometry (108 by 108 viewport): table `38,38` to `70,38`, girdle `28,52` to `80,52`, culet
  `54,80`, then the whole shape lifted 5 so it is optically centred. Five facets: table, crown left,
  crown right, pavilion left, pavilion right, filled `#FFD479 #F2B84B #E39F2B #D98E1F #B87414`.
- Android adaptive icon: background `#0B6B63`, foreground the gem inside the 66dp safe zone,
  a monochrome layer of the gem silhouette for themed icons. Vector drawables, no PNG.
- iOS: a 1024 square asset, generated from the same SVG, no transparency.
- Desktop: a 512 PNG and an `.icns`/`.ico` where the packager needs one.
- Web: an SVG favicon (the gem on the tile) plus a 180 and a 512 PNG.

## 7. Motion

The toolkit has one scale, `DesignTokens.Motion`: 120 ms (fast), 220 ms (medium), 420 ms (slow), and
one `LocalReducedMotion`. Trove uses nothing else.

| Moment | Duration | Treatment |
|---|---|---|
| Chip select, press, focus | 120 | colour and tonal fill change, no movement |
| Screen enter and exit | 220 | the toolkit's `screenEnter` and `screenExit` |
| Keep | 220 | the gem on the button fills with gold, one haptic (success) |
| List item added or removed in the Trove | 220 | `animateItem` placement and fade |
| Language bar and compare bars on first show | 420 | grow from the left, once per visit |
| Sync strip appears | 220 | expand and fade |
| Skeleton while loading | loop, 1,200 ms | a slow fade between two surface steps; paused when reduced |

With reduced motion on (system setting, read by `systemReducedMotion()`), every row above becomes a
`snap()` and skeletons are static. Nothing in the app is decorative motion that carries information.

## 8. Empty, error and offline states

| State | Where | What the user sees | Action |
|---|---|---|---|
| Empty Trove | Trove | The gem outline, "Nothing kept yet. Find something in Discover and press Keep." | Go to Discover |
| Empty shelf | Trove | "Nothing on this shelf." | Show all |
| No results | Results | "No repositories match {query}." with the query kept in the field | Edit search |
| Search budget spent | Discover, Results | "Search budget used. Next slot in 12 s." with a live countdown; chips disabled | none, it clears itself |
| Result cap | Results | "GitHub serves the first 1,000 of 48,213 results." | Narrow the search |
| Offline, nothing cached | Discover | "No connection. Your Trove still works." | Open Trove, Retry |
| Offline, kept repository | Repo | Opens fully from the snapshot with a chip "Saved copy, 3 Dec" | none |
| Offline, repository not kept | Repo | Header from the list data, sections say "Needs a connection" | Retry, Keep metadata only |
| Core budget spent | Repo | Sections show "Hourly limit reached. Back at 14:20." | none |
| Not found or renamed | Repo | "This repository no longer exists, or was renamed." For a kept one, the snapshot stays readable | Remove from Trove |
| Rate limited by GitHub (403 or 429) | any | The same copy as the budget, with GitHub's reset time | none |
| Token refused | Settings, Trove | A "Set aside" chip and the reason | Retry, Discard |
| Database unavailable (web build without worker) | Trove | A banner: "Kept items are held in memory and lost on reload." | none |

Error copy states what happened and what is still possible. It never blames the user and never shows
a raw status code without words.

## 9. Accessibility targets

- WCAG 2.2 AA throughout. Text 4.5:1, large text and icons 3:1, verified from the palette tables
  above and re-run by a test that reads the specs.
- Touch targets 48dp minimum on every platform, including chips and the select checkboxes.
- Every interactive element has a role and a label. Icon-only buttons have content descriptions. The
  language bar, the compare bars and the sync chips expose their meaning as text.
- Status is never colour alone: pills carry a dot and a word; compare leaders carry a word.
- Dynamic type to 200 percent without clipping, checked with a font-scale Roborazzi baseline of the
  Repo and Trove screens.
- Reduced motion honoured (section 7). No flashing content.
- Keyboard: on desktop and web, every control reachable by Tab in reading order, visible focus
  ring, Escape pops the back stack, Enter submits search.
- Screen reader order matches visual order; screen titles are announced on navigation.
- Language: UI strings are in resources from the start, English only in v1.

## 10. Data and privacy

- The only network host is `api.github.com`. No analytics, no crash reporter, no ads, no images
  fetched from the network.
- Kept repositories live in a Room 3 database on the device. Every change appends an operation to the
  outbox in the same transaction (`offline-sync`), exactly as today.
- Starring on GitHub is off by default, needs a switch and a token the user typed, and the token is
  used for nothing else, including reads.
- The database gains columns for shelf, note, README snapshot, language breakdown, recent commits,
  topics, forks, open issues, licence and push time. Migration 1 to 2 adds them in place, so anything
  kept on the showcase build survives.

## 11. Verification plan

- Unit tests: trending query builder and window arithmetic, the in-memory cache, the core-API limiter,
  shelf and note actions, the compare model and its leader rules, deep-link parsing for both schemes,
  README truncation, language ramp stability, the palette contrast ratios stated above, and the
  database migration from the showcase build.
- Roborazzi baselines in light and dark for Discover, Results, Repo, Trove, Compare, Settings, About
  and Under the hood, plus the empty, offline and error variants of Discover, Repo and Trove.
- Gate: `./gradlew assemble check`, with the watchOS simulator test excluded because the machine
  cannot run it.
- Manual: the core loop on the API 37 emulator and on desktop, including save, airplane mode, relaunch.

## 12. Out of scope for v1

Accounts, sign-in with GitHub, syncing a Trove between devices, issues and pull requests, a
list-detail split on expanded windows, localisation, push notifications, and export. Each is possible
on the current architecture and none is needed for the loop.

# My Calculator: Improvement Plan

Companion to [BUG_REPORT.md](BUG_REPORT.md). The goal is a calculator that a Bangladeshi student can trust, without over-engineering it.

**Guiding rule:** correct answers first, readable screen second, new features third.

---

## Phase 1: Correct answers (release as 1.0.3)

| # | Change | Simple approach | Fixes |
|---|---|---|---|
| 1 | Large numbers | Try fraction conversion only when `abs(value) < 1e10` | BUG-01 |
| 2 | Open brackets | Let the parser accept end of input where `)` is expected | BUG-07 |
| 3 | nCr, nPr, 10ˣ | Add the three key mappings and their evaluation | BUG-02 |
| 4 | Negative DMS | Format `abs(value)`, then add the sign | BUG-03 |
| 5 | tan 90°, ENG | Return Math ERROR at 90° + n·180°; handle zero and negatives in ENG | BUG-04, 05 |
| 6 | Calculus accuracy | Simpson or Gauss–Kronrod integration, five-point derivative | BUG-06 |

## Phase 2: Readable screen (1.0.4)

| # | Change | Simple approach | Fixes |
|---|---|---|---|
| 7 | Fraction alignment | Put the fraction bar at the middle height of the digits | BUG-09 |
| 8 | Stretching brackets | Scale each bracket to the height of its content | BUG-10 |
| 9 | Tall fractions | Shrink to fit (down to about 70 %), then scroll to follow the cursor | BUG-11 |
| 10 | Long input | Scroll to the cursor and draw ◀ ▶ arrows | BUG-12 |
| 11 | Integral layout | Draw the upper and lower limits above and below the ∫ sign | BUG-13 |
| 12 | Menus, key labels, M indicator, error text | Smaller menu font, add missing labels, "Math ERROR" and "Syntax ERROR" | BUG-14 to 17, 23 |

## Phase 3: History and reporting (1.1.0)

### History
- Each entry stores the **list of pressed keys**, the display text, the result (if any) and the time. The app already keeps the key list, so restoring an entry is just loading it back into the editor.
- Save when `=` is pressed, and also when `AC` clears unsolved input or the app goes to the background.
- A small history button next to the gear opens a list with three filters: **All**, **Solved**, **Typed only**. Tap an entry to restore and edit it.
- Keep the latest 200 entries in a local file or DataStore. No database library and no cloud sync.
- Provide "Clear history". Keep ▲ replay working after `AC`.

### Report a problem
- A row in Settings opens the phone's email app through a `mailto:` intent. No permission is needed.
- **To:** `mkshaondev@gmail.com`
- **Subject:** `My Calculator 1.1.0: Issue report` (filled in automatically)
- **Body:** `Please mention the issue you are facing or the features you need.`, followed by app version, Android version and phone model, which the user can delete before sending.
- If no email app is installed, show the address with a "Copy" button.

## Phase 4: Student tools (1.2.0 and later)

Build these as plain, clear panels. They do not need to imitate the calculator's small screen.

| Priority | Tool | Who benefits |
|---|---|---|
| 1 | **Equation solver**: quadratic, cubic, two and three variable linear | Classes 9–10, Higher Math, Physics |
| 2 | **Statistics**: list input giving mean, median, standard deviation, Σx | Biology, Commerce, Arts, Higher Math |
| 3 | **Number bases**: binary, octal, decimal, hexadecimal | College ICT |
| 4 | **Exact answers**: simplified surds and multiples of π | Math |
| 5 | **Constants list** with names, symbols, units and search | Physics, Chemistry |
| 6 | TABLE, CALC and SOLVE | Higher Math |
| 7 | MATRIX and VECTOR | Higher Math, Physics |

## What a phone can do beyond a physical calculator

- Tap the screen to place the cursor
- Long-press the result to **copy or share** it
- Optional digit grouping, including lakh and crore style (12,34,567)
- Optional key vibration, and press-and-hold repeat for `DEL` and the arrows
- A short **Bangla help page**: what SHIFT and ALPHA do, how to type a fraction, how to integrate
- Labels for TalkBack

## Deliberately left out (to avoid over-engineering)

- Accounts, cloud sync, ads or analytics
- A step-by-step solution engine or AI chat
- Graph plotting, camera math scanning, themes and skins
- A full rewrite of the math engine: the current one only needs targeted fixes

## Things to watch

1. **A test for every fix.** Add the failing case to the existing unit tests before changing code.
2. **Stay offline with zero permissions.** This is the app's main promise.
3. **Update the Privacy Policy** when history is added: its "Local Storage" section currently lists only preferences.
4. **Keep the Play listing honest.** Advertise only features that work.
5. **Licences.** The app is GPL-3.0 and the artwork is CC BY-SA 4.0: publish the source of each release, keep the attribution, and share edited artwork under the same licence.
6. **Trademark.** Do not use the Casio name or claim to be a Casio calculator.
7. **Speed and heat.** Keep idle CPU near zero. Calculus currently runs on the screen thread; keep it cheap or move it off that thread.
8. **Real-phone test** on a low-cost Android phone before each release.
9. **Secrets and versions.** Never commit `keystore.properties` or keystore files, keep a backup of the upload key, and raise `versionCode` for every release.
10. **Source control.** The working folder used for this review is a downloaded copy, not a Git clone. Clone `github.com/mkshaonexe/MyCalculator`, compare it with the folder, then commit. Never force-push.

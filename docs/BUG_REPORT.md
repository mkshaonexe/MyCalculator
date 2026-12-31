# My Calculator: QA Bug Report

| | |
|---|---|
| **App** | My Calculator (`com.mycalculatorai`), version 1.0.2 (versionCode 3), installed from Google Play |
| **Device** | Pixel 6a Android emulator, 1080 × 2400 |
| **Test date** | 1 January 2027 |
| **Audience in scope** | Bangladeshi students, classes 9–10 and college (Science, Commerce, Arts) |
| **Result** | **30 issues**: 8 calculation, 9 display, 13 feature and usability |

> **Status (1 January 2027):** the issues below were found in 1.0.2 and are addressed in **1.0.3**. The notes under "Fix status" list what is only partly done.

## Fix status in 1.0.3

All 30 items are fixed, with these limits:

- BUG-16: the unrequested brackets are gone; the small "h" in `sinh` comes from the LCD font and remains.
- BUG-28: the help page is in Bangla; the rest of the app is in English.
- Error messages read `MATH ERR0R` / `SYNTAX ERR0R` because the LCD font has no capital O.
- Still not verified: heat and battery use on a real phone, and TalkBack in actual use.

---

The report below is the original 1.0.2 review, when no code had been changed. "Expected" behaviour follows the conventions of the Casio fx-991ES PLUS, which was not tested side by side.

**Severity:** 🔴 Critical (wrong or unusable result) · 🟠 High · 🟡 Medium · ⚪ Low

---

## 1. Calculation bugs

![Wrong answers](images/wrong-answers.png)

| ID | Sev. | Steps | Actual | Expected | Likely cause |
|---|---|---|---|---|---|
| BUG-01 | 🔴 | Any result above about 9.2×10¹⁸: `6.02 ×10ˣ 23 =`, `SHIFT ln 100 =`, `99999×99999×99999×99999 =`, `70 x! =` | Shows **1/0** | `6.02×10²³`; `70!` gives Math ERROR | The fraction conversion uses `Long` and overflows (`core/format/ContinuedFraction.kt`, `NumberFormatter.formatDouble`) |
| BUG-02 | 🔴 | `5 SHIFT ÷ 2 =` (nCr), `5 SHIFT × 2 =` (nPr), `SHIFT log 3 =` (10ˣ) | The shifted key is silently ignored: shows **52**, **52** and **3** | 10, 20 and 1000 | No entry in `SHIFT_MAP` (`core/input/ModeMaps.kt`); unmapped keys are dropped |
| BUG-03 | 🔴 | `(−) 1.5 =` then `° ’ ”` | **−2°30′0″** | −1°30′0″ | `floor()` applied to a negative value in the sexagesimal formatter |
| BUG-04 | 🟠 | `tan 90 ) =` in Deg mode | 1.633123935×10¹⁶ | Math ERROR | `MathFunctions.tand` has no check for 90° + n·180° |
| BUG-05 | 🟠 | `0 =` then `ENG`; `(−) 5000 =` then `ENG` | **NaN×10⁻²¹⁴⁷⁴⁸³⁶⁴⁸**; −5000×10⁰ | 0×10⁰; −5×10³ | `log10()` of zero or a negative number |
| BUG-06 | 🟠 | ∫x² from 0 to 1, 0 to 3, 0 to 100; d/dx x³ at 10 | 0.3333333**334**, 9.00000000**2**, 333333.333**4**, 300.000000**5** | 0.3333333333, 9, 333333.3333, 300 | Fixed 50,000-step trapezoid rule; two-point derivative with h = 7×10⁻⁴ (`core/math/SubresProcessor.kt`) |
| BUG-07 | 🔴 | Leave a bracket open: `sin 30 =`, `2×(3+4 =` | **errOr** | 0.5 and 14 (closing brackets are optional before `=`) | The parser requires `)` (`core/math/Parser.kt`). The sin, cos, tan and log keys all insert `(`, so students hit this constantly |
| BUG-08 | 🟡 | `6 ÷ 2 ( 1 + 2 ) =` | 9 | 1 (fx-991ES PLUS gives implied multiplication higher priority) | Implied multiplication is treated like `×` |

## 2. Display bugs

![Fraction and bracket layout](images/display-layout.png)

| ID | Sev. | Problem | Likely cause |
|---|---|---|---|
| BUG-09 | 🟠 | After a fraction, the cursor, `×`, `+` and digits line up with the **numerator** instead of the fraction bar (reported by the owner) | `display/MathLayout.kt`: the fraction's baseline is set to its vertical centre (`ascent = totalH / 2`) |
| BUG-10 | 🟡 | Brackets stay at digit height around a fraction and look detached | Brackets are drawn as plain text and never stretch |
| BUG-11 | 🔴 | Tall or nested fractions, for example `(2/7×9) / (5/7×9) ÷ 3`, are **cut off** at the bottom | No scaling and no vertical scrolling (`ui/DisplayLayer.kt`) |
| BUG-12 | 🔴 | In a long expression, pressing ◀ does not scroll the screen. The cursor disappears and typing happens out of sight. No ◀ ▶ overflow arrows either | `DisplayLayer` always scrolls to the end of the line and ignores the cursor position |
| BUG-13 | 🟠 | Integral limits are printed in a row, for example `∫(X)²dX03`, so limits 0 and 3 look like "03" | No integral layout with upper and lower limits |

![Integral and derivative](images/calculus.png)

| ID | Sev. | Problem | Likely cause |
|---|---|---|---|
| BUG-14 | 🟠 | The SETUP menu lines overlap and the last line is cut off. Options 1, 2 and 7 are blank (`1:______`) | The menu is rendered as fraction-sized text with too little height; unfinished entries |
| BUG-15 | 🟠 | Two keys have **no label** (the CALC/SOLVE and RCL positions). Shift labels for 10ˣ, nCr, nPr and others are absent | Keypad artwork |
| BUG-16 | ⚪ | Unrequested brackets appear: `(2)¹⁰`, `(e)¹`, `(X)²`. The "h" in `sinh` is drawn like a subscript | Template design and font |
| BUG-17 | 🟡 | No **M** indicator when the independent memory holds a value | `ui/IndicatorLayer.kt` |

![Setup menu and error message](images/menus-errors.png)

## 3. Feature and usability problems

| ID | Sev. | Problem |
|---|---|---|
| BUG-18 | 🟠 | **CALC, SOLVE and RCL do nothing.** The Play listing names RCL as a feature |
| BUG-19 | 🔴 | **History is effectively missing.** ▲ replay works only until `AC` is pressed. There is no history list, typed but unsolved input is lost, and everything is lost when Android closes the app |
| BUG-20 | 🟠 | Exact forms are not shown: `√8` gives 2.828427125 (not 2√2), `sin 45` gives 0.7071067812 (not √2/2), `2π×7` gives 43.98229715 (not 14π) |
| BUG-21 | 🔴 | Only **COMP** and **CMPLX** modes exist. There is no STAT, EQN (quadratic and simultaneous equations), TABLE, BASE-N, MATRIX or VECTOR |
| BUG-22 | 🟠 | Missing functions: nCr, nPr, Pol, Rec, Abs, Ran#, 10ˣ |
| BUG-23 | 🟡 | Every error is shown as `errOr`. There is no Math ERROR or Syntax ERROR distinction and no hint to press ◀ to fix the input |
| BUG-24 | 🟡 | CONST asks for `Number 01~40?` without listing the names, so students cannot know which number to type |
| BUG-25 | 🟡 | No key vibration or sound, no press-and-hold repeat on `DEL` or the arrows, and tapping the screen does not move the cursor |
| BUG-26 | 🟡 | The keys have no TalkBack labels, so the app is unusable with a screen reader |
| BUG-27 | 🟠 | There is **no "Report a problem"** option. Settings only shows `hi@mkshaon.com` |
| BUG-28 | 🟡 | English only, with no Bangla guide explaining SHIFT, ALPHA, modes or common tasks |
| BUG-29 | 🟡 | Large numbers are hard to read: no digit separators (neither 1,234,567 nor 12,34,567) |
| BUG-30 | 🟡 | The Play listing promises "memory keys (… RCL) and equation history", which do not work as described (see BUG-18, BUG-19) |

## 4. Impact on students

| Student | What goes wrong |
|---|---|
| Physics | Large constants and results show as `1/0` (BUG-01); constants have no names (BUG-24) |
| Chemistry | Avogadro's number cannot be used (BUG-01) |
| General Math, classes 9–10 | `errOr` on open brackets (BUG-07); no surd answers (BUG-20) |
| Higher Math | No equation, matrix or vector modes (BUG-21); unreadable integral limits (BUG-13); nCr and nPr give wrong numbers (BUG-02) |
| ICT (college) | No binary, octal or hexadecimal conversion (BUG-21) |
| Biology, Commerce, Arts | No statistics mode (BUG-21); long amounts are hard to read (BUG-29) |

## 5. Checked and working

- Operator precedence, fraction addition, `0.1 + 0.2 = 3/10`, percent
- sin, cos, tan and their inverses with closed brackets; Deg and Rad modes
- log, ln, logₐb, square, cube and nth roots, powers, factorial up to 20
- Simple complex-number arithmetic, memory A–F, `Ans`, editing an earlier line with ◀
- Layout on a small 720 × 1280 screen
- **Heat and performance:** 0 % CPU when idle, about 2 frames per second for the cursor blink, about 63 MB memory, no app crash during testing

## 6. Not verified

- Heat, battery use and frame smoothness on a **real phone** (an emulator cannot measure them)
- Gra mode, the values of all 40 constants, the comma decimal format, TalkBack in actual use
- Most hyperbolic functions and complex polar forms

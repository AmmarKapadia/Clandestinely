# CuacaUM Test Log

What we tested, how, and what we found. Add one section per feature or issue,
newest at the bottom. Bugs that are not fixed straight away also get a GitHub issue.

Result key: **Pass**, **Fail**, **Fixed** (failed, then fixed and re-tested), **To do** (not tested yet).

---

## M7 Emergency Info: TalkBack and large text (#50)

### Setup

| | Arieth's run | Daniel's run | TalkBack run (done with Claude Code) |
|---|---|---|---|
| Date | _to add_ | 2026-12-20 | 2026-12-24 |
| Device | _to add_ | Android emulator (Medium Phone, API 37) | Same emulator, TalkBack 17 |
| Build | _to add_ | `main` + PR #52, debug build | `main` + PR #52, debug build |
| Phone font size | _to add_ | 1.0, 1.3, 1.5, 2.0 (largest) | 1.0 for TalkBack, 2.0 for L6 |
| App text size | _to add_ | Normal and Large | Normal for TalkBack, Large for L6 |
| Language | English and Malay | English and Malay | English and Malay |

### Large text

| # | What was checked | Result | Notes |
|---|---|---|---|
| L1 | SOS buttons (UM Security, Call 999) stay inside their borders | Fixed | Text went past the button border. Fixed by adjusting the button padding and size. |
| L2 | SOS button labels don't break in the middle of a word | Fixed | At the largest phone font with app text Large, "UM SECURITY" broke as "SECURIT / Y" (Malay "KESELAMATAN UM" breaks even sooner). Fixed in PR #52: the buttons go one above the other when a word doesn't fit, and stay side by side otherwise. Re-tested at all the sizes above in both languages. |
| L3 | Emergency directory header and cards readable, nothing cut off | Pass | |
| L4 | Hazard section header ("Campus Weather Hazard SOPs") readable | Pass | |
| L5 | All five hazard cards open, and the full text shows | Pass | Checked at phone font 2.0 + app text Large. |
| L6 | New heat and haze cards at large text | Pass | Checked in English and Malay at phone font 2.0 + app text Large. Checked again on 2026-12-24 with Claude Code after the 999 lines were reworded. |

### TalkBack

| # | What was checked | Result | Notes |
|---|---|---|---|
| T1 | "UM" read as letters, not the word "um" | Fixed | Added "U M" TalkBack labels. |
| T2 | "SOPs" read as letters | Fixed | Added "S O P s" TalkBack label to the section title. |
| T3 | JPPHB hours read clearly | Fixed | Was read as "8 am, 5 pm". The label now says "8 am to 5 pm" / "8 pagi hingga 5 petang". |
| T4 | Malay heat card read correctly | Fixed | TalkBack spelled "ketikan" letter by letter. "Ketikan" means "typing", so the heading was changed to "TANDA PENYAKIT HABA" (heat illness signs) and the TalkBack-only copy of the text was removed. |
| T5 | Call buttons (UM Security, Call 999) read properly | Pass | Reads "U M SECURITY. Button" and "CALL 999. Button", and the Malay labels. UM Security opens the dialer with the right number. |
| T6 | Directory cards (ambulance, clinic, Bomba, JPPHB) read name, number and "Call" | Pass | English: name, number and "Call" read on all four. Malay: names read on all four, number and hours checked on JPPHB; "Hubungi" at the end was not seen. |
| T7 | All five hazard cards can be opened and closed with TalkBack | Pass | Double tap opens and closes all five in English and Malay. TalkBack says nothing at the moment of the tap; the new state is read when the card is focused again. |
| T8 | Open/closed state is announced on hazard cards | Fixed | The arrow always said "Expand", even when the card was open. It now says "Collapse" / "Tutup" and points up when the card is open. |
| T9 | Hazard card headers are big enough to tap (48dp) | Fixed | Were about 20dp tall. Now at least 48dp. |

### Open items

- T5–T7 were run by Claude Code with TalkBack 17 on the emulator, reading its on-screen speech text. Not yet listened to on a real phone.
- Arieth's setup column still needs a date, device and text sizes.
- Outside this section: at the largest text size the temperature on the weather card wraps and overlaps itself (M1).

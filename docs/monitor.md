# MPF-II monitor and ROM routines

Facts collected from the MPF-II User's Manual (chapters 3 to 5), in our own
words. **✓** marks what `MonitorReferenceTest` checks against the ROM; the rest
is as the manual states it.

## Monitor commands

Enter with `CALL -159` (the prompt is `@`); Ctrl-C and Return go back to BASIC.
All numbers are hexadecimal.

| Command | Does | |
| --- | --- | --- |
| `300` | Show one byte | ✓ |
| `300.30F` | Show a range | ✓ |
| `300:11 22 33` | Store bytes | ✓ |
| `304<300.30BM` | Copy `300`-`30B` to `304` | ✓ |
| `304<300.30BV` | Compare; prints only the differences | ✓ |
| `320L` | List as instructions | ✓ |
| `320G` | Run; `RTS` returns to the monitor | ✓ |
| `I`, `N` | Inverse, normal | ✓ |
| `10+12`, `5-8` | Hexadecimal sum and difference | ✓ |
| `4000.40FFW "NAME"` | Write a range to tape, named | ✓ |
| `4000.40FFR "NAME"` | Find the name and read it back | ✓ |
| `4000.40FFWA`, `4000.40FFRA` | Write and read in the Apple II format | ✓ |

The overlapping copy is a fill: after `400:11 22`, `402<400.41DM` repeats the
pair up to `41F`.

The page of the scan that covers `L`, `G` and the last commands is missing; those
rows come from the ROM.

## Routines

Load the registers and `JSR`.

### Text

| Address | Name | Does | |
| --- | --- | --- | --- |
| `$FDED` | COUT | Print A, through the vector at `$36/$37` | ✓ |
| `$FDF0` | COUT1 | Print A on the screen; keeps all registers. Handles return, line feed and bell | ✓ |
| `$FD8E` | CROUT | Print a return | ✓ |
| `$FD8B` | CROUT1 | Clear to the end of the line, then return | ✓ |
| `$FDDA` | PRBYTE | Print A as two hex digits | ✓ |
| `$FDE3` | PRHEX | Print the low four bits of A | ✓ |
| `$F941` | PRNTAX | Print A and X as four hex digits | ✓ |
| `$F948` | PRBLNK | Print three spaces | ✓ |
| `$F94A` | PRBL2 | Print X spaces (0 means 256) | ✓ |
| `$FF2D` | PRERR | Print `ERR` and beep | ✓ |
| `$FE80` | SETINV | Inverse from now on; leaves Y = `$7F` | ✓ |
| `$FE84` | SETNORM | Normal again; leaves Y = 0 | ✓ |

Printed characters have the high bit set: `A` is `$C1`. `CHR$(242)`, or `$F2`,
makes the next one come from the [graphic set](graphic-characters.png).

Not in the manual, but found in the ROM and used by the examples: `$FC58` clears
the screen (about a second), and the cursor is at column `$24`, row `$25`.

### Input

| Address | Name | Does | |
| --- | --- | --- | --- |
| `$F043` | SCAN1 | Look at the keyboard once: carry set and the key in A, or carry clear. Uses `$06`-`$09` | ✓ |
| `$FD0C` | RDKEY | Wait for a key; unlike on an Apple II, shows no cursor | ✓ |
| `$FD6A` | GETLN | Read a line after the prompt in `$33`; X is its length | ✓ |
| `$FD67` | GETLNZ | A return, then GETLN | ✓ |
| `$FD6F` | GETLN1 | GETLN without the prompt | ✓ |

A line is read into page 2 and can be 255 characters. Ctrl-X abandons it; the
left arrow erases, the right arrow steps over what was there.

SCAN1 reports a key only as the ROM decodes it. A game that needs keys held
together reads the [matrix](hardware.md#keyboard) itself.

### Low resolution graphics

| Address | Name | Does | |
| --- | --- | --- | --- |
| `$F864` | SETCOL | Set the colour to A | ✓ |
| `$F85F` | NEXTCOL | Add 3 to the colour; follow with SETCOL using `$30`, as it only changes half of that byte | ✓ |
| `$F800` | PLOT | Block at row A, column Y | ✓ |
| `$F819` | HLINE | Row A, from column Y to the one in `$2C` | ✓ |
| `$F828` | VLINE | Column Y, from row A to the one in `$2D` | ✓ |
| `$F869` | SCRN | A = colour of the block at row A, column Y | ✓ |
| `$F832` | CLRSCR | Clear the screen | ✓ |
| `$F836` | CLRTOP | Clear the top 40 rows | ✓ |

### Other

| Address | Name | Does | |
| --- | --- | --- | --- |
| `$FCA8` | WAIT | Delay (26 + 27A + 5A²) / 2 cycles; A ends 0, X and Y are kept | ✓ |
| `$FF4A` | IOSAVE | Store A, X, Y, P, S in `$07F0`-`$07F4` | ✓ |
| `$FF3A` | BELL | Print a bell character | ✓ |
| `$FBD9` | BELL1 | Beep for a tenth of a second | ✓ |

## Text window and flags

| Address | Holds | Normally |
| --- | --- | --- |
| `$20` | Window: left column | 0 |
| `$21` | Window: width; left + width must not exceed 40 | 40 |
| `$22` | Window: top row | 0 |
| `$23` | Window: bottom row + 1 | 24 |
| `$32` | `$00` normal, `$7F` inverse; use no other value | `$00` |
| `$33` | Prompt character | |
| `$36/$37` | Where COUT goes | COUT1 |
| `$38/$39` | Where input comes from | |
| `$4E/$4F` | Counts while waiting for a key; a seed for random numbers | |

The manual says `$32` is ANDed with characters, as on an Apple II. This ROM
exclusive-ORs it onto each row of the glyph. The two values above do what the
manual says either way. Other values work as dot patterns, so on a colour screen
a space prints as a block of colour (`POKE 50,n` in BASIC), as the Breakout
examples do for their bricks: 85 or 42 give purple and green, 213 or 170 blue and
orange, depending on whether the column is even or odd.

While listing, Ctrl-S pauses and Ctrl-Q continues.

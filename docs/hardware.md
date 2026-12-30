# MPF-II hardware

Facts collected from the MPF-II User's Manual (chapters 2, 4 and 5), in our own
words. The keyboard matrix table is the emulator's, which follows MAME.

## Memory

| Addresses | Holds |
| --- | --- |
| `$0000-$00FF` | Zero page |
| `$0100-$01FF` | Stack |
| `$0200-$02FF` | Line input buffer |
| `$0300-$03FF` | Reserved for peripherals |
| `$0400-$07FF` | Monitor |
| `$0800-$1FFF` | Free; BASIC programs start at `$0801` |
| `$2000-$3FFF` | Screen, page 1 |
| `$4000-$9FFF` | Free |
| `$A000-$BFFF` | Screen, page 2 |
| `$C000-$C0FF` | Input and output |
| `$C100-$C1FF` | ROM: floppy disk bootstrap |
| `$C200-$C2CF` | ROM: printer driver |
| `$C2D0-$EC09` | ROM: BASIC |
| `$EC0A-$FFFF` | ROM: monitor |

A model with 16K RAM shows the same memory as both screen pages.

### Zero page

| In use by the monitor | In use by BASIC |
| --- | --- |
| `$06-$09`, `$20-$49`, `$4E-$55` | `$00-$05`, `$0A-$18`, `$50-$CD`, `$D0-$D5`, `$D8-$E2`, `$E4-$EA`, `$F0-$F8` |

## Input and output

"Touch" means that reading the address is enough.

| Address | Does |
| --- | --- |
| `$C000` | Write: keyboard rows to read, and data to the printer |
| `$C010` | Read: bits 0-5 keyboard columns, bit 6 printer, bit 7 tape input |
| `$C020` | Touch: flip the tape output |
| `$C030` | Touch: flip the speaker |
| `$C050` / `$C051` | Touch: colour / black and white |
| `$C054` / `$C055` | Touch: show page 1 / page 2 |
| `$C058` / `$C059` | Touch: printer strobe low / high |
| `$C05A` / `$C05B` | Touch: ROM / RAM at `$C100-$FFFF` (64K models) |
| `$C05E` / `$C05F` | Touch: Control key off / on the columns |

A read touches a switch once. A write reads first and so touches it twice, which
leaves the two that flip (`$C020`, `$C030`) as they were.

## Screen

280 by 192 dots, 40 bytes a line. Bits 0-6 of a byte are seven dots, bit 0 on the
left; bit 7 picks the colours. Line `y` of page 1 starts at

    $2000 + (y & 7) * $400 + ((y >> 3) & 7) * $80 + (y >> 6) * $28

Text is 24 rows of 40 characters drawn into the same memory, 64 characters in
normal or inverse, plus the [graphic set](graphic-characters.png).

On a colour screen a lone dot is purple in an even column and green in an odd
one, or blue and orange when bit 7 is set. Neighbouring dots are white.

There is no register for where the beam is. Following MAME, not the manual, a
read of `$C030`, `$C050-$C05F` or `$C080-$C0FF` returns the byte being drawn (the
"floating bus"), so a program can wait for a marker byte it has put on screen.

Low resolution is 40 by 48 blocks:

| 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| black | green | purple | white | green | orange | blue | white |

8 to 15 repeat these, except that 8 is purple. A monochrome screen shows only
white and grey.

## Keyboard

Write a row mask to `$C000`, then read the columns from `$C010`; a set bit is a
key held down.

| Mask | 1 | 2 | 4 | 8 | 16 | 32 |
| --- | --- | --- | --- | --- | --- | --- |
| `$01` | Shift | B | V | C | X | Z |
| `$02` | | G | F | D | S | A |
| `$04` | Space | T | R | E | W | Q |
| `$08` | Left | 5 | 4 | 3 | 2 | 1 |
| `$10` | Right | 6 | 7 | 8 | 9 | 0 |
| `$20` | Down | Y | U | I | O | P |
| `$40` | Up | H | J | K | L | : |
| `$80` | Return | N | M | , | . | / |

Control appears in bit 0 after touching `$C05F`. Reset is wired to the processor,
not the matrix.

Codes of the keys without a printed character: Return `$8D`, Left `$88`, Right
`$95`, Down `$F1`, Up `$F0`. Ctrl-B switches typing to the graphic characters and
back.

## Printer

Write a byte to `$C000`, then take the strobe low (`$C058`) and high again
(`$C059`). Bit 6 of `$C010` is set while the printer is busy.

The ROM prints only dots, both for `PRTON` and for `HC`: `$01` to start, then
for each dot line `$05` and 40 bytes as in screen memory, without bit 7. This is
read off what the ROM sends. Whether the printer also printed characters sent to
it, we do not know; the emulator writes such bytes to `printer.txt`.

## Sound and tape

The speaker and the tape output are single bits that a program flips; the rate of
flipping is the pitch. Tape input is bit 7 of `$C010`.

## Expansion connector

50 pins, for cartridges and peripherals.

| Pins | Signal |
| --- | --- |
| 1 | IOSEL, low for `$C000-$C0FF` |
| 2-17 | Address A0-A15 |
| 18 | Read/write |
| 19, 20, 35, 41 | Low for `$8000-$9FFF`, `$E000-$FFFF`, `$6000-$7FFF`, `$C100-$DFFF` |
| 21, 22 | RDY, DMA |
| 23, 28 | Interrupt daisy chain out, in |
| 24, 27 | DMA daisy chain out, in |
| 25, 26, 34, 50 | +5 V, ground, -5 V, +12 V |
| 29, 30, 31 | NMI, IRQ, reset |
| 32 | Low to replace on-board memory with external |
| 33 | Not connected |
| 36 | Sound in |
| 37, 38, 40 | 2 MHz clock, phase 1, phase 2 |
| 39 | Low to disable on-board input and output |
| 42-49 | Data D0-D7 |

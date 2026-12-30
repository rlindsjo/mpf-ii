# mpf-ii

A simulator for the Multitech
[Micro-Professor II](https://en.wikipedia.org/wiki/Microprofessor_II), written
in Java.

This is a nostalgia project: the MPF-II was the first computer I had, one my dad
bought when I was about ten. I wanted to use it again.

## Build

Requires JDK 21 or newer.

    ./gradlew build
    ./gradlew run    # boots the ROM, or shows a test pattern without it
    ./gradlew tapes  # puts every example on tapes/games.tape

To also run Klaus Dormann's 6502 functional test, put
[`6502_functional_test.bin`](https://github.com/Klaus2m5/6502_65C02_functional_tests)
in `src/test/resources`. Without it that test is skipped.

## Layout

- `net.tilialacus.mpf2.core` – machine logic, no UI dependencies
- `net.tilialacus.mpf2.app` – Swing presentation and input

The BASIC commands are described in [docs/basic.md](docs/basic.md).

A small game is in `examples` three times over, played with A and D (the machine code ones
also with the arrow keys), to compare:

| File | What it is | Steps a second |
| --- | --- | --- |
| `breakout.bas` | BASIC; paste it and type `RUN` | about 11 |
| `breakout_text.asm` | The same game in machine code, using the ROM's text routines | 21, or 170 without its delay |
| `breakout.asm` | Machine code drawing its own graphics, moving by pixels | 43 |

The `.asm` files go on a tape; see Making tapes.

## Colour

The screen follows the machine's own switch: black and white at start, colour
after `GR`, `HGR` or `HGR2`, and black and white again after `TEXT`. The shades
are approximate. Machine > Black and White Monitor keeps it monochrome.

## Worm

`examples/worm.asm` is a worm that grows and speeds up with each fruit, and dies
on the walls or on itself. Steer with W, A, S and D or the arrow keys; it starts
on your first key, and Space starts over.

    ./gradlew -q mktape --args="games.tape WORM examples/worm.asm"

Then `LOADT "WORM"` and `RUN`.

## C

Programs can be written in C with [cc65](https://cc65.github.io/); see
[cc65/README.md](cc65/README.md). `examples/c` has the games in C too.

## Pause

Machine > Pause, Command+P on a Mac and the Pause key elsewhere, stops the
machine. The menus still work, so the colour styles can be compared on a frozen
picture.

When a Breakout game ends, Space starts a new one.

## Power cycle

Machine > Reset is the machine's Reset key: it leaves memory as it was. Machine >
Power Cycle is the power switch: memory is emptied and the ROM starts from
scratch. Use it when a program has left things so that Reset does not help. The
tape stays in.

## Printer

What the machine prints (`PRTON`, `HC` or Ctrl+P) is added to `printer.txt` and
`printer.png` in the folder the emulator is started from. The picture is the
paper as printed, as the ROM sends only dots. The text is read back from those
dots; graphics and graphic characters show as `?` there. Delete the files to
start on fresh paper.

## Sound

The speaker is played through the computer's sound output. Machine > Sound turns
it off. It is silent while the emulator runs faster than real time, during a
paste or an audio tape. Programs make sound by reading `$C030`; from BASIC, for
example:

    10 FOR I=1 TO 300:X=PEEK(-16336):NEXT

`PRINT CHR$(7)` rings the bell.

## Following the beam

Machine > Floating Bus makes a read of the speaker or a display switch return the
byte being drawn, so that a program can tell where the beam is. MAME does this
for the MPF-II; we have not seen it confirmed on a real one, so it is off unless
chosen. `breakout.asm` uses it when it is there and then does not flicker. Turn
it on before starting the game.

## Television

Machine > 50 Hz (PAL) or 60 Hz (NTSC) sets how often the screen is scanned. It
starts at 50 Hz, as in Europe. Programs run at the same speed with either.

The Machine menu has three colour styles. Sharp shows every dot. Soft shows
colour in steps of two dots, so that areas of different colours line up. Smooth
blurs colour sideways more than brightness, nearer to a television, and is the
one chosen at start.

To start with a tape already inserted, name it:

    ./gradlew run --args="games.tape"

## Loading from the list

Tape > Contents... lists what is on the tape. Pick one and choose Load and Run,
or Load. The emulator presses Reset and types the commands for you.

## The games tape

`./gradlew tapes` writes `tapes/games.tape` with every example:

    ./gradlew run --args="tapes/games.tape"

Then `LOADT` one of these, and `RUN`:

| Name | Game | In C |
| --- | --- | --- |
| `BREAK` | Breakout in BASIC | |
| `BRKTXT` | Breakout in machine code, with the ROM's text | `CBRKT` |
| `BRKOUT` | Breakout in machine code, drawing its own pixels | `CBRKO` |
| `WORM` | Worm | `CWORM` |

`HELLO` is a first C program. The C ones are only there if cc65 is installed.
`SAVE` writes to whichever tape is inserted, and `./gradlew tapes` starts
`games.tape` over, so use one of your own for that. It can live in `tapes/` too,
which git ignores.

## Keyboard

Type as usual: the character your layout produces is what the MPF-II gets.

| Host | MPF-II |
| --- | --- |
| Enter | Return |
| Arrows | Arrows |
| Backspace | Left arrow |
| Ctrl + letter | Ctrl + letter (Ctrl+C stops a program) |
| Shift + Ctrl + key | The BASIC keyword on that key |
| F12, or Machine > Reset | Reset |

Keywords: 1 STOP, 2 CONT, 3 SAVE, 4 LOAD, 5 RUN, 6 LIST, 7 PRTON, 8 HC, 9 DEL,
0 NEW, Q INVERSE, W RESTORE, E REM, R READ, T TO, Y STEP, U RETURN, I INPUT,
O ON, P PRINT, A AT, S DIM, D DATA, F FOR, G GOTO, H HOME, J HPLOT, K HCOLOR,
L HGR, Z DEF, X FN, C IF, V THEN, B GOSUB, N NEXT, M PLOT, comma COLOR,
period GR, semicolon (ö) PEEK, slash (-) POKE, space TEXT, left HTAB,
right HLIN, down VTAB, up VLIN. The keys in brackets are for Swedish layouts.

## Paste

Edit > Paste (Cmd+V on a Mac, otherwise Shift+Insert) types the clipboard into the machine,
faster than real time. Characters the MPF-II lacks are left out and reported.
Reset stops a paste.

## Tape

`SAVE` and `LOAD` use a file instead of audio. Choose one with Tape > Insert;
a new name gives an empty tape.

| Command | Does |
| --- | --- |
| `SAVE T "NAME"` | Appends the program, with a name of up to 6 characters |
| `LOAD T "NAME"` | Finds the program by name, anywhere on the tape |
| `LOAD T` | Loads the next program |
| `SAVE A`, `LOAD A` | Same, in the unnamed Apple II format |

The monitor's `W` and `R` commands use the tape too. After the last program,
loading waits until Reset. Tape > Rewind starts over, and Tape > Contents lists
what is there.

The file is `MPFT`, a version byte, then records of type, 2 byte length (low
first) and payload. `D` records are tape blocks. `N` records are free-form names
for tools to add; the emulator skips them.

## Audio tapes

Insert a `.wav` recording of a cassette in the Apple II format and the ROM
decodes the sound itself, as from a real recorder:

    ./gradlew run --args="tapes/game.wav"

Type `LOAD A` for a BASIC program, or in the monitor `2000.3FFFRA` for bytes,
giving the range they were saved from. There is nothing to press: the recording
moves while the ROM is reading, and Tape > Rewind starts it over. The emulator
runs faster meanwhile. A recording has no list of contents.

`SAVE A`, the monitor's `WA` and `STORE` record onto it. A name that does not
exist yet is a blank cassette:

    ./gradlew run --args="tapes/mine.wav"

Saving adds to the end of the file and leaves what is there alone. `SAVE T` is
not recorded; use a `.tape` file for that.

The two BASICs number their keywords alike, so Applesoft programs load. What
relies on Apple II hardware, such as its text screen or keyboard, will not work,
and neither will Integer BASIC.

## Making tapes

`mktape` appends one program to a tape, creating the file if needed:

    ./gradlew -q mktape --args="games.tape CANNON cannon.bas"

A `.bas` listing needs a line number on every line. It is typed into the ROM
and saved with `SAVE T`; load it with `LOAD T "CANNON"`.

`.asm` source is assembled at the address its `.org` gives and stored as a BASIC
program which copies the code there and starts it, so it too loads with
`LOADT` and then `RUN`:

    ./gradlew -q mktape --args="games.tape BRKOUT examples/breakout.asm"

This takes code up to about 6 KB. A binary file can be made to load the same
way, started at its load address, by adding `run`:

    ./gradlew -q mktape --args="games.tape HELLO hello.bin 4000 run"

Without `run` it is stored as it is, with a hex load address, for the monitor:

    ./gradlew -q mktape --args="games.tape CODE code.bin 4000"

`mktape` prints what to type to load and start it.

## Assembler

A small two pass 6502 assembler with the documented instructions: labels,
constants, `+ - * /`, `<` and `>` for low and high bytes, and `.org`, `.byte`,
`.word` and `.res`. See `Assembler.java` for the syntax.

## Reference

- [BASIC](docs/basic.md)
- [Monitor commands and ROM routines](docs/monitor.md)
- [Hardware](docs/hardware.md)

## ROM

The system ROM is copyrighted and not included. It is part of the `mpf2` ROM
set used by [MAME](https://www.mamedev.org/), so searching for `mpf2.zip` should
turn it up. Take `mpf_ii.rom` from that archive, put it in
`src/main/resources/roms/` and build again.

[MAME's driver](https://github.com/mamedev/mame/blob/master/src/mame/apple/tk2000.cpp)
gives these values to check it against:

- Size: 16384 bytes
- CRC32: `8780189f`
- SHA-1: `92378b0db561632b58a9b36a85f8fb00796198bb`

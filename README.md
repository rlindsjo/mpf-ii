# mpf-ii

A simulator for the Multitech Micro-Professor II, written in Java.

## Build

Requires JDK 21 or newer.

    ./gradlew build
    ./gradlew run    # boots the ROM, or shows a test pattern without it

To also run Klaus Dormann's 6502 functional test, put
[`6502_functional_test.bin`](https://github.com/Klaus2m5/6502_65C02_functional_tests)
in `src/test/resources`. Without it that test is skipped.

## Layout

- `net.tilialacus.mpf2.core` – machine logic, no UI dependencies
- `net.tilialacus.mpf2.app` – Swing presentation and input

The BASIC commands are described in [docs/basic.md](docs/basic.md).

`examples/breakout.bas` is a small game: paste it, type `RUN`, and move with A
and D.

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

## Making tapes

`mktape` appends one program to a tape, creating the file if needed:

    ./gradlew -q mktape --args="games.tape CANNON cannon.bas"
    ./gradlew -q mktape --args="games.tape CODE code.bin 4000"

A `.bas` listing needs a line number on every line. It is typed into the ROM
and saved with `SAVE T`; load it with `LOAD T "CANNON"`.

A binary is stored with its hex load address. Load and start it from the
monitor, giving the first and last address:

    CALL -159
    4000.40FFR "CODE"
    4000G

## ROM

The system ROM is not included. See `src/main/resources/roms/README.md`.

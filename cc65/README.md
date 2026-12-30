# C on the MPF-II

[cc65](https://cc65.github.io/) has no MPF-II target. This folder adds what its
bare `none` target lacks.

Install cc65 (`brew install cc65`; tried with 2.19). The build looks for it on
the `PATH` and in the usual Homebrew folders; elsewhere, name its `bin` folder
with `-Pcc65=<folder>`. Without cc65 the rest of the project builds as usual.

## Building

| Command | Builds |
| --- | --- |
| `./gradlew cc65Lib` | `build/cc65/mpf2.lib`, the library to link with |
| `./gradlew cPrograms` | the programs in `examples/c`, into `build/cc65/examples` |
| `./gradlew tapes` | `tapes/games.tape`, with every example |

## Your own program

From the project folder, after `./gradlew cc65Lib`:

    cl65 -t none -C cc65/mpf2.cfg -I cc65/include -Oirs -o hello.bin hello.c build/cc65/mpf2.lib
    ./gradlew -q mktape --args="mine.tape HELLO hello.bin 4000 run"
    ./gradlew run --args="mine.tape"

Then type `LOADT "HELLO"` and `RUN`.

`cl65` leaves `hello.o` beside the source. Add `-m hello.map` to see where
everything went. With `run`, the program and its loader must fit below the
screen, about 6 KB of code and data. A bigger one goes on the tape without `run`:

    ./gradlew -q mktape --args="mine.tape BIG big.bin 4000"

and is started from the monitor, as `mktape` then prints.

## What a program gets

- `printf`, `puts`, `getchar`, `fgets` and the rest of stdio, on the screen and
  keyboard. The machine has no lower case: it is printed as upper case. Input is
  a line at a time, edited as in BASIC. There are no files.
- [`mpf2.h`](include/mpf2.h): the cursor, inverse text, single keys, the keyboard
  matrix, the screen, the switches and the ROM's delay.

## Memory

| Addresses | Holds |
| --- | --- |
| `$0080-$009F` | zero page for the C runtime |
| `$4000` onwards | the program, its variables, then `malloc`'s memory |
| `$9800-$9FFF` | the C stack |

[`mpf2.cfg`](mpf2.cfg) sets these.

**A program does not return to BASIC.** The zero page it takes belongs to BASIC,
and nothing saves it. When `main` returns, the machine sits there until Reset.
If Reset does not bring BASIC back, say after a stray pointer, use Machine >
Power Cycle and load again. Keeping BASIC's bytes, so that a program can return,
could be added as an option.

## Speed

C is larger and slower than hand written assembly. `breakout.c` had to work out
each move while the ball was showing, and draw it at the start of the next frame,
where `breakout.asm` can simply do one after the other.

# Examples

Small games for the MPF-II, all loadable from [`games.tape`](games.tape).

| File | On the tape | What it is | Keys |
| --- | --- | --- | --- |
| [`breakout.bas`](breakout.bas) | `BREAK` | Breakout in BASIC, drawn with text | A, D |
| [`breakout_text.asm`](breakout_text.asm) | `BRKTXT` | The same game in machine code, using the ROM's text routines | A, D or arrows |
| [`breakout.asm`](breakout.asm) | `BRKOUT` | Breakout drawing its own pixels: a smaller, smoother ball | A, D or arrows |
| [`worm.asm`](worm.asm) | `WORM` | A worm that grows on fruit and dies on the walls or itself | W, A, S, D or arrows |

The three Breakouts show what each way of programming the machine gives: BASIC
is the slowest, and drawing the pixels yourself looks best. Space starts a new
game in all four when one is over.

## Playing

From the project folder:

    ./gradlew run --args="examples/games.tape"

Type `LOADT "WORM"` (or another name), wait for `OK`, then type `RUN`.

## After a change

    ./gradlew examplesTape

rebuilds `games.tape`. A test fails while the tape and the sources differ.

# Examples

Small games for the MPF-II, all on the tape that `./gradlew tapes` builds.

| File | On the tape | What it is | Keys |
| --- | --- | --- | --- |
| [`breakout.bas`](breakout.bas) | `BREAK` | Breakout in BASIC, drawn with text | A, D |
| [`breakout_text.asm`](breakout_text.asm) | `BRKTXT` | The same game in machine code, using the ROM's text routines | A, D or arrows |
| [`breakout.asm`](breakout.asm) | `BRKOUT` | Breakout drawing its own pixels: a smaller, smoother ball | A, D or arrows |
| [`worm.asm`](worm.asm) | `WORM` | A worm that grows on fruit and dies on the walls or itself | W, A, S, D or arrows |
| [`moths.asm`](moths.asm) | `MOTHS` | Moth Raid: shoot down a swarm before it reaches your lantern | A, D or arrows, Space fires |
| [`gemmole.asm`](gemmole.asm) | `MOLE` | Gem Mole: dig for gems among falling rocks, in five scrolling colour caves | W, A, S, D or arrows |

The three Breakouts show what each way of programming the machine gives: BASIC
is the slowest, and drawing the pixels yourself looks best. Space starts a new
game in all of them when one is over. All have sound.

Moth Raid moves one moth in each picture, as early arcade machines did: the
swarm ripples along, and steps faster with every moth you burn.

In Gem Mole, gather as many gems as the cave asks for, then leave by the exit
that opens. Rocks and gems fall when nothing holds them and roll off each
other. Beetles and moths blow up when something lands on them, and a moth leaves
gems behind. Hold Space with a direction to dig or take without moving, and
press R to give up a life when you are shut in. The machine cannot scroll, so the
view moves a whole tile at a time and only the tiles that changed are drawn.

## In C

The same games, built with cc65 (see [cc65/README.md](../cc65/README.md)):

| File | On the tape | Ported from |
| --- | --- | --- |
| [`c/breakout_text.c`](c/breakout_text.c) | `CBRKT` | `breakout_text.asm` |
| [`c/breakout.c`](c/breakout.c) | `CBRKO` | `breakout.asm` |
| [`c/worm.c`](c/worm.c) | `CWORM` | `worm.asm` |
| [`c/hello.c`](c/hello.c) | `HELLO` | asks your name, with `fgets` and `printf` |

`c/hires.c` is what the two drawing their own dots share. A C program does not
return to BASIC: press Reset.

## Playing

From the project folder:

    ./gradlew tapes
    ./gradlew run --args="tapes/games.tape"

Type `LOADT "WORM"` (or another name), wait for `OK`, then type `RUN`.

Run `./gradlew tapes` again after changing an example.

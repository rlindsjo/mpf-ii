# MPF-II BASIC

A reference for the BASIC in the MPF-II ROM, which is close to Applesoft.

To try an example, type `NEW`, then copy it and use Edit > Paste. Each grey
block after an example is what it prints after `RUN`.

`BasicReferenceTest` pastes every example into the ROM and compares what it
prints. The descriptions also draw on the manual and on general Applesoft
knowledge, so details that no example shows have not been tried.

## Program

### NEW

`NEW`

Erases the program and variables. Shift+Ctrl+0.

```basic
10 PRINT 1
NEW
PRINT "GONE"
LIST
PRINT "EMPTY"
RUN
```

```text

```

### RUN

`RUN [line]`

Starts the program, from a line number if given. Shift+Ctrl+5.

```basic
10 PRINT "TEN"
20 PRINT "TWENTY"
RUN 20
```

```text
TWENTY
```

### LIST

`LIST [first][,last]`

Shows the program. Shift+Ctrl+6. Ctrl+S pauses a long listing.

```basic
10 REM ONE
20 END
RUN
LIST
```

```text
>LIST
10  REM  ONE
20  END
```

### DEL

`DEL first,last`

Removes a range of lines. Shift+Ctrl+9.

```basic
10 PRINT 1
20 PRINT 2
30 PRINT 3
DEL 10,20
RUN
```

```text
3
```

### END, STOP, CONT

`END    STOP    CONT`

`END` finishes quietly. `STOP` breaks with a message, and `CONT` carries on. `STOP` is Shift+Ctrl+1, `CONT` Shift+Ctrl+2. Ctrl+C also breaks.

```basic
10 PRINT "A"
20 STOP
30 PRINT "B"
40 END
RUN
CONT
```

```text
A
BREAK IN 20
>CONT
B
```

### REM

`REM text`

A comment. Shift+Ctrl+E.

```basic
10 REM NOTHING HAPPENS
20 PRINT "OK"
RUN
```

```text
OK
```

### CLEAR

`CLEAR`

Forgets all variables but keeps the program.

```basic
10 A=5
20 CLEAR
30 PRINT A
RUN
```

```text
0
```

### TRACE, NOTRACE

`TRACE    NOTRACE`

Prints each line number as it runs.

```basic
10 TRACE
20 PRINT "X"
30 NOTRACE
RUN
```

```text
#20 X
#30
```

## Flow

### GOTO

`GOTO line`

Jumps. Shift+Ctrl+G.

```basic
10 GOTO 30
20 PRINT "SKIPPED"
30 PRINT "HERE"
RUN
```

```text
HERE
```

### GOSUB, RETURN

`GOSUB line    RETURN`

Calls a subroutine and comes back. Shift+Ctrl+B and Shift+Ctrl+U.

```basic
10 GOSUB 100
20 PRINT "BACK"
30 END
100 PRINT "SUB"
110 RETURN
RUN
```

```text
SUB
BACK
```

### POP

`POP`

Forgets the latest `GOSUB`, so the next `RETURN` goes one level further out.

```basic
10 GOSUB 100
20 PRINT "OUTER"
30 END
100 GOSUB 200
110 PRINT "NEVER"
120 RETURN
200 POP
210 RETURN
RUN
```

```text
OUTER
```

### IF…THEN

`IF condition THEN statement or line`

Runs the rest of the line only when the condition holds. Shift+Ctrl+C and Shift+Ctrl+V.

```basic
10 A=3
20 IF A>2 THEN PRINT "BIG"
30 IF A>5 THEN PRINT "HUGE"
RUN
```

```text
BIG
```

### FOR…TO…STEP, NEXT

`FOR v=a TO b [STEP s]    NEXT [v]`

A counting loop. `FOR` is Shift+Ctrl+F, `TO` T, `STEP` Y, `NEXT` N.

```basic
10 FOR I=10 TO 4 STEP -3
20 PRINT I
30 NEXT I
RUN
```

```text
10
7
4
```

### ON

`ON n GOTO line,line,…    ON n GOSUB line,line,…`

Picks the nth target. Shift+Ctrl+O.

```basic
10 ON 2 GOTO 100,200
100 PRINT "ONE":END
200 PRINT "TWO"
RUN
```

```text
TWO
```

### ONERR, RESUME

`ONERR GOTO line    RESUME`

Catches errors. `PEEK(222)` is the error number. `RESUME` retries the statement that failed.

```basic
10 ONERR GOTO 100
20 A=1/B
30 PRINT "A=";A
40 END
100 PRINT "ERROR ";PEEK(222)
110 B=2
120 RESUME
RUN
```

```text
ERROR 133
A=.5
```

## Data

### LET

`[LET] v=expression`

Sets a variable. The word `LET` is optional. `A%` holds integers and `A$` text.

```basic
10 LET A=7
20 B%=7/2
30 C$="SEVEN"
40 PRINT A;" ";B%;" ";C$
RUN
```

```text
7 3 SEVEN
```

### DIM

`DIM name(size)`

Makes an array with indexes 0 to size. Shift+Ctrl+S.

```basic
10 DIM A(20)
20 A(20)=4
30 PRINT A(20)
RUN
```

```text
4
```

### DEF FN

`DEF FN name(x)=expression    FN name(value)`

A one line function. Shift+Ctrl+Z and Shift+Ctrl+X.

```basic
10 DEF FN SQ(X)=X*X
20 PRINT FN SQ(9)
RUN
```

```text
81
```

### INPUT

`INPUT ["prompt";] v[,v…]`

Reads a typed line. Shift+Ctrl+I.

```basic
10 INPUT "AGE? ";A
20 PRINT A*2
RUN
21
```

```text
AGE? 21
42
```

### GET

`GET v$`

Reads one key, without showing it or waiting for Return.

```basic
10 GET K$
20 PRINT "GOT ";K$
RUN
Z
```

```text
GOT Z
```

### READ, DATA, RESTORE

`READ v[,v…]    DATA value,…    RESTORE`

Reads constants from the program; `RESTORE` starts over. Shift+Ctrl+R, D and W.

```basic
10 READ A,B$
20 RESTORE
30 READ C
40 PRINT A;B$;C
50 DATA 5,FIVE
RUN
```

```text
5FIVE5
```

## Text screen

The screen is 40 columns by 24 rows.

### PRINT

`PRINT [items]`

`;` joins items, `,` moves to the next column zone. `?` is short for `PRINT`. Shift+Ctrl+P.

```basic
10 PRINT "A";"B";1+1
20 PRINT "",POS(0)
30 ? "C"
RUN
```

```text
AB2
16
C
```

### TAB(, SPC(

`PRINT TAB(column)    PRINT SPC(count)`

`TAB` moves to a column, counting from 1; `SPC` prints spaces.

```basic
10 PRINT TAB(5);"X";SPC(3);"Y"
RUN
```

```text
    X   Y
```

### HOME

`HOME`

Clears the text window. Shift+Ctrl+H.

```basic
10 HOME
20 PRINT "TOP"
RUN
```

```text
TOP
```

### HTAB, VTAB

`HTAB column    VTAB row`

Moves the cursor; both count from 1. Shift+Ctrl+Left and Shift+Ctrl+Down.

```basic
10 VTAB 10:HTAB 7
20 PRINT PEEK(36);" ";PEEK(37)
RUN
```

```text
6 9
```

### POS

`POS(0)`

The cursor column, counting from 0.

```basic
10 PRINT "ABC";POS(0)
RUN
```

```text
ABC3
```

### INVERSE, NORMAL

`INVERSE    NORMAL`

Black on white text, and back. Shift+Ctrl+Q and Shift+Ctrl+Return.

```basic
10 INVERSE
20 PRINT "DARK"
30 NORMAL
RUN
```

```text
DARK
```

### FLASH

`FLASH`

Accepted, but the manual says the MPF-II does not flash text.

```basic
10 FLASH
20 PRINT "STILL"
30 NORMAL
RUN
```

```text
STILL
```

### SPEED=

`SPEED=n`

Output speed, 0 (slowest) to 255 (normal).

```basic
10 SPEED=50
20 PRINT "SLOW"
30 SPEED=255
RUN
```

```text
SLOW
```

### TEXT

`TEXT`

Returns the whole screen to text after `GR`. Shift+Ctrl+Space.

```basic
10 GR
20 TEXT
30 PRINT "TEXT"
RUN
```

```text
TEXT
```

## High resolution graphics

280 by 192 points. Text shares the same bitmap. `HGR`, `HGR2` and `GR` turn colour on and `TEXT` turns it off; in colour, white text has coloured edges.

### HGR

`HGR`

Clears the graphics window and shows the first page. Shift+Ctrl+L. On the MPF-II only the window is cleared, not the whole screen.

```basic
10 POKE 8192,255
20 HGR
30 PRINT PEEK(8192)
RUN
```

```text
0
```

### HGR2

`HGR2`

Clears and shows the second page.

```basic
10 HGR2
20 HCOLOR=3
30 HPLOT 0,0 TO 279,191
40 TEXT
50 PRINT "DONE"
RUN
```

```text
DONE
```

### HCOLOR=

`HCOLOR=n`

Colour 0 to 7: 0 and 4 are black, 3 and 7 white. Shift+Ctrl+K.

```basic
10 HGR
20 HCOLOR=3
30 HPLOT 0,0
40 PRINT PEEK(8192)
RUN
```

```text
1
```

### HPLOT

`HPLOT x,y [TO x,y…]    HPLOT TO x,y`

Plots points and lines. Shift+Ctrl+J.

```basic
10 HGR:HCOLOR=3
20 HPLOT 0,0 TO 6,0
30 PRINT PEEK(8192)
40 HPLOT 10,20 TO 200,20 TO 100,150 TO 10,20
RUN
```

```text
127
```

### DRAW, XDRAW, ROT=, SCALE=

`DRAW n [AT x,y]    XDRAW n [AT x,y]    ROT=n    SCALE=n`

Draws shape n from a shape table whose address is in 232 and 233. `XDRAW` inverts, so drawing twice erases. `ROT=16` is a quarter turn. The example makes a table holding one short line.

```basic
10 FOR I=0 TO 6:READ B:POKE 768+I,B:NEXT
20 DATA 1,0,4,0,45,45,0
30 POKE 232,0:POKE 233,3
40 HGR:HCOLOR=3:SCALE=1:ROT=0
50 DRAW 1 AT 0,0
60 PRINT PEEK(8192)
70 XDRAW 1 AT 0,0
80 PRINT PEEK(8192)
RUN
```

```text
15
0
```

### SHLOAD

`SHLOAD`

Loads a shape table from tape to just below `HIMEM:`, moves `HIMEM:` down to it and points 232 and 233 at it. On the tape are two blocks in the Apple II format: a length, low byte first, then the table. The length is one less than the number of bytes, the last address minus the first. The monitor writes them; for a table at `$310-$316`:

    CALL -159
    300:06 00
    300.301WA
    310.316WA

## Low resolution graphics

40 columns of blocks, in black, white, green, purple, orange and blue.

### GR, COLOR=, PLOT, SCRN(

`GR    COLOR=n    PLOT x,y    SCRN(x,y)`

`GR` clears the graphics window, `COLOR=` picks 0 to 15, `PLOT` sets a block and `SCRN` reads its colour. Shift+Ctrl+period, comma and M.

The MPF-II draws these blocks into the high resolution bitmap, so fewer colours stay apart. `SCRN` after setting colours 0 to 15 gives `0 1 2 3 1 5 6 3 2 1 2 3 3 5 6 3`.

```basic
10 GR:COLOR=5
20 PLOT 3,4
30 PRINT SCRN(3,4)
40 TEXT
RUN
```

```text
5
```

### HLIN, VLIN

`HLIN x1,x2 AT y    VLIN y1,y2 AT x`

Horizontal and vertical lines of blocks. Shift+Ctrl+Right and Shift+Ctrl+Up. Colour 9 reads back as 1.

```basic
10 GR:COLOR=9
20 HLIN 0,10 AT 5
30 VLIN 0,10 AT 20
40 PRINT SCRN(10,5);" ";SCRN(20,10);" ";SCRN(11,5)
50 TEXT
RUN
```

```text
1 1 0
```

## Functions: numbers

### ABS, INT, SGN

`ABS(x)    INT(x)    SGN(x)`

Size without sign; round down; -1, 0 or 1.

```basic
10 PRINT ABS(-3);" ";INT(-1.5);" ";SGN(-7)
RUN
```

```text
3 -2 -1
```

### SQR, EXP, LOG

`SQR(x)    EXP(x)    LOG(x)`

Square root, e to the power x, natural logarithm.

```basic
10 PRINT SQR(16);" ";EXP(0);" ";LOG(1)
RUN
```

```text
4 1 0
```

### SIN, COS, TAN, ATN

`SIN(x)    COS(x)    TAN(x)    ATN(x)`

Trigonometry, in radians.

```basic
10 PRINT SIN(0);" ";COS(0);" ";TAN(0);" ";ATN(1)*4
RUN
```

```text
0 1 0 3.14159266
```

### RND

`RND(x)`

A number from 0 up to 1. A positive `x` gives a new one, 0 repeats the last, a negative `x` restarts the series.

```basic
10 A=RND(-1):B=RND(1)
20 A=RND(-1):C=RND(1)
30 PRINT B=C;" ";RND(0)=C
RUN
```

```text
1 1
```

## Functions: text

### LEN, LEFT$, MID$, RIGHT$

`LEN(a$)    LEFT$(a$,n)    MID$(a$,from[,n])    RIGHT$(a$,n)`

Length and parts of a text.

```basic
10 A$="PROFESSOR"
20 PRINT LEN(A$);" ";LEFT$(A$,3);" ";MID$(A$,4,3);" ";RIGHT$(A$,3)
RUN
```

```text
9 PRO FES SOR
```

### STR$, VAL

`STR$(x)    VAL(a$)`

Number to text and back.

```basic
10 PRINT STR$(12)+"3";" ";VAL("4.5")*2
RUN
```

```text
123 9
```

### ASC, CHR$

`ASC(a$)    CHR$(n)`

Character to code and back. Graphic characters need a switch first; see below.

```basic
10 PRINT ASC("A");" ";CHR$(66)
RUN
```

```text
65 B
```

### Graphic characters

`PRINT CHR$(242);CHR$(code)`

`CHR$(242)` makes the next character, and only that one, come from the graphic
set. Without it, code 222 prints `^`.

![The graphic characters, codes 193 to 242](graphic-characters.png)

| Codes | Shapes |
| --- | --- |
| 193-199 | bars growing upwards, to a full block at 199 |
| 200-206 | bars growing to the right |
| 208-219, 224-227, 232-242 | lines, corners, curves and crossings |
| 212-215 | triangles |
| 220, 221 | diagonals |
| 222, 223 | dot, ring |
| 228-231 | spade, heart, diamond, club |

```applesoft
10 PRINT CHR$(242);CHR$(222);CHR$(242);CHR$(229)
RUN
```

## Machine

### PEEK, POKE

`PEEK(address)    POKE address,value`

Reads and writes memory. Shift+Ctrl+semicolon and slash.

```basic
10 POKE 768,200
20 PRINT PEEK(768)
RUN
```

```text
200
```

### CALL

`CALL address`

Runs machine code. `CALL -159` enters the monitor and `CALL -936` clears the window.

```basic
10 POKE 768,96
20 CALL 768
30 PRINT "BACK"
RUN
```

```text
BACK
```

### USR

`USR(x)`

Calls machine code through the jump at 10 to 12, passing a number in and out. Here it returns at once.

```basic
10 POKE 768,96
20 POKE 10,76:POKE 11,0:POKE 12,3
30 PRINT USR(5)
RUN
```

```text
5
```

### &

`&`

Calls machine code through the jump at 1013 to 1015.

```basic
10 POKE 768,96
20 POKE 1013,76:POKE 1014,0:POKE 1015,3
30 &
40 PRINT "BACK"
RUN
```

```text
BACK
```

### WAIT

`WAIT address,mask[,flip]`

Pauses until the byte at the address, exclusive-ored with `flip` and masked, is not zero.

```basic
10 POKE 768,4
20 WAIT 768,4
30 PRINT "GO"
RUN
```

```text
GO
```

### HIMEM:, LOMEM:

`HIMEM: address    LOMEM: address`

Sets the top of BASIC memory and the start of variables.

```basic
10 HIMEM: 8000
20 PRINT PEEK(115)+256*PEEK(116)
30 LOMEM: 3000
40 PRINT PEEK(105)+256*PEEK(106)
RUN
```

```text
8000
3000
```

### FRE

`FRE(0)`

Free memory. More than 32767 shows as a negative number; add 65536.

```basic
10 HIMEM: 8000
20 PRINT FRE(0)>0
RUN
```

```text
1
```

### PDL

`PDL(n)`

Reads a paddle. The emulator has none, so the value means nothing.

```basic
10 A=PDL(0)
20 PRINT "READ"
RUN
```

```text
READ
```

## Tape

With the emulator, choose a file with Tape > Insert first.

### SAVE, LOAD

`SAVE T ["name"]    LOAD T ["name"]    SAVE A    LOAD A`

Saves and loads the program. `T` is the MPF-II format with names up to 6 characters; `A` is the Apple II format. Shift+Ctrl+3 and 4.

```basic
10 PRINT 1
SAVE T "ONE"
PRINT "SAVED"
RUN
```

```text
1
```

### STORE, RECALL

`STORE array    RECALL array`

Saves and loads a numeric array, without a name: `RECALL` reads whatever comes next on the tape. `DIM` the array first.

```basic
10 DIM A(3):FOR I=0 TO 3:A(I)=I*11:NEXT
20 STORE A
30 FOR I=0 TO 3:A(I)=0:NEXT
40 RECALL A
50 FOR I=0 TO 3:PRINT A(I):NEXT
RUN
```

```text
0
11
22
33
```

## MPF-II additions

### MP, MA

`MP    MA`

`MP` moves the screen to $A000, freeing $2000-$3FFF for your program; `MA` moves it back. The manual says `MP` does not work with a disk drive attached.

```basic
10 PRINT 1
MP
RUN
MA
```

```text
1
>MA
```

### HC

`HC`

Hard copy: prints the screen on a printer. Also Ctrl+P. **No printer is emulated.** Shift+Ctrl+8.

```basic
10 PRINT "ON SCREEN"
RUN
HC
```

```text
ON SCREEN
>HC
```

### PRTON, PRTOFF

`PRTON    PRTOFF`

Starts and stops copying `PRINT` output to a printer. **No printer is emulated.** Shift+Ctrl+7 toggles.

```basic
10 PRTON
20 PRINT "BOTH"
30 PRTOFF
RUN
```

```text
BOTH
```

### PR#, IN#

`PR#n    IN#n`

Apple II slot commands. Not available.

```basic
10 PR#1
RUN
```

```text
?SYNTAX ERROR IN 10
```

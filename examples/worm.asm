; Worm for the MPF-II. Steer with the arrow keys or W, A, S and D. Eating a
; fruit makes the worm longer and quicker; running into a wall or itself ends
; the game.
;
;   ./gradlew -q mktape --args="games.tape WORM examples/worm.asm"
;
; The board is 40 by 24 cells of one byte column and 8 lines each. A grid in
; memory says what each cell holds. A cell of the worm holds the direction to
; the next one towards the head, so the tail can follow without any other list.

        .org $4000

KEYROWS = $C000         ; write: which keyboard rows to read
KEYCOLS = $C010         ; read: the keys down in those rows
COLOUR  = $C050         ; touch: show the screen in colour
SPEAKER = $C030         ; touch: flip the speaker
FONT    = $F200         ; in the ROM, 8 bytes a character, starting at @
SCREEN  = $20           ; high byte of the screen at $2000
GRID    = $5000         ; 24 rows, 64 bytes apart

COLS    = 40
ROWS    = 24
TOPWALL = 1             ; row 0 is for the score
EMPTY   = 0
UP      = 1             ; the directions, also what a worm cell holds
RIGHT   = 2
DOWN    = 3
LEFT    = 4
WALL    = 5
FRUIT   = 6
GROWTH  = 3             ; cells for each fruit
SLOWEST = 90            ; time between steps at the start, about 1/8 second
FASTEST = 40
QUICKER = 2             ; less for each fruit

ptr     = $06           ; screen address
src     = $08           ; glyph address
cell    = $FA           ; grid address

start:  JSR init
ready:  JSR random      ; how long this takes makes every game different
        JSR keys
        LDA want
        BEQ ready
        STA dir
        JSR fruit

step:   JSR wait
        LDA want
        STA dir

        LDA headx       ; the head's cell now leads on to the next one
        STA x
        LDA heady
        STA y
        JSR locate
        LDA dir
        STA (cell),Y
        LDX last        ; joined to the cells before and after it
        CMP #UP
        BEQ top
        CPX #DOWN
        BNE under
top:    INC joins       ; bit 0
under:  CMP #DOWN
        BEQ bottom
        CPX #UP
        BNE body
bottom: INC joins
        INC joins       ; bit 1
body:   LDA #2          ; and looks like the body
        JSR draw

        LDA grow        ; the tail moves unless the worm is growing
        BEQ tail
        DEC grow
        JMP head
tail:   LDA tailx
        STA x
        LDA taily
        STA y
        JSR locate
        LDA (cell),Y
        PHA
        LDA #EMPTY
        STA (cell),Y
        JSR draw        ; 0 is also the shape of nothing
        PLA
        JSR advance
        LDA x
        STA tailx
        LDA y
        STA taily

head:   LDA headx
        STA x
        LDA heady
        STA y
        LDA dir
        JSR advance
        LDA x
        STA headx
        LDA y
        STA heady
        JSR locate
        LDA (cell),Y
        BEQ onward
        CMP #FRUIT
        BEQ eat
        JMP over        ; a wall, or the worm itself

onward: JSR enter
        JMP step

eat:    JSR enter
        LDA grow
        CLC
        ADC #GROWTH
        STA grow
        SED
        LDA score
        CLC
        ADC #$10
        STA score
        LDA score+1
        ADC #0
        STA score+1
        CLD
        JSR status
        LDA #90         ; two rising notes
        LDX #24
        JSR beep
        LDA #60
        LDX #36
        JSR beep
        LDA delay
        CMP #FASTEST+1
        BCC eat1
        SEC
        SBC #QUICKER
        STA delay
eat1:   JSR fruit
        JMP step

; the worm's head moves into the cell at x, y
enter:  LDA dir
        STA (cell),Y
        STA last
        CMP #DOWN       ; join the head to where it came from
        BNE enter1
        LDA #1
        STA joins
enter1: LDA dir
        CMP #UP
        BNE enter2
        LDA #2
        STA joins
enter2: LDA #1
        JMP draw

over:   LDA #1
        STA dead
        LDA #150        ; three falling ones
        LDX #60
        JSR beep
        LDA #200
        LDX #50
        JSR beep
        LDA #255
        LDX #80
        JSR beep
        LDA #15
        STA col
        LDA #88
        STA line
        LDX #msg_over-messages
        JSR text
        LDA #15
        STA col
        LDA #104
        STA line
        LDX #msg_again-messages
        JSR text

; Space, let go first in case it was already down, starts a new game.
again:  JSR spacebar
        BNE again
again1: JSR spacebar
        BEQ again1
        JMP start

spacebar:
        LDA #4          ; the row with Space
        STA KEYROWS
        LDA KEYCOLS
        AND #1
        RTS

; --- setting up -------------------------------------------------------------

init:   LDA COLOUR
        LDA #0          ; clear the screen
        STA ptr
        TAY
        LDA #SCREEN
        STA ptr+1
        LDX #32
clear:  LDA #0
clear1: STA (ptr),Y
        INY
        BNE clear1
        INC ptr+1
        DEX
        BNE clear

        STA want
        STA dead
        STA last
        STA joins
        STA score
        STA score+1
        LDA #GROWTH
        STA grow
        LDA #SLOWEST
        STA delay

        LDA #0          ; walls round the edge, nothing inside
        STA y
rows:   LDA #0
        STA x
cols:   LDA y
        CMP #TOPWALL
        BCC bare        ; the score's row
        BEQ wall
        CMP #ROWS-1
        BEQ wall
        LDA x
        BEQ wall
        CMP #COLS-1
        BEQ wall
bare:   JSR locate
        LDA #EMPTY
        STA (cell),Y
        JMP next
wall:   JSR locate
        LDA #WALL
        STA (cell),Y
        LDA #3
        JSR draw
next:   INC x
        LDA x
        CMP #COLS
        BNE cols
        INC y
        LDA y
        CMP #ROWS
        BNE rows

        LDA #COLS/2
        STA headx
        STA tailx
        LDA #ROWS/2
        STA heady
        STA taily
        STA y
        LDA headx
        STA x
        JSR locate
        LDA #UP
        STA (cell),Y
        LDA #1
        JSR draw
        JMP status

; a fruit on a free cell: the first from a random place on
fruit:  JSR random
        AND #63
        CMP #COLS
        BCS fruit
        STA x
fruit1: JSR random
        AND #31
        CMP #ROWS
        BCS fruit1
        STA y
        LDA #<COLS*ROWS
        STA tries
        LDA #>COLS*ROWS
        STA tries+1
seek:   JSR locate
        LDA (cell),Y
        BNE taken
        LDA y
        BEQ taken       ; not on the score
        LDA #FRUIT
        STA (cell),Y
        LDA x
        STA fruitx
        LDA y
        STA fruity
        LDA #4
        JMP draw
taken:  INC x
        LDA x
        CMP #COLS
        BNE more
        LDA #0
        STA x
        INC y
        LDA y
        CMP #ROWS
        BNE more
        LDA #0
        STA y
more:   LDA tries
        BNE more1
        DEC tries+1
more1:  DEC tries
        LDA tries
        ORA tries+1
        BNE seek
        RTS             ; the worm fills the board

; a 16 bit shift register; A = its low byte
random: LSR seed+1
        ROR seed
        BCC random1
        LDA seed+1
        EOR #$B4
        STA seed+1
random1: LDA seed
        ORA seed+1
        BNE random2
        INC seed        ; it would stay 0 for ever
random2: LDA seed
        RTS

; --- sound ------------------------------------------------------------------

; X flips of the speaker, A setting the time between them: higher is lower
beep:   STA pitch
beep1:  LDA SPEAKER
        LDY pitch
beep2:  DEY
        BNE beep2
        DEX
        BNE beep1
        RTS

; --- time and keys ----------------------------------------------------------

; the time between two steps, watching the keys all along
wait:   LDA delay
        STA count
wait1:  JSR keys
        LDY #0
wait2:  DEY
        BNE wait2
        DEC count
        BNE wait1
        RTS

; "want" becomes the direction of a key held down, unless that is straight back
keys:   LDX #7
keys1:  LDA keyrow,X
        STA KEYROWS
        LDA KEYCOLS
        AND keybit,X
        BEQ keys2
        LDA keydir,X
        SEC
        SBC #1
        EOR #2          ; the opposite direction
        CLC
        ADC #1
        CMP dir
        BEQ keys2
        LDA keydir,X
        STA want
keys2:  DEX
        BPL keys1
        RTS

; --- the board --------------------------------------------------------------

; cell + Y = the grid address of x, y
locate: LDA y
        LSR
        LSR
        CLC
        ADC #>GRID
        STA cell+1
        LDA y
        AND #3
        ASL
        ASL
        ASL
        ASL
        ASL
        ASL
        STA cell
        LDY x
        RTS

; moves x, y one cell in direction A
advance:
        CMP #UP
        BNE adv1
        DEC y
        RTS
adv1:   CMP #RIGHT
        BNE adv2
        INC x
        RTS
adv2:   CMP #DOWN
        BNE adv3
        INC y
        RTS
adv3:   DEC x
        RTS

; draws shape A in the cell at x, y. A shape leaves the top and bottom line of
; its cell blank; "joins" asks for either to be filled, to meet a neighbour.
draw:   ASL             ; 16 bytes a shape: 8 for even columns, 8 for odd
        ASL
        ASL
        ASL
        STA shape
        LDA x
        AND #1
        ASL
        ASL
        ASL
        ORA shape
        TAX
        LDA y           ; the cell's first line is at $2000
        LSR             ; + (y&7)*$80 + y/8*40
        LSR
        LSR
        TAY
        LDA third,Y
        STA ptr
        LDA y
        AND #7
        LSR             ; half of it goes in the high byte
        ORA #SCREEN
        STA ptr+1
        BCC draw1
        LDA ptr
        ORA #$80
        STA ptr
draw1:  LDA #8
        STA lines
        LDY x
draw2:  LDA lines
        CMP #8          ; the top line
        BNE draw3
        LDA joins
        AND #1
        BEQ plain
        LDA shapes+1,X
        JMP put
draw3:  CMP #1          ; the bottom line
        BNE plain
        LDA joins
        AND #2
        BEQ plain
        LDA shapes-1,X
        JMP put
plain:  LDA shapes,X
put:    STA (ptr),Y
        INX
        LDA ptr+1       ; the next line is $400 on
        CLC
        ADC #4
        STA ptr+1
        DEC lines
        BNE draw2
        LDA #0
        STA joins
        RTS

; --- text -------------------------------------------------------------------

status: LDA #0
        STA line
        LDA #2
        STA col
        LDX #msg_score-messages
        JSR text
        LDA score+1
        JSR hex
        LDA score
        JMP hex

; the two digits of a BCD byte
hex:    PHA
        LSR
        LSR
        LSR
        LSR
        ORA #'0'
        JSR char
        PLA
        AND #15
        ORA #'0'
        JMP char

; the text at messages+X, up to its 0, at byte column col and line "line"
text:   LDA messages,X
        BEQ text1
        STX letter
        JSR char
        LDX letter
        INX
        BNE text
text1:  RTS

; one character, A = its ASCII code; moves col on. "line" is a multiple of 8.
char:   AND #$3F        ; the font's order
        STA src
        LDA #0
        STA src+1
        ASL src
        ROL src+1
        ASL src
        ROL src+1
        ASL src
        ROL src+1
        LDA src+1
        CLC
        ADC #>FONT
        STA src+1
        LDA line
        LSR
        LSR
        LSR
        PHA
        LSR
        LSR
        LSR
        TAY
        LDA third,Y
        STA ptr
        PLA
        AND #7
        LSR
        ORA #SCREEN
        STA ptr+1
        BCC char1
        LDA ptr
        ORA #$80
        STA ptr
char1:  LDA ptr         ; so that Y can count the font's lines
        CLC
        ADC col
        STA ptr
        LDY #0
char2:  LDA (src),Y     ; a lone dot would take a colour, so each
        STA glyph       ; one is doubled and the text stays white
        ASL
        ORA glyph
        AND #$7F
        LDX #0
        STA (ptr,X)
        LDA ptr+1
        CLC
        ADC #4
        STA ptr+1
        INY
        CPY #8
        BNE char2
        INC col
        RTS

; --- data -------------------------------------------------------------------

; for each direction, the arrow and the letter: a row to select and its bit
keyrow: .byte 64, 4, 16, 2, 32, 2, 8, 2
keybit: .byte 1, 16, 1, 8, 1, 16, 1, 32
keydir: .byte UP, UP, RIGHT, RIGHT, DOWN, DOWN, LEFT, LEFT

third:  .byte $00, $28, $50

; Colour is a dot in every other place, at odd or even positions of the screen,
; so each shape differs between even and odd columns. Bit 7 picks the colours.
shapes: .byte 0, 0, 0, 0, 0, 0, 0, 0            ; nothing
        .byte 0, 0, 0, 0, 0, 0, 0, 0
        .byte 0, $3E, $7F, $7F, $7F, $7F, $3E, 0  ; head: white
        .byte 0, $3E, $7F, $7F, $7F, $7F, $3E, 0
        .byte 0, $2A, $2A, $2A, $2A, $2A, $2A, 0  ; body: green
        .byte 0, $55, $55, $55, $55, $55, $55, 0
        .byte $D5, $D5, $D5, $D5, $D5, $D5, $D5, $D5  ; wall: blue
        .byte $AA, $AA, $AA, $AA, $AA, $AA, $AA, $AA
        .byte 0, $88, $AA, $AA, $AA, $AA, $88, 0      ; fruit: orange
        .byte 0, $94, $D5, $D5, $D5, $D5, $94, 0

messages:
msg_score: .byte 'S','C','O','R','E',' ',0
msg_over:  .byte 'G','A','M','E',' ','O','V','E','R',0
msg_again: .byte 'P','R','E','S','S',' ','S','P','A','C','E',0

; --- variables --------------------------------------------------------------

seed:   .byte $5A, $C3
pitch:  .res 1
want:   .res 1
dir:    .res 1
dead:   .res 1
last:   .res 1          ; the direction of the step before
joins:  .res 1
grow:   .res 1
delay:  .res 1
count:  .res 1
score:  .res 2
headx:  .res 1
heady:  .res 1
tailx:  .res 1
taily:  .res 1
fruitx: .res 1
fruity: .res 1
x:      .res 1
y:      .res 1
tries:  .res 2
shape:  .res 1
lines:  .res 1
col:    .res 1
line:   .res 1
letter: .res 1
glyph:  .res 1

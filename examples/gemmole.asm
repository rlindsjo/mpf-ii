; Gem Mole for the MPF-II. Dig through five caves, gather gems, and get out by
; the exit that opens when you have enough. Rocks and gems fall when nothing
; holds them and roll off each other: do not be underneath. Beetles and moths
; blow up when crushed, and a moth leaves gems behind.
;
;   W A S D or the arrows   move
;   Space with a direction  dig or take without moving there
;   R                       give up a life, when you are shut in
;
;   ./gradlew -q mktape --args="games.tape MOLE examples/gemmole.asm"
;
; The cave is 40 by 22 cells and the screen shows 20 by 11 of them, moving a
; whole cell at a time to follow the mole. "shown" remembers the tile in each
; place on the screen, so only the places that change are drawn.

        .org $4000

KEYROWS = $C000         ; write: which keyboard rows to read
KEYCOLS = $C010         ; read: the keys down in those rows
SPEAKER = $C030         ; touch: flip the speaker
COLOUR  = $C050         ; touch: show the screen in colour
FONT    = $F200         ; in the ROM, 8 bytes a character, starting at @
SCREEN  = $20           ; high byte of the screen at $2000

MAP     = $5000         ; the cave, 40 bytes a row
LINELO  = $5400         ; where each screen line begins
LINEHI  = $5500
SHOWN   = $5600         ; the tile drawn in each place of the view

WIDE    = 40
HIGH    = 22
VIEWW   = 20
VIEWH   = 11
CAVES   = 5
DELAY   = 35            ; raise to slow the game down
TICKS   = 7             ; in a second of cave time
HEAVY   = 40            ; in 256: the chance that a push moves a rock

; what a cell holds; bit 7 marks one already moved in this tick
EMPTY   = 0
DIRT    = 1
WALL    = 2
STEEL   = 3
ROCK    = 4
ROCKF   = 5             ; falling
GEM     = 6
GEMF    = 7             ; falling
HIDDEN  = 8             ; the exit, looking like steel
EXIT    = 9
MOLE    = 10
BOOM    = 11            ; 11 to 13: a blast that leaves nothing
BOOMG   = 14            ; 14 to 16: a blast that leaves gems
BEETLE  = 20            ; 20 to 23: facing up, right, down, left
MOTH    = 24            ; 24 to 27

; tiles
TSTEEL  = 3

; offsets from "ptr", which points up and left of the cell in hand
UPL     = 0
UP      = 1
LEFT    = 40
SELF    = 41
RIGHT   = 42
DOWNL   = 80
DOWN    = 81
DOWNR   = 82

ptr     = $06           ; a cell of the map, or a screen address
src     = $08           ; a glyph or cave data
cell    = $EB           ; a cell of the map while drawing

start:  JSR tables
title:  JSR clear
        LDA #16
        STA col
        LDA #48
        STA line
        LDX #msg_title-messages
        JSR text
        LDA #7
        STA col
        LDA #80
        STA line
        LDX #msg_move-messages
        JSR text
        LDA #7
        STA col
        LDA #96
        STA line
        LDX #msg_dig-messages
        JSR text
        LDA #14
        STA col
        LDA #128
        STA line
        LDX #msg_again-messages
        JSR text
        JSR waitfire

newgame:
        LDA #3
        STA lives
        LDA #0
        STA score
        STA score+1
        STA cave

newcave:
        JSR clear
        JSR build
        JSR status
        JSR draw
        JSR pause

; one tick: everything in the cave moves once, then the screen catches up
tick:   LDA #0
        STA noise
        JSR scan
        JSR camera
        JSR clockon
        JSR draw
        LDA changed
        BEQ tk1
        JSR status
tk1:    JSR sound
        JSR wait
        LDA won
        BNE cavedone
        LDA dying       ; a moment to see what happened
        BEQ tk2
        DEC dying
        BEQ died
        JMP tick
tk2:    LDY #0          ; is the mole still where it was?
        LDA molepos
        STA ptr
        LDA molepos+1
        STA ptr+1
        LDA (ptr),Y
        AND #$7F
        CMP #MOLE
        BNE tk3
        JSR givingup
        BNE tk4
        JMP tick
tk4:    JSR killmole
tk3:    LDA #14
        STA dying
        JMP tick

died:   DEC lives
        BEQ lost
        JMP newcave
lost:   LDX #msg_over-messages
        JMP ending

cavedone:
        LDA time        ; a point for each second left
        SED
        CLC
        ADC score
        STA score
        LDA time+1
        ADC score+1
        STA score+1
        CLD
        JSR status
        JSR fanfare
        INC cave
        LDA cave
        CMP #CAVES
        BEQ allwon
        JMP newcave
allwon: LDX #msg_won-messages

ending: STX which
        LDA #15
        STA col
        LDA #88
        STA line
        JSR text
        LDA #14
        STA col
        LDA #104
        STA line
        LDX #msg_again-messages
        JSR text
        JSR waitfire
        JMP newgame

; Space, let go first in case it was already down
waitfire:
        JSR firekey
        BNE waitfire
wf1:    JSR firekey
        BEQ wf1
        RTS

firekey:
        LDA #4
        STA KEYROWS
        LDA KEYCOLS
        AND #1
        RTS

givingup:
        LDA #4          ; the row with R
        STA KEYROWS
        LDA KEYCOLS
        AND #4
        RTS

; --- the screen -------------------------------------------------------------

; blank, with nothing remembered as drawn
clear:  LDA COLOUR
        LDA #0
        STA ptr
        TAY
        LDA #SCREEN
        STA ptr+1
        LDX #32
clr1:   LDA #0
clr2:   STA (ptr),Y
        INY
        BNE clr2
        INC ptr+1
        DEX
        BNE clr1
        LDX #VIEWW*VIEWH
        LDA #$FF
clr3:   STA SHOWN-1,X
        DEX
        BNE clr3
        RTS

; the line addresses
tables: LDX #0
tb1:    STX line
        LDA line
        AND #$C0        ; line/64 as $00, $40 or $80
        LSR
        STA ptr         ; $00, $20, $40
        LSR
        LSR             ; $00, $08, $10
        ORA ptr         ; $00, $28, $50
        STA ptr
        LDA line
        AND #7
        ASL
        ASL
        ORA #SCREEN
        STA ptr+1
        LDA line
        AND #$38        ; (line/8 & 7) * 8
        LSR
        LSR
        LSR
        LSR             ; half of it goes in the high byte
        BCC tb2
        PHA
        LDA ptr
        ORA #$80
        STA ptr
        PLA
tb2:    ORA ptr+1
        STA LINEHI,X
        LDA ptr
        STA LINELO,X
        INX
        CPX #192
        BNE tb1
        RTS

; draws the places of the view whose tile has changed
draw:   LDA #0
        STA vrow
        STA place
        LDA #16
        STA line
        LDA viewy
        STA y
        LDA viewx
        STA x
        JSR locate      ; cell = the top left of the view
dr1:    JSR aim         ; the drawing code at this row of the screen
        LDA #0
        STA vcol
dr2:    LDY vcol
        LDA (cell),Y
        AND #$7F
        TAX
        LDA anim
        AND #2
        BEQ dr3
        LDA tileb,X
        JMP dr4
dr3:    LDA tilea,X
dr4:    LDX place
        CMP SHOWN,X
        BEQ dr5
        STA SHOWN,X
        ASL
        ASL
        ASL
        ASL
        TAX
        LDA vcol
        ASL
        TAY
        JSR tile
dr5:    INC place
        INC vcol
        LDA vcol
        CMP #VIEWW
        BNE dr2
        LDA cell
        CLC
        ADC #WIDE
        STA cell
        BCC dr6
        INC cell+1
dr6:    LDA line
        CLC
        ADC #16
        STA line
        INC vrow
        LDA vrow
        CMP #VIEWH
        BNE dr1
        RTS

; puts the addresses of the 16 screen lines from "line" into the stores of "tile"
aim:    LDX line
        LDY #0
am1:    STY half
        LDA #0
        STA count
am2:    LDA storelo,Y
        STA src
        LDA storehi,Y
        STA src+1
        STY tmp
        LDA LINELO,X
        LDY #1
        STA (src),Y
        LDA LINEHI,X
        CLC
        ADC count
        INY
        STA (src),Y
        LDY tmp         ; the same line again for the right hand byte
        LDA stor2lo,Y
        STA src
        LDA stor2hi,Y
        STA src+1
        LDA LINELO,X
        LDY #1
        STA (src),Y
        LDA LINEHI,X
        CLC
        ADC count
        INY
        STA (src),Y
        LDY tmp
        INY
        LDA count
        CLC
        ADC #4          ; the next line down is 1K on
        STA count
        CMP #32
        BNE am2
        TXA
        CLC
        ADC #8
        TAX
        CPY #16
        BNE am1
        RTS

; the tile at tiles+X, 2 bytes by 16 lines, at byte column Y of the row aimed at
tile:
        LDA tiles+0,X
put0:  STA $2000,Y
put1:  STA $2000,Y
        INY
        LDA tiles+1,X
pux0:  STA $2000,Y
pux1:  STA $2000,Y
        DEY
        LDA tiles+2,X
put2:  STA $2000,Y
put3:  STA $2000,Y
        INY
        LDA tiles+3,X
pux2:  STA $2000,Y
pux3:  STA $2000,Y
        DEY
        LDA tiles+4,X
put4:  STA $2000,Y
put5:  STA $2000,Y
        INY
        LDA tiles+5,X
pux4:  STA $2000,Y
pux5:  STA $2000,Y
        DEY
        LDA tiles+6,X
put6:  STA $2000,Y
put7:  STA $2000,Y
        INY
        LDA tiles+7,X
pux6:  STA $2000,Y
pux7:  STA $2000,Y
        DEY
        LDA tiles+8,X
put8:  STA $2000,Y
put9:  STA $2000,Y
        INY
        LDA tiles+9,X
pux8:  STA $2000,Y
pux9:  STA $2000,Y
        DEY
        LDA tiles+10,X
put10:  STA $2000,Y
put11:  STA $2000,Y
        INY
        LDA tiles+11,X
pux10:  STA $2000,Y
pux11:  STA $2000,Y
        DEY
        LDA tiles+12,X
put12:  STA $2000,Y
put13:  STA $2000,Y
        INY
        LDA tiles+13,X
pux12:  STA $2000,Y
pux13:  STA $2000,Y
        DEY
        LDA tiles+14,X
put14:  STA $2000,Y
put15:  STA $2000,Y
        INY
        LDA tiles+15,X
pux14:  STA $2000,Y
pux15:  STA $2000,Y
        DEY
        RTS

; follows the mole, a cell each tick, keeping it away from the edges
camera: LDA molex
        SEC
        SBC viewx
        BCC cm1
        CMP #6
        BCS cm2
cm1:    LDA viewx
        BEQ cm3
        DEC viewx
        JMP cm3
cm2:    CMP #14
        BCC cm3
        LDA viewx
        CMP #WIDE-VIEWW
        BCS cm3
        INC viewx
cm3:    LDA moley
        SEC
        SBC viewy
        BCC cm4
        CMP #3
        BCS cm5
cm4:    LDA viewy
        BEQ cm6
        DEC viewy
        RTS
cm5:    CMP #8
        BCC cm6
        LDA viewy
        CMP #HIGH-VIEWH
        BCS cm6
        INC viewy
cm6:    RTS

; cell = the map address of x, y
locate: LDA #<MAP
        STA cell
        LDA #>MAP
        STA cell+1
        LDX y
        BEQ lc2
lc1:    LDA cell
        CLC
        ADC #WIDE
        STA cell
        BCC lc3
        INC cell+1
lc3:    DEX
        BNE lc1
lc2:    LDA cell
        CLC
        ADC x
        STA cell
        BCC lc4
        INC cell+1
lc4:    RTS

; --- the cave ---------------------------------------------------------------

; Everything moves once, from the top left. What moves right or down is marked,
; so that it is not moved again when the scan gets there.
scan:   INC anim
        LDA #1
        STA y
        LDA #<MAP       ; up and left of cell 1, 1
        STA ptr
        LDA #>MAP
        STA ptr+1
sc1:    LDA #1
        STA x
sc2:    LDY #SELF
        LDA (ptr),Y
        BEQ sc4
        BPL sc3
        AND #$7F
        STA (ptr),Y
        JMP sc4
sc3:    CMP #DIRT
        BEQ sc4
        CMP #WALL
        BEQ sc4
        CMP #STEEL
        BEQ sc4
        JSR act
sc4:    INC ptr
        BNE sc5
        INC ptr+1
sc5:    INC x
        LDA x
        CMP #WIDE-1
        BNE sc2
        LDA ptr         ; over the border to the next row
        CLC
        ADC #2
        STA ptr
        BCC sc6
        INC ptr+1
sc6:    INC y
        LDA y
        CMP #HIGH-1
        BNE sc1
        RTS

act:    STA kind
        CMP #HIDDEN
        BCC falls       ; 4 to 7
        BEQ hidden
        CMP #MOLE
        BCC acted       ; the open exit
        BNE ac1
        JMP mole
ac1:    CMP #BEETLE
        BCS ac2
        JMP blast
ac2:    JMP creature

hidden: LDA open
        BEQ acted
        LDA #EXIT
        STA (ptr),Y
        LDA #3
        STA noise
acted:  RTS

; rocks and gems
falls:  AND #$FE        ; ROCK or GEM
        STA base
        LDY #DOWN
        LDA (ptr),Y
        AND #$7F
        BNE fa2
        LDA base        ; nothing underneath: down one, falling
        ORA #$81
        STA (ptr),Y
        LDY #SELF
        LDA #EMPTY
        STA (ptr),Y
        RTS
fa2:    TAX
        LDA kind
        AND #1
        BEQ fa3         ; at rest, it harms nothing
        CPX #MOLE
        BEQ crush
        CPX #BEETLE
        BCS crush
        LDA base        ; it lands
        CMP #GEM
        BEQ fa3a
        LDA #2
        STA noise
fa3a:   LDY #SELF
        LDA base
        STA (ptr),Y
fa3:    CPX #WALL       ; do things roll off what is below?
        BEQ fa4
        CPX #ROCK
        BEQ fa4
        CPX #GEM
        BEQ fa4
        RTS
fa4:    LDY #LEFT
        LDA (ptr),Y
        AND #$7F
        BNE fa5
        LDY #DOWNL
        LDA (ptr),Y
        AND #$7F
        BNE fa5
        LDY #LEFT
        LDA base
        ORA #1
        STA (ptr),Y
        JMP fa6
fa5:    LDY #RIGHT
        LDA (ptr),Y
        AND #$7F
        BNE fa7
        LDY #DOWNR
        LDA (ptr),Y
        AND #$7F
        BNE fa7
        LDY #RIGHT
        LDA base
        ORA #$81
        STA (ptr),Y
fa6:    LDY #SELF
        LDA #EMPTY
        STA (ptr),Y
fa7:    RTS

crush:  LDY #SELF       ; the thing that fell goes up with it
        LDA #EMPTY
        STA (ptr),Y
        CPX #MOTH
        LDA #BOOM
        BCC cr1
        LDA #BOOMG
cr1:    LDX #DOWN
        JMP explode

; A = BOOM or BOOMG; fills the 3 by 3 cells around offset X, steel excepted
explode:
        STA base
        TXA
        SEC
        SBC #SELF       ; 0 about this cell, 40 about the one below
        STA spread
        LDX #8
ex1:    LDA around,X
        CLC
        ADC spread
        TAY
        LDA (ptr),Y
        AND #$7F
        CMP #STEEL
        BEQ ex3
        CMP #HIDDEN
        BEQ ex3
        CMP #EXIT
        BEQ ex3
        LDA base
        CPY #SELF+1     ; ahead of the scan?
        BCC ex2
        ORA #$80
ex2:    STA (ptr),Y
ex3:    DEX
        BPL ex1
        LDA #4
        STA noise
        RTS

blast:  CMP #BOOM+2
        BEQ bl1
        CMP #BOOMG+2
        BEQ bl2
        CLC
        ADC #1
        STA (ptr),Y
        RTS
bl1:    LDA #EMPTY
        STA (ptr),Y
        RTS
bl2:    LDA #GEM
        STA (ptr),Y
        RTS

; Beetles keep to the wall on their left, moths to the one on their right.
; Either blows up if the mole is beside it.
creature:
        LDX #3
cr2:    LDY beside,X
        LDA (ptr),Y
        AND #$7F
        CMP #MOLE
        BEQ cr6
        DEX
        BPL cr2
        LDA kind
        AND #3
        STA facing
        LDA kind
        AND #$FC
        STA base
        CMP #MOTH
        BEQ cr3
        LDA #3          ; the side it keeps to: left, or for a moth right
        BNE cr4
cr3:    LDA #1
cr4:    STA turn
        CLC
        ADC facing
        AND #3
        JSR try         ; turn that way
        BEQ cr5
        LDA facing
        JSR try         ; or go on
        BEQ cr5
        LDA turn        ; or turn the other way, where it is
        EOR #2
        CLC
        ADC facing
        AND #3
        ORA base
        LDY #SELF
        STA (ptr),Y
cr5:    RTS
cr6:    LDA kind
        CMP #MOTH
        LDA #BOOM
        BCC cr7
        LDA #BOOMG
cr7:    LDX #SELF
        JMP explode

; moves the creature towards A if that is empty; Z set if it went
try:    TAX
        LDY beside,X
        LDA (ptr),Y
        AND #$7F
        BNE cr5
        TXA
        ORA base
        CPY #SELF+1
        BCC try1
        ORA #$80
try1:   STA (ptr),Y
        LDY #SELF
        LDA #EMPTY
        STA (ptr),Y
        RTS

mole:   LDA dying
        BNE mo9
        JSR keys
        LDX want
        BEQ mo9
        DEX             ; 0 up, 1 right, 2 down, 3 left
        STX facing
        LDY beside,X
        STY target
        LDA (ptr),Y
        AND #$7F
        BEQ go
        CMP #DIRT
        BEQ dig
        CMP #GEM
        BEQ take
        CMP #EXIT
        BEQ leave
        CMP #ROCK
        BEQ push
mo9:    RTS
dig:    LDA #1
        STA noise
        BNE go
take:   JSR gather
        JMP go
leave:  LDA #1
        STA won
        BNE go
push:   LDA facing
        AND #1          ; only sideways
        BEQ mo9
        LDA target      ; the cell beyond: one further left or right
        CMP #SELF
        BCC pu1
        LDY #RIGHT+1
        BNE pu2
pu1:    LDY #LEFT-1
pu2:    LDA (ptr),Y
        AND #$7F
        BNE mo9
        STY spread
        JSR random
        CMP #HEAVY
        BCS mo9
        LDY spread
        LDA #ROCK
        CPY #SELF+1
        BCC pu3
        ORA #$80
pu3:    STA (ptr),Y
        LDA #2
        STA noise
go:     LDY target
        LDA fire
        BEQ walk
        LDA #EMPTY      ; reach over, and stay
        STA (ptr),Y
        RTS
walk:   LDA #MOLE
        CPY #SELF+1
        BCC wk1
        ORA #$80
wk1:    STA (ptr),Y
        LDA ptr         ; where the mole now is
        CLC
        ADC target
        STA molepos
        LDA ptr+1
        ADC #0
        STA molepos+1
        LDY #SELF
        LDA #EMPTY
        STA (ptr),Y
        LDX facing
        LDA molex
        CLC
        ADC stepx,X
        STA molex
        LDA moley
        CLC
        ADC stepy,X
        STA moley
        RTS

gather: LDA #3
        STA noise
        STA changed
        SED
        LDA score
        CLC
        ADC #$10
        STA score
        LDA score+1
        ADC #0
        STA score+1
        LDA got
        CLC
        ADC #1
        STA got
        CLD
        CMP need
        BCC ga1
        LDA #1
        STA open
ga1:    RTS

; the mole blows up where it is
killmole:
        LDA molepos     ; ptr is up and left of it
        SEC
        SBC #SELF
        STA ptr
        LDA molepos+1
        SBC #0
        STA ptr+1
        LDX #SELF
        LDA #BOOM
        JMP explode

; counts the cave's time down
clockon:
        DEC beats
        BNE ck2
        LDA #TICKS
        STA beats
        LDA time
        ORA time+1
        BEQ ck1
        SED
        LDA time
        SEC
        SBC #1
        STA time
        LDA time+1
        SBC #0
        STA time+1
        CLD
        LDA #1
        STA changed
        RTS
ck1:    LDA dying
        ORA won
        BNE ck2
        JSR killmole
        LDA #14
        STA dying
ck2:    RTS

; --- keys -------------------------------------------------------------------

; "want" becomes the direction held down (1 up, 2 right, 3 down, 4 left), and
; keeps a tap until the next tick has used it; "fire" likewise for Space
keys:   LDX #7
ky1:    LDA keyrow,X
        STA KEYROWS
        LDA KEYCOLS
        AND keybit,X
        BEQ ky2
        LDA keydir,X
        STA want
        STX held
        JSR firekey
        STA fire
ky2:    DEX
        BPL ky1
        RTS

wait:   LDA #0          ; taps seen from here on count
        STA want
        STA fire
        LDA #DELAY
        STA count
wt1:    JSR keys
        LDY #0
wt2:    DEY
        BNE wt2
        DEC count
        BNE wt1
        RTS

pause:  LDA #6          ; a moment to look round
        STA tmp
pa1:    LDA tmp
        PHA
        JSR wait
        PLA
        STA tmp
        DEC tmp
        BNE pa1
        LDA #0
        STA want
        STA fire
        RTS

; --- building a cave --------------------------------------------------------

; A cave is: gems needed and seconds, both in decimal digits; a seed; the
; chances in 256 of a rock and of a gem in each cell; where the mole starts and
; where the exit is; then rectangles of (what, x, y, wide, high), ended by $FF.
build:  LDA cave
        ASL
        TAX
        LDA caves,X
        STA src
        LDA caves+1,X
        STA src+1
        LDY #0
        LDA (src),Y
        STA need
        INY
        LDA (src),Y
        STA time
        INY
        LDA (src),Y
        STA time+1
        INY
        LDA (src),Y
        STA seed
        INY
        LDA (src),Y
        STA seed+1
        INY
        LDA (src),Y
        STA rocks
        CLC
        INY
        ADC (src),Y
        STA gems
        INY
        LDA (src),Y
        STA molex
        INY
        LDA (src),Y
        STA moley
        INY
        LDA (src),Y
        STA exitx
        INY
        LDA (src),Y
        STA exity
        LDA src
        CLC
        ADC #11
        STA src
        BCC bd1
        INC src+1

bd1:    LDA #0          ; dirt, rocks and gems by chance, inside a border
        STA y
        LDA #<MAP
        STA ptr
        LDA #>MAP
        STA ptr+1
bd2:    LDY #0
bd3:    STY x
        LDA y
        BEQ bd5
        CMP #HIGH-1
        BEQ bd5
        CPY #0
        BEQ bd5
        CPY #WIDE-1
        BEQ bd5
        JSR random
        LDY x
        CMP rocks
        BCS bd4
        LDA #ROCK
        BNE bd6
bd4:    CMP gems
        LDA #GEM
        BCC bd6
        LDA #DIRT
        BNE bd6
bd5:    LDA #STEEL
bd6:    STA (ptr),Y
        INY
        CPY #WIDE
        BNE bd3
        LDA ptr
        CLC
        ADC #WIDE
        STA ptr
        BCC bd7
        INC ptr+1
bd7:    INC y
        LDA y
        CMP #HIGH
        BNE bd2

bd8:    LDY #0
        LDA (src),Y
        CMP #$FF
        BEQ bd12
        STA kind
        INY
        LDA (src),Y
        STA x
        INY
        LDA (src),Y
        STA y
        INY
        LDA (src),Y
        STA base        ; wide
        INY
        LDA (src),Y
        STA spread      ; high
        JSR locate
bd9:    LDY base
        DEY
        LDA kind
bd10:   STA (cell),Y
        DEY
        BPL bd10
        LDA cell
        CLC
        ADC #WIDE
        STA cell
        BCC bd11
        INC cell+1
bd11:   DEC spread
        BNE bd9
        LDA src
        CLC
        ADC #5
        STA src
        BCC bd8
        INC src+1
        JMP bd8

bd12:   LDA exitx
        STA x
        LDA exity
        STA y
        JSR locate
        LDY #0
        LDA #HIDDEN
        STA (cell),Y
        LDA molex
        STA x
        LDA moley
        STA y
        JSR locate
        LDY #0
        LDA #MOLE
        STA (cell),Y
        LDA cell
        STA molepos
        LDA cell+1
        STA molepos+1

        LDA #0
        STA got
        STA open
        STA won
        STA dying
        STA want
        STA fire
        STA anim
        LDA #TICKS
        STA beats
        ; the view starts with the mole in the middle, or as near as may be
        LDA molex
        SEC
        SBC #VIEWW/2
        BCS bd13
        LDA #0
bd13:   CMP #WIDE-VIEWW
        BCC bd14
        LDA #WIDE-VIEWW
bd14:   STA viewx
        LDA moley
        SEC
        SBC #VIEWH/2
        BCS bd15
        LDA #0
bd15:   CMP #HIGH-VIEWH
        BCC bd16
        LDA #HIGH-VIEWH
bd16:   STA viewy
        RTS

; a 16 bit shift register, stepped 8 times; A = its low byte
random: LDX #8
rn1:    LSR seed+1
        ROR seed
        BCC rn2
        LDA seed+1
        EOR #$B4
        STA seed+1
rn2:    DEX
        BNE rn1
        LDA seed
        RTS

; --- text and sound ---------------------------------------------------------

status: LDA #0
        STA changed
        STA line
        STA col
        LDX #msg_cave-messages
        JSR text
        LDA cave
        CLC
        ADC #'1'
        JSR char
        LDA #8
        STA col
        LDX #msg_gems-messages
        JSR text
        LDA got
        JSR hex
        LDA #'/'
        JSR char
        LDA need
        JSR hex
        LDA #20
        STA col
        LDX #msg_time-messages
        JSR text
        LDA time+1
        ORA #'0'
        JSR char
        LDA time
        JSR hex
        LDA #30
        STA col
        LDX #msg_lives-messages
        JSR text
        LDA lives
        ORA #'0'
        JSR char
        LDA #8
        STA line
        LDA #0
        STA col
        LDX #msg_score-messages
        JSR text
        LDA score+1
        JSR hex
        LDA score
        JMP hex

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
        BEQ tx1
        STX letter
        JSR char
        LDX letter
        INX
        BNE text
tx1:    RTS

; one character, A = its ASCII code; moves col on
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
        STA half
        LDY #0
ch1:    STY tmp
        LDX half
        LDA LINELO,X
        STA ptr
        LDA LINEHI,X
        STA ptr+1
        LDA (src),Y     ; a lone dot would take a colour, so each
        STA glyph       ; one is doubled and the text stays white
        ASL
        ORA glyph
        AND #$7F
        LDY col
        STA (ptr),Y
        INC half
        LDY tmp
        INY
        CPY #8
        BNE ch1
        INC col
        RTS

; X flips of the speaker, A setting the time between them: higher is lower
beep:   STA pitch
bp1:    LDA SPEAKER
        LDY pitch
bp2:    DEY
        BNE bp2
        DEX
        BNE bp1
        RTS

; the one noise of this tick: 1 digging, 2 a rock, 3 a gem, 4 a blast
sound:  LDA noise
        BEQ sn9
        CMP #2
        BEQ sn2
        CMP #3
        BEQ sn3
        CMP #4
        BEQ sn4
        LDA #40
        LDX #2
        JMP beep
sn2:    LDA #220
        LDX #8
        JMP beep
sn3:    LDA #50
        LDX #16
        JSR beep
        LDA #30
        LDX #24
        JMP beep
sn4:    LDA #8          ; a crackle
        STA tmp
sn5:    JSR random
        ORA #$40
        LDX #4
        JSR beep
        DEC tmp
        BNE sn5
sn9:    RTS

fanfare:
        LDA #120
        LDX #40
        JSR beep
        LDA #95
        LDX #50
        JSR beep
        LDA #75
        LDX #60
        JSR beep
        LDA #60
        LDX #120
        JSR beep
        JMP pause

; --- data -------------------------------------------------------------------

; for each direction, the arrow and the letter: a row to select and its bit
keyrow: .byte 64, 4, 16, 2, 32, 2, 8, 2
keybit: .byte 1, 16, 1, 8, 1, 16, 1, 32
keydir: .byte 1, 1, 2, 2, 3, 3, 4, 4

beside: .byte UP, RIGHT, DOWN, LEFT
around: .byte UPL, UP, 2, LEFT, SELF, RIGHT, DOWNL, DOWN, DOWNR
stepx:  .byte 0, 1, 0, $FF
stepy:  .byte $FF, 0, 1, 0

; the tile for each thing, and the one for every other couple of ticks
tilea:  .byte 0, 1, 2, TSTEEL, 4, 4, 5, 5, TSTEEL, 7, 8, 9, 9, 0, 9, 9, 5
        .byte 0, 0, 0, 10, 10, 10, 10, 12, 12, 12, 12
tileb:  .byte 0, 1, 2, TSTEEL, 4, 4, 6, 6, TSTEEL, TSTEEL, 8, 9, 9, 0, 9, 9, 5
        .byte 0, 0, 0, 11, 11, 11, 11, 13, 13, 13, 13

; the STA instructions of "tile" for the 16 lines, left and right byte
storelo: .byte <put0, <put1, <put2, <put3, <put4, <put5, <put6, <put7
         .byte <put8, <put9, <put10, <put11, <put12, <put13, <put14, <put15
storehi: .byte >put0, >put1, >put2, >put3, >put4, >put5, >put6, >put7
         .byte >put8, >put9, >put10, >put11, >put12, >put13, >put14, >put15
stor2lo: .byte <pux0, <pux1, <pux2, <pux3, <pux4, <pux5, <pux6, <pux7
         .byte <pux8, <pux9, <pux10, <pux11, <pux12, <pux13, <pux14, <pux15
stor2hi: .byte >pux0, >pux1, >pux2, >pux3, >pux4, >pux5, >pux6, >pux7
         .byte >pux8, >pux9, >pux10, >pux11, >pux12, >pux13, >pux14, >pux15

messages:
msg_title: .byte 'G','E','M',' ','M','O','L','E',0
msg_move:  .byte 'W',' ','A',' ','S',' ','D',' ','O','R',' ','A','R','R','O','W','S',' ',' ','M','O','V','E',0
msg_dig:   .byte 'S','P','A','C','E',' ','D','I','G','S',' ',' ','R',' ','G','I','V','E','S',' ','U','P',0
msg_again: .byte 'P','R','E','S','S',' ','S','P','A','C','E',0
msg_cave:  .byte 'C','A','V','E',' ',0
msg_gems:  .byte 'G','E','M','S',' ',0
msg_time:  .byte 'T','I','M','E',' ',0
msg_lives: .byte 'L','I','V','E','S',' ',0
msg_score: .byte 'S','C','O','R','E',' ',0
msg_over:  .byte 'G','A','M','E',' ','O','V','E','R',0
msg_won:   .byte 'Y','O','U',' ','W','I','N',0

caves:  .word cave1, cave2, cave3, cave4, cave5

; 1: open digging
cave1:  .byte $10, $50, $01, $1D, $7A, 28, 22
        .byte 3, 3, 36, 18
        .byte DIRT, 2, 2, 4, 3
        .byte WALL, 10, 7, 14, 1
        .byte WALL, 18, 14, 16, 1
        .byte $FF

; 2: shelves, with their gaps at either end in turn
cave2:  .byte $14, $50, $01, $C7, $2F, 40, 24
        .byte 2, 2, 37, 19
        .byte DIRT, 1, 1, 4, 3
        .byte WALL, 1, 6, 32, 1
        .byte WALL, 8, 11, 31, 1
        .byte WALL, 1, 16, 32, 1
        .byte $FF

; 3: beetles, each in a room of its own
cave3:  .byte $12, $50, $01, $5B, $91, 22, 24
        .byte 2, 2, 37, 2
        .byte DIRT, 1, 1, 4, 3
        .byte EMPTY, 8, 4, 7, 4
        .byte BEETLE+1, 8, 4, 1, 1
        .byte EMPTY, 22, 8, 7, 4
        .byte BEETLE+1, 22, 8, 1, 1
        .byte EMPTY, 10, 15, 9, 4
        .byte BEETLE+1, 10, 15, 1, 1
        .byte $FF

; 4: moths below rocks: the gems are in the moths
cave4:  .byte $24, $80, $01, $33, $4E, 16, 6
        .byte 2, 2, 37, 19
        .byte DIRT, 1, 1, 4, 3
        .byte EMPTY, 6, 8, 6, 3
        .byte MOTH+3, 9, 10, 1, 1
        .byte DIRT, 6, 7, 6, 1
        .byte ROCK, 7, 6, 4, 1
        .byte EMPTY, 17, 13, 6, 3
        .byte MOTH+3, 20, 15, 1, 1
        .byte DIRT, 17, 12, 6, 1
        .byte ROCK, 18, 11, 4, 1
        .byte EMPTY, 28, 6, 6, 3
        .byte MOTH+3, 31, 8, 1, 1
        .byte DIRT, 28, 5, 6, 1
        .byte ROCK, 29, 4, 4, 1
        .byte $FF

; 5: a great many rocks, and two beetles
cave5:  .byte $20, $50, $01, $E9, $6C, 70, 26
        .byte 2, 2, 37, 19
        .byte DIRT, 1, 1, 4, 3
        .byte WALL, 13, 1, 1, 14
        .byte WALL, 26, 7, 1, 14
        .byte EMPTY, 16, 16, 7, 3
        .byte BEETLE+1, 16, 16, 1, 1
        .byte EMPTY, 30, 3, 7, 3
        .byte BEETLE+1, 30, 3, 1, 1
        .byte $FF

; 14 dots wide and 8 rows, each row drawn on two lines: left byte, right byte
tiles:
; space
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
        .byte $00, $00      ; ..............
; dirt
        .byte $A2, $C4      ; .#...#...#...#
        .byte $80, $80      ; ..............
        .byte $88, $91      ; ...#...#...#..
        .byte $80, $80      ; ..............
        .byte $A0, $84      ; .....#...#....
        .byte $80, $80      ; ..............
        .byte $88, $C4      ; ...#.....#...#
        .byte $80, $80      ; ..............
; brick wall
        .byte $95, $AA      ; #.#.#...#.#.#.
        .byte $95, $AA      ; #.#.#...#.#.#.
        .byte $95, $AA      ; #.#.#...#.#.#.
        .byte $80, $80      ; ..............
        .byte $D1, $8A      ; #...#.#.#.#...
        .byte $D1, $8A      ; #...#.#.#.#...
        .byte $D1, $8A      ; #...#.#.#.#...
        .byte $80, $80      ; ..............
; steel
        .byte $7F, $7F      ; ##############
        .byte $01, $40      ; #............#
        .byte $0D, $58      ; #.##......##.#
        .byte $01, $40      ; #............#
        .byte $01, $40      ; #............#
        .byte $0D, $58      ; #.##......##.#
        .byte $01, $40      ; #............#
        .byte $7F, $7F      ; ##############
; rock
        .byte $70, $07      ; ....######....
        .byte $7C, $1F      ; ..##########..
        .byte $1E, $3F      ; .####..######.
        .byte $6E, $3F      ; .###.########.
        .byte $7E, $3F      ; .############.
        .byte $7E, $3F      ; .############.
        .byte $7C, $1F      ; ..##########..
        .byte $70, $07      ; ....######....
; gem
        .byte $40, $01      ; ......##......
        .byte $30, $06      ; ....##..##....
        .byte $4C, $19      ; ..##..##..##..
        .byte $73, $67      ; ##..######..##
        .byte $4C, $19      ; ..##..##..##..
        .byte $30, $06      ; ....##..##....
        .byte $40, $01      ; ......##......
        .byte $00, $00      ; ..............
; gem, glinting
        .byte $C0, $81      ; ......##......
        .byte $F0, $87      ; ....######....
        .byte $DC, $9E      ; ..###.#.####..
        .byte $DF, $FE      ; #####.#.######
        .byte $DC, $9E      ; ..###.#.####..
        .byte $F0, $87      ; ....######....
        .byte $C0, $81      ; ......##......
        .byte $80, $80      ; ..............
; open exit
        .byte $7F, $7F      ; ##############
        .byte $03, $60      ; ##..........##
        .byte $73, $67      ; ##..######..##
        .byte $13, $64      ; ##..#....#..##
        .byte $13, $64      ; ##..#....#..##
        .byte $73, $67      ; ##..######..##
        .byte $03, $60      ; ##..........##
        .byte $7F, $7F      ; ##############
; mole
        .byte $70, $07      ; ....######....
        .byte $7C, $1F      ; ..##########..
        .byte $4C, $19      ; ..##..##..##..
        .byte $7C, $1F      ; ..##########..
        .byte $4F, $79      ; ####..##..####
        .byte $70, $07      ; ....######....
        .byte $78, $0F      ; ...########...
        .byte $1C, $1C      ; ..###....###..
; blast
        .byte $91, $C4      ; #...#....#...#
        .byte $C4, $91      ; ..#...##...#..
        .byte $F0, $87      ; ....######....
        .byte $FB, $EF      ; ##.########.##
        .byte $F0, $87      ; ....######....
        .byte $E4, $93      ; ..#..####..#..
        .byte $C1, $C1      ; #.....##.....#
        .byte $88, $88      ; ...#......#...
; beetle
        .byte $0C, $18      ; ..##......##..
        .byte $30, $06      ; ....##..##....
        .byte $7C, $1F      ; ..##########..
        .byte $2B, $75      ; ##.#.#.#.#.###
        .byte $54, $1A      ; ..#.#.#.#.##..
        .byte $2B, $75      ; ##.#.#.#.#.###
        .byte $7C, $1F      ; ..##########..
        .byte $03, $60      ; ##..........##
; beetle, legs in
        .byte $30, $06      ; ....##..##....
        .byte $30, $06      ; ....##..##....
        .byte $7C, $1F      ; ..##########..
        .byte $2C, $1D      ; ..##.#.#.###..
        .byte $57, $7A      ; ###.#.#.#.####
        .byte $2C, $1D      ; ..##.#.#.###..
        .byte $7C, $1F      ; ..##########..
        .byte $30, $06      ; ....##..##....
; moth
        .byte $05, $50      ; #.#........#.#
        .byte $15, $54      ; #.#.#....#.#.#
        .byte $55, $55      ; #.#.#.##.#.#.#
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $40, $01      ; ......##......
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $15, $54      ; #.#.#....#.#.#
        .byte $00, $00      ; ..............
; moth, folded
        .byte $00, $00      ; ..............
        .byte $10, $04      ; ....#....#....
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $54, $15      ; ..#.#.##.#.#..
        .byte $10, $04      ; ....#....#....
        .byte $00, $00      ; ..............

; --- variables --------------------------------------------------------------

seed:    .res 2
cave:    .res 1
lives:   .res 1
score:   .res 2
need:    .res 1
got:     .res 1
time:    .res 2
beats:   .res 1
open:    .res 1
won:     .res 1
dying:   .res 1
changed: .res 1
noise:   .res 1
rocks:   .res 1
gems:    .res 1
molex:   .res 1
moley:   .res 1
molepos: .res 2
exitx:   .res 1
exity:   .res 1
viewx:   .res 1
viewy:   .res 1
anim:    .res 1
x:       .res 1
y:       .res 1
kind:    .res 1
base:    .res 1
spread:  .res 1
facing:  .res 1
turn:    .res 1
target:  .res 1
want:    .res 1
fire:    .res 1
held:    .res 1
vrow:    .res 1
vcol:    .res 1
place:   .res 1
half:    .res 1
count:   .res 1
line:    .res 1
col:     .res 1
tmp:     .res 1
which:   .res 1
letter:  .res 1
glyph:   .res 1
pitch:   .res 1

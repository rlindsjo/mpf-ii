; Moth Raid for the MPF-II. Moths swarm down on your lantern; burn them with
; sparks before they reach it, and dodge the dust they shake off. A and D, or
; the left and right arrows, move; Space fires.
;
;   ./gradlew -q mktape --args="games.tape MOTHS examples/moths.asm"
;
; One moth moves in each picture, so the swarm ripples along, and moves faster
; with each moth burnt: the last one steps in every picture. Nothing is erased before it is drawn again: each
; shape has two blank dots at its sides, which wipe the trail of a two dot step.
; Positions are in dots from byte column 2, so that they fit in a byte.

        .org $4000

KEYROWS = $C000         ; write: which keyboard rows to read
KEYCOLS = $C010         ; read: the keys down in those rows
SPEAKER = $C030         ; touch: flip the speaker
COLOUR  = $C050         ; touch: show the screen in colour
FONT    = $F200         ; in the ROM, 8 bytes a character, starting at @
SCREEN  = $20           ; high byte of the screen at $2000

; tables made at the start, outside the program
LINELO  = $5000         ; where each screen line begins
LINEHI  = $5100
DIV7    = $5200         ; byte and dot of each position
MOD7    = $5300
SHIFTS  = $5400         ; every shape at each of the 7 dot positions

LEFT    = 2             ; first byte column of the field
ROWS    = 5
COLS    = 9
MOTHS   = ROWS*COLS
APART   = 21            ; dots from one column to the next: 3 bytes
ROWGAP  = 16
TOPY    = 16            ; the first swarm starts here
DROP    = 8
LOWEST  = 168           ; a moth this low has reached the lantern
MINX    = 2             ; how far the swarm and the lantern go
MAXX    = 236
LANTY   = 176
SHAPES  = 7
LANTERN = 6             ; the lantern's shape number
LINES   = 8
SIZE    = LINES*3       ; bytes of a shifted shape
BOMBS   = 2             ; specks of dust in the air at once
SHAKE   = 6             ; in 256: the chance of a new one in a picture
DELAY   = 10            ; raise to slow the game down

ptr     = $06           ; screen address
src     = $08           ; shape or glyph address

start:  JSR tables
title:  JSR clear
        LDA #14
        STA col
        LDA #64
        STA line
        LDX #msg_title-messages
        JSR text
        LDA #12
        STA col
        LDA #96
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
        STA wave
newwave:
        JSR setup

frame:  JSR keys
        JSR movelantern ; twice two dots
        JSR movelantern
        JSR spark
        LDA left
        BEQ cleared
        JSR dust
        LDA struck
        BNE hit
        JSR march
        LDA landed
        BNE over
        JSR wait
        JMP frame

cleared:
        LDA wave        ; the next swarm starts lower, down to a point
        CMP #4
        BCS cl1
        INC wave
cl1:    JSR pause
        JMP newwave

hit:    DEC lives
        JSR status
        JSR crash
        LDA lives
        BEQ over
        JSR cleardust
        JSR pause
        JMP frame

over:   LDA #15
        STA col
        LDA #96
        STA line
        LDX #msg_over-messages
        JSR text
        LDA #12
        STA col
        LDA #112
        STA line
        LDX #msg_again-messages
        JSR text
        JSR waitfire
        JMP newgame

; Space, let go first in case it was already down.
waitfire:
        JSR random      ; how long this takes makes each game different
        JSR firekey
        BNE waitfire
wf1:    JSR random
        JSR firekey
        BEQ wf1
        RTS

firekey:
        LDA #4          ; the row with Space
        STA KEYROWS
        LDA KEYCOLS
        AND #1
        RTS

; --- setting up -------------------------------------------------------------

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
        RTS

; a new swarm and an empty sky; score and lives stay
setup:  JSR clear
        LDA #0
        STA struck
        STA landed
        STA sparkon
        STA anim
        LDA #1
        STA dir         ; 1 right, 0 left
        LDX #BOMBS-1
su1:    LDA #0
        STA bombon,X
        DEX
        BPL su1
        LDX #MOTHS-1
su2:    LDA #1
        STA alive,X
        DEX
        BPL su2
        LDA #MOTHS
        STA left
        LDA wave
        ASL
        ASL
        ASL
        CLC
        ADC #TOPY
        STA formy
        STA oldy
        LDA #MINX+20
        STA formx
        STA oldx
        LDA #ROWS-1     ; all are where they should be: draw them
        STA crow
        LDA #0
        STA cnext
        LDA #ROWS-1
        STA mrow
su3:    LDA #0
        STA mcol
su4:    JSR mothpos
        JSR drawmoth
        INC mcol
        LDA mcol
        CMP #COLS
        BNE su4
        DEC mrow
        BPL su3
        LDA #112
        STA px
        JSR drawlantern
        JMP status

; the line addresses, x/7 and x mod 7, and the shapes at every dot position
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

        LDY #0
        LDA #0
        STA tmp         ; quotient
        LDX #0          ; remainder
tb3:    TXA
        STA MOD7,Y
        LDA tmp
        STA DIV7,Y
        INX
        CPX #7
        BNE tb4
        LDX #0
        INC tmp
tb4:    INY
        BNE tb3

        LDA #<SHIFTS
        STA ptr
        LDA #>SHIFTS
        STA ptr+1
        LDA #0
        STA shape
tb5:    LDA #0
        STA shift
tb6:    LDA shape       ; 16 bytes of art for each shape
        ASL
        ASL
        ASL
        ASL
        TAX
        LDY #0
tb7:    LDA art,X       ; split into bytes of 7 dots
        AND #$7F
        STA b0
        LDA art,X
        ASL
        LDA art+1,X
        ROL
        STA b1
        LDA #0
        STA b2
        LDA shift
        CLC
        ADC #2          ; the blank margin
        STA tmp
tb8:    ASL b2          ; one dot to the right on the screen
        LDA b1
        AND #$40
        BEQ tb9
        INC b2
tb9:    ASL b1
        LDA b0
        AND #$40
        BEQ tb10
        INC b1
tb10:   ASL b0
        DEC tmp
        BNE tb8
        LDA b0
        AND #$7F
        STA (ptr),Y
        INY
        LDA b1
        AND #$7F
        STA (ptr),Y
        INY
        LDA b2
        AND #$7F
        STA (ptr),Y
        INY
        INX
        INX
        CPY #SIZE
        BNE tb7
        LDA ptr
        CLC
        ADC #SIZE
        STA ptr
        BCC tb11
        INC ptr+1
tb11:   INC shift
        LDA shift
        CMP #7
        BNE tb6
        INC shape
        LDA shape
        CMP #SHAPES
        BEQ tb12
        JMP tb5
tb12:   RTS

; src = shape A shifted to the dot position in "shift"
source: TAX
        LDA shapelo,X
        LDY shift
        CLC
        ADC offset,Y
        STA src
        LDA shapehi,X
        ADC #0
        STA src+1
        RTS

; --- the swarm --------------------------------------------------------------

; One moth takes its step in each picture: the lowest row first, from the left.
; When all have, the swarm as a whole takes its next step. Those before the
; cursor (crow, cnext) are at formx, formy; the others are still at oldx, oldy.
march:  LDA cnext
        CMP #COLS
        BCC m1
        LDA #0
        STA cnext
        DEC crow
        BPL m1
        JSR swarmstep
        LDA #ROWS-1
        STA crow
m1:     LDX crow
        LDA rowbase,X
        CLC
        ADC cnext
        TAX
        INC cnext
        LDA alive,X
        BEQ march       ; a gap takes no time, so fewer moths move faster
        LDA crow
        STA mrow
        LDA cnext
        SEC
        SBC #1
        STA mcol
        LDA oldy
        CMP formy
        BEQ m2
        LDA cnext       ; a step down leaves the old place to wipe
        PHA
        DEC cnext       ; for a moment, this moth has not moved
        JSR mothpos
        JSR wipemoth
        PLA
        STA cnext
m2:     JSR mothpos
        LDA my
        CMP #LOWEST
        BCC drawmoth
        LDA #1
        STA landed

; draws the moth mothpos was asked about
drawmoth:
        LDX mrow
        LDA rowbase,X
        CLC
        ADC mcol
        TAX
        LDA alive,X
        BEQ dm3
        LDY mx
        LDA MOD7,Y
        STA shift
        LDX mrow
        LDA kind,X
        ASL
        ORA manim
        JSR source
        JSR mothat
        LDA #0
        STA soff
dm1:    LDX line
        LDA LINELO,X
        STA ptr
        LDA LINEHI,X
        STA ptr+1
        LDY soff
        LDA (src),Y
        STA b0
        INY
        LDA (src),Y
        STA b1
        INY
        LDA (src),Y
        LDY at
        INY
        INY
        STA (ptr),Y
        DEY
        LDA b1
        STA (ptr),Y
        DEY
        LDA b0
        STA (ptr),Y
        INC line
        LDA soff
        CLC
        ADC #3
        STA soff
        CMP #SIZE
        BNE dm1
dm3:    RTS

; blanks the moth mothpos was asked about
wipemoth:
        JSR mothat
        LDA #LINES
        STA tmp2
wm1:    LDX line
        LDA LINELO,X
        STA ptr
        LDA LINEHI,X
        STA ptr+1
        LDY at
        LDA #0
        STA (ptr),Y
        INY
        STA (ptr),Y
        INY
        STA (ptr),Y
        INC line
        DEC tmp2
        BNE wm1
        RTS

; at = the first byte column of that moth, line = its top line
mothat: LDY mx
        LDA DIV7,Y
        CLC
        ADC #LEFT
        STA at
        LDA my
        STA line
        RTS

; where the moth in row mrow, column mcol is: mx, my, and which wings, manim
mothpos:
        LDA mrow
        CMP crow
        BEQ mp1
        BCS mpnew       ; a lower row has moved
        BCC mpold
mp1:    LDA mcol
        CMP cnext
        BCC mpnew
mpold:  LDA oldx
        STA mx
        LDA oldy
        STA my
        LDA anim
        EOR #1
        JMP mp2
mpnew:  LDA formx
        STA mx
        LDA formy
        STA my
        LDA anim
mp2:    STA manim
        LDY mcol
        LDA mx
        CLC
        ADC apart,Y
        STA mx
        LDX mrow
        LDA my
        CLC
        ADC rowdown,X
        STA my
        RTS

; where every moth is to go next: two dots on, or a step down at an edge
swarmstep:
        LDA formx
        STA oldx
        LDA formy
        STA oldy
        LDA anim
        EOR #1
        STA anim
        LDA #0
        STA first       ; the outermost columns with a moth
        LDA #COLS-1
        STA last
        LDX #0
ss1:    JSR column
        BNE ss2
        INX
        CPX #COLS
        BNE ss1
        RTS             ; none left
ss2:    STX first
        LDX #COLS-1
ss3:    JSR column
        BNE ss4
        DEX
        BPL ss3
ss4:    STX last
        LDA dir
        BEQ ss5
        LDY last        ; going right
        LDA formx
        CLC
        ADC apart,Y
        CMP #MAXX
        BCS turnback
        INC formx
        INC formx
        BNE beat
ss5:    LDY first       ; going left
        LDA formx
        CLC
        ADC apart,Y
        CMP #MINX+2
        BCC turnback
        DEC formx
        DEC formx
        JMP beat
turnback:
        LDA dir
        EOR #1
        STA dir
        LDA formy
        CLC
        ADC #DROP
        STA formy
beat:   LDA anim        ; two low thuds in turn
        ASL
        ASL
        ASL
        ASL
        ORA #$E0
        LDX #3
        JMP beep

; whether column X has a moth: Z is clear if so. Keeps X.
column: LDA alive,X
        ORA alive+COLS,X
        ORA alive+COLS*2,X
        ORA alive+COLS*3,X
        ORA alive+COLS*4,X
        RTS

; --- the lantern ------------------------------------------------------------

keys:   LDA #2          ; the row with A and D
        STA KEYROWS
        LDA KEYCOLS
        STA pressed
        LDA #8          ; the arrows have a row each
        STA KEYROWS
        LDA KEYCOLS
        AND #1
        BEQ k1
        LDA pressed
        ORA #32
        STA pressed
k1:     LDA #16
        STA KEYROWS
        LDA KEYCOLS
        AND #1
        BEQ k2
        LDA pressed
        ORA #8
        STA pressed
k2:     RTS

movelantern:
        LDA pressed
        AND #32         ; A
        BEQ ml1
        LDA px
        CMP #MINX+2
        BCC ml1
        DEC px
        DEC px
ml1:    LDA pressed
        AND #8          ; D
        BEQ drawlantern
        LDA px
        CMP #MAXX
        BCS drawlantern
        INC px
        INC px
drawlantern:
        LDY px
        LDA MOD7,Y
        STA shift
        LDA DIV7,Y
        CLC
        ADC #LEFT
        STA at
        LDA #LANTERN
        JSR source
        LDA #LANTY
        STA line
        LDA #0
        STA soff
dl1:    LDX line
        LDA LINELO,X
        STA ptr
        LDA LINEHI,X
        STA ptr+1
        LDY soff
        LDA (src),Y
        STA b0
        INY
        LDA (src),Y
        STA b1
        INY
        LDA (src),Y
        LDY at
        INY
        INY
        STA (ptr),Y
        DEY
        LDA b1
        STA (ptr),Y
        DEY
        LDA b0
        STA (ptr),Y
        INC line
        LDA soff
        CLC
        ADC #3
        STA soff
        CMP #SIZE
        BNE dl1
        RTS

; --- sparks and dust --------------------------------------------------------

; Both are bars 2 dots wide and 6 high at barx, bary.
; putbar draws one, takebar removes it.
putbar: LDA #0
        BEQ bar
takebar:
        LDA #1
bar:    STA wiping
        LDY barx
        LDX MOD7,Y
        LDA lobits,X
        STA b0
        LDA hibits,X
        STA b1
        LDA DIV7,Y
        CLC
        ADC #LEFT
        STA at
        LDA bary
        STA line
        LDA #6
        STA tmp
bar1:   LDX line
        LDA LINELO,X
        STA ptr
        LDA LINEHI,X
        STA ptr+1
        LDY at
        LDA wiping
        BNE bar2
        LDA b0
        ORA (ptr),Y
        STA (ptr),Y
        INY
        LDA b1
        ORA (ptr),Y
        STA (ptr),Y
        JMP bar3
bar2:   LDA b0
        EOR #$7F
        AND (ptr),Y
        STA (ptr),Y
        INY
        LDA b1
        EOR #$7F
        AND (ptr),Y
        STA (ptr),Y
bar3:   INC line
        DEC tmp
        BNE bar1
        RTS

; your one spark: fired with Space, climbing until it burns a moth or is gone
spark:  LDA sparkon
        BNE sp1
        JSR firekey
        BEQ sp0
        LDA px
        CLC
        ADC #6          ; the top of the lantern
        STA sparkx
        STA barx
        LDA #LANTY-8
        STA sparky
        STA bary
        LDA #1
        STA sparkon
        JSR putbar
        LDA #45
        LDX #8
        JMP beep
sp0:    RTS
sp1:    LDA sparkx
        STA barx
        LDA sparky
        STA bary
        JSR takebar
        LDA sparky
        SEC
        SBC #4
        CMP #10
        BCC spent
        STA sparky
        STA bary
        JSR burn
        BCS spent
        JMP putbar
spent:  LDA #0
        STA sparkon
        RTS

; Is the tip of the spark in a moth? If so it goes, and carry is set.
burn:   LDA #ROWS-1
        STA mrow
bu1:    LDA #0
        STA mcol
bu2:    LDX mrow
        LDA rowbase,X
        CLC
        ADC mcol
        STA victim
        TAX
        LDA alive,X
        BEQ bu3
        JSR mothpos
        LDA sparky
        SEC
        SBC my
        CMP #LINES
        BCS bu3
        LDA sparkx
        CLC
        ADC #1
        SEC
        SBC mx
        BCC bu3
        CMP #2          ; the margins are not moth
        BCC bu3
        CMP #13
        BCS bu3
        JSR wipemoth
        LDX victim
        LDA #0
        STA alive,X
        DEC left
        LDX mrow
        LDA points,X
        SED
        CLC
        ADC score
        STA score
        LDA score+1
        ADC #0
        STA score+1
        CLD
        JSR status
        LDA #80
        LDX #20
        JSR beep
        SEC
        RTS
bu3:    INC mcol
        LDA mcol
        CMP #COLS
        BNE bu2
        DEC mrow
        BPL bu1
        CLC
        RTS

; moves the dust down, and now and then shakes some off the lowest moth of a
; column
dust:   LDX #BOMBS-1
du1:    STX bomb
        LDA bombon,X
        BEQ du3
        LDA bombx,X
        STA barx
        LDA bomby,X
        STA bary
        JSR takebar
        LDX bomb
        LDA bomby,X
        CLC
        ADC #2
        STA bomby,X
        STA bary
        CMP #186
        BCS du2
        CMP #LANTY-4
        BCC du4
        LDA barx        ; low enough: is the lantern under it?
        SEC
        SBC px
        BCC du4
        CMP #12
        BCS du4
        LDA #1
        STA struck
du2:    LDA #0
        STA bombon,X
        BEQ du3
du4:    JSR putbar
du3:    LDX bomb
        DEX
        BPL du1

        JSR random
        CMP #SHAKE      ; about one picture in forty
        BCS du9
        LDX #BOMBS-1
du5:    LDA bombon,X
        BEQ du6
        DEX
        BPL du5
du9:    RTS
du6:    STX bomb
        JSR random
        AND #15
        CMP #COLS
        BCS du9
        STA mcol
        LDA #ROWS-1
        STA mrow
du7:    LDX mrow
        LDA rowbase,X
        CLC
        ADC mcol
        TAX
        LDA alive,X
        BNE du8
        DEC mrow
        BPL du7
        RTS
du8:    JSR mothpos
        LDA my
        CLC
        ADC #LINES
        CMP #LANTY-8    ; not from one that is almost there
        BCS du9
        LDX bomb
        STA bomby,X
        LDA mx
        CLC
        ADC #6
        STA bombx,X
        LDA #1
        STA bombon,X
        RTS

cleardust:
        LDA #0
        STA struck
        LDX #BOMBS-1
cd1:    STX bomb
        LDA bombon,X
        BEQ cd2
        LDA bombx,X
        STA barx
        LDA bomby,X
        STA bary
        JSR takebar
        LDX bomb
        LDA #0
        STA bombon,X
cd2:    DEX
        BPL cd1
        RTS

; --- text, sound and time ---------------------------------------------------

status: LDA #0
        STA line
        LDA #2
        STA col
        LDX #msg_score-messages
        JSR text
        LDA score+1
        JSR hex
        LDA score
        JSR hex
        LDA #30
        STA col
        LDX #msg_lives-messages
        JSR text
        LDA lives
        ORA #'0'
        JMP char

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
        STA tmp2
        LDY #0
ch1:    STY tmp
        LDX tmp2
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
        INC tmp2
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

; the lantern is struck: a long falling crackle
crash:  LDA #60
        STA tmp2
cr1:    LDA tmp2
        LDX #6
        JSR beep
        LDA tmp2
        CLC
        ADC #6
        STA tmp2
        BCC cr1
        RTS

wait:   LDX #DELAY
        LDY #0
wt1:    DEY
        BNE wt1
        DEX
        BNE wt1
        RTS

pause:  LDA #40         ; a moment to get ready
        STA tmp2
pa1:    JSR wait
        DEC tmp2
        BNE pa1
        RTS

; a 16 bit shift register; A = its low byte
random: LSR seed+1
        ROR seed
        BCC rn1
        LDA seed+1
        EOR #$B4
        STA seed+1
rn1:    LDA seed
        ORA seed+1
        BNE rn2
        INC seed        ; it would stay 0 for ever
rn2:    LDA seed
        RTS

; --- data -------------------------------------------------------------------

; the rows from the top: hawks, then tigers, then owlets
kind:    .byte 2, 1, 1, 0, 0
points:  .byte $30, $20, $20, $10, $10
rowbase: .byte 0, COLS, COLS*2, COLS*3, COLS*4
rowdown: .byte 0, ROWGAP, ROWGAP*2, ROWGAP*3, ROWGAP*4
apart:   .byte 0, APART, APART*2, APART*3, APART*4, APART*5, APART*6, APART*7, APART*8
offset:  .byte 0, SIZE, SIZE*2, SIZE*3, SIZE*4, SIZE*5, SIZE*6
shapelo: .byte <SHIFTS, <SHIFTS+SIZE*7, <SHIFTS+SIZE*14, <SHIFTS+SIZE*21
         .byte <SHIFTS+SIZE*28, <SHIFTS+SIZE*35, <SHIFTS+SIZE*42
shapehi: .byte >SHIFTS, >SHIFTS+SIZE*7, >SHIFTS+SIZE*14, >SHIFTS+SIZE*21
         .byte >SHIFTS+SIZE*28, >SHIFTS+SIZE*35, >SHIFTS+SIZE*42
lobits:  .byte $03, $06, $0C, $18, $30, $60, $40
hibits:  .byte $00, $00, $00, $00, $00, $00, $01

messages:
msg_title: .byte 'M','O','T','H',' ','R','A','I','D',0
msg_score: .byte 'S','C','O','R','E',' ',0
msg_lives: .byte 'L','I','V','E','S',' ',0
msg_over:  .byte 'G','A','M','E',' ','O','V','E','R',0
msg_again: .byte 'P','R','E','S','S',' ','S','P','A','C','E',0

; 10 dots wide, 8 lines; bit 0 is the leftmost dot
art:
; owlet, wings up
        .word $303      ; ##......##
        .word $387      ; ###....###
        .word $3CF      ; ####..####
        .word $1FE      ; .########.
        .word $078      ; ...####...
        .word $0FC      ; ..######..
        .word $0CC      ; ..##..##..
        .word $078      ; ...####...
; owlet, wings down
        .word $0CC      ; ..##..##..
        .word $078      ; ...####...
        .word $078      ; ...####...
        .word $1FE      ; .########.
        .word $3FF      ; ##########
        .word $3CF      ; ####..####
        .word $387      ; ###....###
        .word $303      ; ##......##
; tiger, wings up
        .word $387      ; ###....###
        .word $3FF      ; ##########
        .word $333      ; ##..##..##
        .word $3FF      ; ##########
        .word $0FC      ; ..######..
        .word $078      ; ...####...
        .word $0CC      ; ..##..##..
        .word $0CC      ; ..##..##..
; tiger, wings down
        .word $078      ; ...####...
        .word $0CC      ; ..##..##..
        .word $0FC      ; ..######..
        .word $3FF      ; ##########
        .word $333      ; ##..##..##
        .word $3FF      ; ##########
        .word $387      ; ###....###
        .word $0CC      ; ..##..##..
; hawk, wings up
        .word $0CC      ; ..##..##..
        .word $37B      ; ##.####.##
        .word $3FF      ; ##########
        .word $3CF      ; ####..####
        .word $3FF      ; ##########
        .word $1FE      ; .########.
        .word $0CC      ; ..##..##..
        .word $186      ; .##....##.
; hawk, wings down
        .word $0CC      ; ..##..##..
        .word $078      ; ...####...
        .word $1FE      ; .########.
        .word $3CF      ; ####..####
        .word $3FF      ; ##########
        .word $3FF      ; ##########
        .word $37B      ; ##.####.##
        .word $303      ; ##......##
; the lantern
        .word $030      ; ....##....
        .word $030      ; ....##....
        .word $0FC      ; ..######..
        .word $1B6      ; .##.##.##.
        .word $1B6      ; .##.##.##.
        .word $1B6      ; .##.##.##.
        .word $0FC      ; ..######..
        .word $3FF      ; ##########

; --- variables --------------------------------------------------------------

seed:    .byte $5A, $C3
lives:   .res 1
score:   .res 2
wave:    .res 1
left:    .res 1
px:      .res 1
pressed: .res 1
struck:  .res 1
landed:  .res 1
formx:   .res 1
formy:   .res 1
dir:     .res 1
anim:    .res 1
oldx:    .res 1
oldy:    .res 1
crow:    .res 1
cnext:   .res 1
mrow:    .res 1
mcol:    .res 1
mx:      .res 1
my:      .res 1
manim:   .res 1
first:   .res 1
last:    .res 1
sparkon: .res 1
sparkx:  .res 1
sparky:  .res 1
victim:  .res 1
bomb:    .res 1
barx:    .res 1
bary:    .res 1
line:    .res 1
col:     .res 1
at:      .res 1
soff:    .res 1
shape:   .res 1
shift:   .res 1
b0:      .res 1
b1:      .res 1
b2:      .res 1
tmp:     .res 1
tmp2:    .res 1
letter:  .res 1
glyph:   .res 1
wiping:  .res 1
pitch:   .res 1
bombon:  .res BOMBS
bombx:   .res BOMBS
bomby:   .res BOMBS
alive:   .res MOTHS

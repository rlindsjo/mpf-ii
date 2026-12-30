; Breakout for the MPF-II. A and D, or the left and right arrows, move
; the paddle.
;
; Where reading a display switch returns the byte on its way to the screen (the
; "floating bus"), it draws while the beam is below the picture, without flicker.
; Where it does not, it notices and times itself with a delay instead.
;
;   ./gradlew -q mktape --args="games.tape BRKOUT examples/breakout.asm"
;
; It draws straight into screen memory: 40 bytes a line, 7 pixels a byte, the
; lowest bit leftmost. The walls stand in byte columns 1 and 38, so the field
; between them is 36 bytes, or 252 pixels, and positions in it fit in a byte.

        .org $4000

KEYROWS = $C000         ; write: which keyboard rows to read
KEYCOLS = $C010         ; read: the keys down in those rows
COLOUR  = $C050         ; touch: show the screen in colour
SPEAKER = $C030         ; touch: flip the speaker
HITWALL = 150           ; the pitches: higher is lower
HITPAD  = 100
HITBRICK = 60
KEYROW  = 2             ; the row with A and D
KEY_A   = 32
LEFTROW = 8             ; the arrow keys have a row each
RIGHTROW = 16
KEY_ARROW = 1
SPACEROW = 4            ; and the one with Space
KEY_SPACE = 1
KEY_D   = 8
FONT    = $F200         ; in the ROM, 8 bytes a character, starting at @
SCREEN  = $20           ; high byte of the screen at $2000

LEFT    = 2             ; first byte column of the field
BALL    = 5             ; size in pixels
XMAX    = 252-BALL
TOP     = 10            ; the ball bounces here
PADY    = 176           ; top of the paddle
PADW    = 35
PADMAX  = 252-PADW
PADSTEP = 4
ROWS    = 5             ; rows of bricks, 8 lines each
COLS    = 18            ; bricks in a row, 14 pixels each
WALLY   = 16            ; top of the first row
DELAY   = 12            ; raise to slow the game down, without floating bus
MARK    = $80           ; lights no dot, and nothing else on the screen is it
MARKS   = 191           ; the last line of the picture, filled with it

ptr     = $06           ; screen address
src     = $08           ; glyph or pattern address

start:  JSR init
; The ball is off the screen for as little of each step as possible, or it
; flickers: the slow part, the paddle, is drawn while the ball is showing.
; Only a ball down among the paddle's lines has to be taken away first.
frame:  JSR sync
        JSR keys
        LDA by
        CMP #PADY-BALL+1
        BCS low
        JSR paddle
        JSR ball        ; take the ball away (drawing it again erases it)
        JMP think
low:    JSR ball
        JSR paddle
think:  JSR move
        LDA by
        CMP #185
        BCS miss
        JSR ball
        JSR noise       ; with the ball back on the screen
        LDA left
        BEQ won
        LDA synced      ; in step with the picture: that is the pace
        BNE frame
        JSR wait
        JMP frame

miss:   DEC lives
        JSR status
        LDA #255
        LDX #100
        JSR beep
        LDA lives
        BEQ lost
        JSR serve
        JSR ball
        JSR pause
        JMP frame

lost:   LDX #msg_over-messages
        JMP say
won:    LDX #msg_won-messages
say:    LDA #15
        STA col
        LDA #96
        STA line
        JSR text
        LDA #15
        STA col
        LDA #112
        STA line
        LDX #msg_again-messages
        JSR text
        JMP again

; Space, let go first in case it was already down, starts a new game.
again:  JSR spacebar
        BNE again
again1: JSR spacebar
        BEQ again1
        JMP start

spacebar:
        LDA #SPACEROW
        STA KEYROWS
        LDA KEYCOLS
        AND #KEY_SPACE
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

        LDY #0          ; X / 7 and X mod 7 for every X
        LDA #0
        STA tmp         ; quotient
        LDX #0          ; remainder
div:    TXA
        STA mod7,Y
        LDA tmp
        STA div7,Y
        INX
        CPX #7
        BNE div1
        LDX #0
        INC tmp
div1:   INY
        BNE div

        LDA #3
        STA lives
        LDA #0
        STA tone
        STA score
        STA score+1
        LDA #ROWS*COLS
        STA left
        LDA #108
        STA px

        LDA #8          ; the ceiling
        STA line
        JSR address
        LDY #38
        LDA #$7F
roof:   STA (ptr),Y
        DEY
        BNE roof

        LDA #9          ; the walls
        STA line
walls:  JSR address
        LDY #1
        LDA #$60
        STA (ptr),Y
        LDY #38
        LDA #$03
        STA (ptr),Y
        INC line
        LDA line
        CMP #192
        BNE walls

        LDA #1          ; until it turns out otherwise
        STA synced
        LDA #MARKS
        STA line
        JSR address
        LDY #37
        LDA #MARK
mark:   STA (ptr),Y
        DEY
        CPY #LEFT
        BCS mark

        LDX #ROWS*COLS-1
build:  LDA #1
        STA bricks,X
        STX brick
        LDA #1
        JSR drawbrick
        LDX brick
        DEX
        BPL build

        JSR status
        JSR drawpaddle
        JSR serve
        JSR ball
        JMP pause

; a new ball, on its way up from the paddle
serve:  LDA px
        CLC
        ADC #15
        STA bx
        LDA #160
        STA by
        LDA #2
        STA dx
        LDA #$FE        ; -2
        STA dy
        RTS

; --- input and the paddle ---------------------------------------------------

keys:   LDA #KEYROW
        STA KEYROWS
        LDA KEYCOLS
        STA pressed
        LDA #LEFTROW    ; the arrows count as A and D
        STA KEYROWS
        LDA KEYCOLS
        AND #KEY_ARROW
        BEQ keys1
        LDA pressed
        ORA #KEY_A
        STA pressed
keys1:  LDA #RIGHTROW
        STA KEYROWS
        LDA KEYCOLS
        AND #KEY_ARROW
        BEQ keys2
        LDA pressed
        ORA #KEY_D
        STA pressed
keys2:  RTS

paddle: LDA pressed
        AND #KEY_A
        BEQ right
        LDA px
        SEC
        SBC #PADSTEP
        BCS moved
        LDA #0
moved:  STA px
right:  LDA pressed
        AND #KEY_D
        BEQ drawpaddle
        LDA px
        CLC
        ADC #PADSTEP
        CMP #PADMAX
        BCC right1
        LDA #PADMAX
right1: STA px

; builds one line of the field with the paddle in it, then copies it six times
drawpaddle:
        LDX #35
        LDA #0
blank:  STA row,X
        DEX
        BPL blank
        LDY px
        LDX div7,Y
        LDA mod7,Y
        TAY
        LDA from,Y      ; the pixels from the remainder up
        STA row,X
        LDA #$7F
        STA row+1,X
        STA row+2,X
        STA row+3,X
        STA row+4,X
        CPY #0
        BEQ pad1
        LDA upto,Y      ; and those below it, in a sixth byte
        STA row+5,X
pad1:   LDA #PADY
        STA line
pad2:   JSR address
        LDY #LEFT+35
        LDX #35
pad3:   LDA row,X
        STA (ptr),Y
        DEY
        DEX
        BPL pad3
        INC line
        LDA line
        CMP #PADY+6
        BNE pad2
        RTS

; --- the ball ---------------------------------------------------------------

; EORs the ball into the screen, so a second call takes it away again
ball:   LDY bx
        LDA div7,Y
        CLC
        ADC #LEFT
        STA col
        LDA mod7,Y
        STA shift
        LDA by
        STA line
        LDX #0
ball1:  STX tmp
        LDA shape,X
        STA lo
        LDA #0
        STA hi
        LDY shift
        BEQ ball3
ball2:  ASL lo          ; a byte holds 7 pixels, so bit 7 belongs
        LDA lo          ; to the next one
        CMP #$80
        ROL hi
        AND #$7F
        STA lo
        DEY
        BNE ball2
ball3:  JSR address
        LDY col
        LDA lo
        EOR (ptr),Y
        STA (ptr),Y
        INY
        LDA hi
        EOR (ptr),Y
        STA (ptr),Y
        INC line
        LDX tmp
        INX
        CPX #BALL
        BNE ball1
        RTS

move:   LDA bx          ; side walls: below 0 wraps round to above XMAX
        CLC
        ADC dx
        CMP #XMAX+1
        BCC move1
        JSR flipx
        LDA #HITWALL
        STA tone
        LDA bx
        CLC
        ADC dx
move1:  STA nx
        LDA by          ; ceiling
        CLC
        ADC dy
        CMP #TOP
        BCS move2
        JSR flipy
        LDA #HITWALL
        STA tone
        LDA by
        CLC
        ADC dy
move2:  STA ny

        JSR hitbricks

        LDA dy          ; the paddle only catches a falling ball
        BMI place
        LDA ny
        CMP #PADY-BALL+1
        BCC place
        CMP #PADY-BALL+5
        BCS place
        LDA nx          ; offset of the ball's middle from the paddle's left
        CLC
        ADC #BALL-1
        SEC
        SBC px
        BCC place       ; wholly to the left
        CMP #PADW+BALL-1
        BCS place       ; wholly to the right
        LSR
        LSR
        LSR             ; 0 to 4: where it landed decides the angle
        TAX
        LDA angle,X
        STA dx
        JSR flipy
        LDA #HITPAD
        STA tone
        LDA #PADY-BALL
        STA ny
place:  LDA nx
        STA bx
        LDA ny
        STA by
        RTS

flipx:  LDA #0
        SEC
        SBC dx
        STA dx
        RTS

flipy:  LDA #0
        SEC
        SBC dy
        STA dy
        RTS

; plays "tone", if something has asked for one
noise:  LDA tone
        BEQ quiet
        LDX #14
        JSR beep
        LDA #0
        STA tone
quiet:  RTS

; X flips of the speaker, A setting the time between them: higher is lower
beep:   STA pitch
beep1:  LDA SPEAKER
        LDY pitch
beep2:  DEY
        BNE beep2
        DEX
        BNE beep1
        RTS

; --- bricks -----------------------------------------------------------------

; Tests the edge of the ball that leads in each direction.
hitbricks:
        LDA ny          ; the leading edge up or down
        LDX dy
        BMI hit1
        CLC
        ADC #BALL-1
hit1:   STA edgey
        LDA nx          ; the leading edge left or right
        LDX dx
        BMI hit2
        CLC
        ADC #BALL-1
hit2:   STA edgex

        LDA nx          ; above or below the middle of the ball
        CLC
        ADC #BALL/2
        STA testx
        LDA edgey
        STA testy
        JSR strike
        BCC hit3
        JSR flipy
        LDA by
        STA ny
        RTS
hit3:   LDA edgex       ; beside the middle of the ball
        STA testx
        LDA ny
        CLC
        ADC #BALL/2
        STA testy
        JSR strike
        BCC hit4
        JSR flipx
        LDA bx
        STA nx
        RTS
hit4:   LDA edgey       ; the corner
        STA testy
        JSR strike
        BCC hit5
        JSR flipy
        LDA by
        STA ny
hit5:   RTS

; If there is a brick at testx, testy it is removed and carry is set.
strike: LDA testy
        SEC
        SBC #WALLY
        CMP #ROWS*8
        BCS none
        LSR
        LSR
        LSR
        TAX
        LDY testx
        LDA div7,Y
        LSR             ; two bytes to a brick
        CLC
        ADC rowstart,X
        TAX
        LDA bricks,X
        BEQ none
        LDA #0
        STA bricks,X
        STX brick
        JSR drawbrick   ; with 0: erase
        LDA #HITBRICK
        STA tone
        DEC left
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
        SEC
        RTS
none:   CLC
        RTS

; draws brick number "brick", or erases it when A is 0
drawbrick:
        STA solid
        LDA brick
        LDX #0
brick1: CMP #COLS
        BCC brick2
        SBC #COLS
        INX
        BNE brick1
brick2: PHA             ; the row gives the colour: a dot pattern for the
        LDA leftdots,X  ; brick's two bytes, its outer dots left dark
        STA left_byte
        LDA rightdots,X
        STA right_byte
        PLA
        ASL             ; byte column of the brick
        CLC
        ADC #LEFT
        STA col
        TXA             ; its first line, leaving a gap above
        ASL
        ASL
        ASL
        ADC #WALLY+1
        STA line
        LDX #6
brick3: JSR address
        LDY col
        LDA solid
        BEQ brick4
        LDA left_byte
brick4: STA (ptr),Y
        INY
        LDA solid
        BEQ brick5
        LDA right_byte
brick5: STA (ptr),Y
        INC line
        DEX
        BNE brick3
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
        PHA
        LDX #0
char1:  JSR address
        TXA
        TAY
        LDA (src),Y     ; a lone dot would take a colour, so each
        STA glyph       ; one is doubled and the text stays white
        ASL
        ORA glyph
        AND #$7F
        LDY col
        STA (ptr),Y
        INC line
        INX
        CPX #8
        BNE char1
        PLA
        STA line
        INC col
        RTS

; --- screen and time --------------------------------------------------------

; ptr = the start of screen line "line": $2000 + (line&7)*$400
; + (line/8 & 7)*$80 + line/64*40. Keeps X.
address:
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
        BCC addr1
        PHA
        LDA ptr
        ORA #$80
        STA ptr
        PLA
addr1:  ORA ptr+1
        STA ptr+1
        RTS

; Waits until the beam is at the last line. Gives up for good if it has not been
; seen in twice the time of a picture.
sync:   LDA synced
        BEQ sync2
        LDX #0
        LDY #12
sync1:  LDA COLOUR      ; the byte being shown, if the machine lets it be read
        CMP #MARK
        BEQ sync2
        DEX
        BNE sync1
        DEY
        BNE sync1
        STY synced
sync2:  RTS

wait:   LDX #DELAY
        LDY #0
wait1:  DEY
        BNE wait1
        DEX
        BNE wait1
        RTS

pause:  LDA #60         ; most of a second, to get ready
        STA tmp
pause1: JSR wait
        DEC tmp
        BNE pause1
        RTS

; --- data -------------------------------------------------------------------

shape:  .byte %01110, %11111, %11111, %11111, %01110
from:   .byte $7F, $7E, $7C, $78, $70, $60, $40
upto:   .byte $00, $01, $03, $07, $0F, $1F, $3F
angle:  .byte -3, -2, 1, 2, 3
rowstart: .byte 0, COLS, COLS*2, COLS*3, COLS*4
; orange, purple, green, blue, white
leftdots:  .byte $AA, $54, $2A, $D4, $7E
rightdots: .byte $95, $2A, $15, $AA, $3F

messages:
msg_score: .byte 'S','C','O','R','E',' ',0
msg_lives: .byte 'L','I','V','E','S',' ',0
msg_over:  .byte 'G','A','M','E',' ','O','V','E','R',0
msg_won:   .byte 'Y','O','U',' ','W','I','N','!',0
msg_again: .byte 'P','R','E','S','S',' ','S','P','A','C','E',0

; --- variables --------------------------------------------------------------

lives:  .res 1
score:  .res 2
left:   .res 1
px:     .res 1
bx:     .res 1
by:     .res 1
dx:     .res 1
dy:     .res 1
nx:     .res 1
ny:     .res 1
pressed: .res 1
brick:  .res 1
solid:  .res 1
edgex:  .res 1
edgey:  .res 1
testx:  .res 1
testy:  .res 1
col:    .res 1
line:   .res 1
shift:  .res 1
lo:     .res 1
hi:     .res 1
tmp:    .res 1
letter: .res 1
synced: .res 1
tone:   .res 1          ; the pitch to play, or 0
pitch:  .res 1
glyph:  .res 1
left_byte:  .res 1
right_byte: .res 1
row:    .res 36
bricks: .res ROWS*COLS
div7:   .res 256
mod7:   .res 256

; The same game as breakout.bas, in machine code: character cells, drawn by the
; ROM's text routines. A and D, or the left and right arrows, move
; the paddle.
;
;   ./gradlew -q mktape --args="games.tape BRKTXT examples/breakout_text.asm"

        .org $4000

; COUT, SETINV and SETNORM are in the manual, section 3.6.7
COUT    = $FDED         ; ROM: print A at the cursor; keeps A, X and Y
SETINV  = $FE80         ; ROM: print black on white from now on; changes Y
SETNORM = $FE84         ; ROM: and back again; changes Y
HOME    = $FC58         ; ROM: clear the screen (takes about a second)
INVFLG  = $32           ; the ROM flips each glyph row with this
COLOUR  = $C050         ; touch: show the screen in colour
CH      = $24           ; cursor column, 0 to 39
CV      = $25           ; cursor row, 0 to 23

KEYROWS = $C000         ; write: which keyboard rows to read
KEYCOLS = $C010         ; read: the keys down in those rows
SPEAKER = $C030         ; touch: flip the speaker
HITWALL = 150           ; the pitches: higher is lower
HITPAD  = 100
HITBRICK = 60
KEYROW  = 2
KEY_A   = 32
LEFTROW = 8             ; the arrow keys have a row each
RIGHTROW = 16
KEY_ARROW = 1
SPACEROW = 4            ; and the one with Space
KEY_SPACE = 1
KEY_D   = 8

SPACE   = ' '+128       ; screen characters have the high bit set
GRAPHIC = $F2           ; the next character is from the graphic set
DOT     = $DE

ROWS    = 5             ; rows of bricks, screen rows 2 to 6
BRICKS  = ROWS*36
PADROW  = 22
PADMAX  = 35
DELAY   = 36            ; raise to slow the game down

start:  JSR init
frame:  JSR keys
        JSR paddle
        LDA bx          ; where the ball is showing
        STA ox
        LDA by
        STA oy
        JSR move
        LDA by
        CMP #23
        BCS gone
        JSR draw        ; the new ball before erasing the old: no flicker
        LDA ox
        CMP bx
        BNE moved
        LDA oy
        CMP by
        BEQ drawn       ; it stayed where it was
moved:  JSR erase
drawn:  JSR noise
        LDA left
        BEQ won
        JSR wait
        JMP frame

gone:   JSR erase
miss:   DEC lives
        JSR status
        LDA #255
        LDX #100
        JSR beep
        LDA lives
        BEQ lost
        LDA px          ; serve again from the paddle
        CLC
        ADC #2
        STA bx
        LDA #21
        STA by
        LDA #1
        STA dx
        LDA #$FF
        STA dy
        JSR draw
        JSR wait
        JMP frame

lost:   LDX #msg_over-messages
        JMP say
won:    LDX #msg_won-messages
say:    LDA #15
        STA CH
        LDA #11
        STA CV
        JSR text
        LDA #15
        STA CH
        LDA #13
        STA CV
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

init:   JSR SETNORM
        JSR HOME
        LDA COLOUR
        LDA #20
        STA bx
        LDA #16
        STA by
        LDA #1
        STA dx
        LDA #$FF        ; -1
        STA dy
        LDA #18
        STA px
        LDA #3
        STA lives
        LDA #0
        STA tone
        STA score
        STA score+1
        LDA #BRICKS
        STA left

        LDA #0
        STA tmp         ; row of bricks
wall:   LDA tmp
        CLC
        ADC #2
        STA CV
        LDA #2
        STA CH
        LDX tmp
        LDA evens,X     ; a space flipped with a dot pattern is a colour
        STA even
        LDA odds,X
        STA odd
        LDA rowstart,X
        CLC
        ADC #2
        TAX
        LDA #36
        STA count
wall1:  LDA #1
        STA bricks,X
        TXA             ; the pattern depends on the column, even or odd
        AND #1
        BEQ wall2
        LDA odd
        BNE wall3
wall2:  LDA even
wall3:  STA INVFLG
        LDA #SPACE
        JSR COUT
        INX
        DEC count
        BNE wall1
        INC tmp
        LDA tmp
        CMP #ROWS
        BNE wall

        JSR SETINV
        LDA #PADROW
        STA CV
        LDA px
        STA CH
        LDA #5
        JSR spaces
        JSR SETNORM
        JMP status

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

; moves two columns, drawing over the whole paddle and what it left
paddle: LDA pressed
        AND #KEY_A
        BEQ right
        LDA px
        BEQ right
        SEC
        SBC #2
        BCS pl1
        LDA #0
pl1:    TAX             ; new position
        LDA #PADROW
        STA CV
        STX CH
        JSR SETINV
        LDA #5
        JSR spaces
        JSR SETNORM
        LDA px          ; blank the columns it left
        STX px
        SEC
        SBC px
        JSR spaces
right:  LDA pressed
        AND #KEY_D
        BEQ still
        LDA px
        CMP #PADMAX
        BCS still
        CLC
        ADC #2
        CMP #PADMAX
        BCC pr1
        LDA #PADMAX
pr1:    TAX
        LDA #PADROW
        STA CV
        LDA px
        STA CH
        STX px
        TXA
        SEC
        SBC CH          ; columns to blank before the paddle
        JSR spaces
        JSR SETINV
        LDA #5
        JSR spaces
        JSR SETNORM
still:  RTS

; prints A spaces, A at least 1
spaces: STA count
sp1:    LDA #SPACE
        JSR COUT
        DEC count
        BNE sp1
        RTS

; --- the ball ---------------------------------------------------------------

erase:  LDA oy
        STA CV
        LDA ox
        STA CH
        LDA #SPACE
        JMP COUT

draw:   LDA by
        STA CV
        LDA bx
        STA CH
        LDA #GRAPHIC
        JSR COUT
        LDA #DOT
        JMP COUT

move:   LDA bx          ; side walls: -1 wraps round to 255
        CLC
        ADC dx
        CMP #40
        BCC mv1
        JSR flipx
        LDA #HITWALL
        STA tone
        LDA bx
        CLC
        ADC dx
mv1:    STA nx
        LDA by          ; the score line is the ceiling
        CLC
        ADC dy
        CMP #1
        BCS mv2
        JSR flipy
        LDA #HITWALL
        STA tone
        LDA by
        CLC
        ADC dy
mv2:    STA ny

        SEC             ; in the rows of bricks?
        SBC #2
        CMP #ROWS
        BCS mv3
        LDA bx          ; try the brick straight above or below first
        JSR strike
        BCS bounced
        LDA nx
        JSR strike
        BCS bounced

mv3:    LDA ny
        CMP #PADROW
        BNE place
        LDA nx
        SEC
        SBC px
        BCC place
        CMP #5
        BCS place
        JSR flipy
        LDA #HITPAD
        STA tone
        LDA #PADROW-1
        STA ny
place:  LDA nx
        STA bx
        LDA ny
        STA by
bounced:
        RTS             ; after a brick the ball stays where it was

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

; If there is a brick in column A of row ny, removes it and sets carry.
strike: STA tmp
        LDA ny
        SEC
        SBC #2
        TAX
        LDA rowstart,X
        CLC
        ADC tmp
        TAX
        LDA bricks,X
        BEQ none
        LDA #0
        STA bricks,X
        LDA ny
        STA CV
        LDA tmp
        STA CH
        LDA #SPACE
        JSR COUT
        DEC left
        LDA #HITBRICK
        STA tone
        SED
        LDA score
        CLC
        ADC #$10
        STA score
        LDA score+1
        ADC #0
        STA score+1
        CLD
        JSR flipy
        JSR status
        SEC
        RTS
none:   CLC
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

; --- text and time ----------------------------------------------------------

status: LDA #0
        STA CH
        STA CV
        LDX #msg_score-messages
        JSR text
        LDA score+1
        JSR hex
        LDA score
        JSR hex
        LDX #msg_lives-messages
        JSR text
        LDA lives
        ORA #'0'+128
        JMP COUT

; the two digits of a BCD byte
hex:    PHA
        LSR
        LSR
        LSR
        LSR
        ORA #'0'+128
        JSR COUT
        PLA
        AND #15
        ORA #'0'+128
        JMP COUT

; the text at messages+X, up to its 0
text:   LDA messages,X
        BEQ text1
        ORA #128
        STX letter
        JSR COUT
        LDX letter
        INX
        BNE text
text1:  RTS

wait:   LDX #DELAY
        LDY #0
wait1:  DEY
        BNE wait1
        DEX
        BNE wait1
        RTS

; --- data -------------------------------------------------------------------

rowstart: .byte 0, 40, 80, 120, 160
; orange, purple, green, blue, white, for even and odd byte columns
evens:    .byte $AA, $55, $2A, $D5, $7F
odds:     .byte $D5, $2A, $55, $AA, $7F

messages:
msg_score: .byte 'S','C','O','R','E',':',' ',0
msg_lives: .byte ' ',' ','L','I','V','E','S',':',' ',0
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
ox:     .res 1
oy:     .res 1
pressed: .res 1
count:  .res 1
tmp:    .res 1
letter: .res 1
tone:   .res 1          ; the pitch to play, or 0
pitch:  .res 1
even:   .res 1
odd:    .res 1
bricks: .res ROWS*40

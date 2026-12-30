; The ROM routines behind mpf2.h.

        .export         _mpf_cout, _mpf_rdkey, _mpf_getln, _mpf_clrscr, _mpf_wait

COUT    = $FDED         ; print A, a screen code
RDKEY   = $FD0C         ; wait for a key, showing the cursor
GETLN1  = $FD6F         ; read a line into $200, X = its length
HOME    = $FC58         ; clear the screen
WAIT    = $FCA8         ; delay set by A

_mpf_cout       = COUT
_mpf_clrscr     = HOME
_mpf_wait       = WAIT

_mpf_rdkey:
        jsr     RDKEY
        ldx     #0
        rts

_mpf_getln:
        jsr     GETLN1
        txa
        ldx     #0
        rts

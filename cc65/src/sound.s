;  mpf_beep: flips the speaker, with a delay between that sets the pitch.

        .export         _mpf_beep
        .import         popa
        .include        "zeropage.inc"

SPEAKER = $C030

_mpf_beep:
        sta     tmp1            ; pitch
        jsr     popa            ; flips
        tax
flip:   lda     SPEAKER
        ldy     tmp1
wait:   dey
        bne     wait
        dex
        bne     flip
        rts

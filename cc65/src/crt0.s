; Startup for cc65 programs on the MPF-II. It is linked first, so the program
; starts at its load address.
;
; The C runtime takes zero page bytes that belong to BASIC and does not put them
; back. So there is no way back: when main returns, the machine waits for Reset.

        .export         _exit
        .export         __STARTUP__ : absolute = 1
        .import         initlib, donelib, zerobss, callmain
        .import         __STACKSTART__
        .include        "zeropage.inc"

        .segment        "STARTUP"

        cld
        lda     #<__STACKSTART__
        sta     sp
        lda     #>__STACKSTART__
        sta     sp+1
        jsr     zerobss
        jsr     initlib
        jsr     callmain

_exit:  jsr     donelib
halt:   jmp     halt

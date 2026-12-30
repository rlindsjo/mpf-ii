/*
 * The MPF-II for C programs built with cc65. printf, getchar, fgets and the rest
 * of stdio work; this is what else the machine offers.
 */
#ifndef MPF2_H
#define MPF2_H

#define MPF_BYTE(address) (*(volatile unsigned char*) (address))

/* --- text ---------------------------------------------------------------- */

#define MPF_CURSOR_X MPF_BYTE(0x24)     /* column, 0 to 39 */
#define MPF_CURSOR_Y MPF_BYTE(0x25)     /* row, 0 to 23 */
#define MPF_INVERSE  MPF_BYTE(0x32)     /* the ROM flips glyph rows with this */

#define mpf_gotoxy(x, y) (MPF_CURSOR_X = (x), MPF_CURSOR_Y = (y))
#define mpf_revers(on)   (MPF_INVERSE = (on) ? 0x7F : 0x00)

/* Prints an ASCII character, folded to what the machine has. */
void __fastcall__ mpf_putc(char c);
/* Prints a screen code as it is, through the ROM. */
void __fastcall__ mpf_cout(unsigned char code);
/* Clears the screen. Takes about a second. */
void mpf_clrscr(void);

/* --- keyboard ------------------------------------------------------------ */

/* Waits for a key and returns its code with the high bit set. */
unsigned char mpf_rdkey(void);
/* Reads a line into $200 (high bits set) and returns its length. */
unsigned char mpf_getln(void);

/*
 * The keys held down in the rows of the mask, without waiting; see
 * docs/hardware.md for the matrix.
 */
#define mpf_keys(rows) (MPF_BYTE(0xC000) = (rows), MPF_BYTE(0xC010))

/* --- screen, sound and time ---------------------------------------------- */

#define MPF_SCREEN ((unsigned char*) 0x2000)    /* 280 by 192 dots */

/* Reading these switches them. The value is the floating bus, where present. */
#define MPF_COLOUR  MPF_BYTE(0xC050)
#define MPF_MONO    MPF_BYTE(0xC051)
#define MPF_SPEAKER MPF_BYTE(0xC030)

/*
 * Flips the speaker that many times, waiting about 5 * pitch cycles between:
 * a higher pitch value sounds lower. 0 means 256 for either.
 */
void __fastcall__ mpf_beep(unsigned char flips, unsigned char pitch);

/* The ROM's delay: (26 + 27a + 5a*a) / 2 cycles of about 1 microsecond. */
void __fastcall__ mpf_wait(unsigned char a);

#endif

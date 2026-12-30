/* What the games that draw their own dots share. */
#ifndef HIRES_H
#define HIRES_H

/* The start of each of the 192 screen lines. */
extern unsigned char* hires_line[192];

/* Fills the table, shows colour and clears the screen. */
void hires_init(void);

/* One character from the ROM's font in byte column x, lines y to y + 7. */
void hires_char(unsigned char x, unsigned char y, char c);

void hires_text(unsigned char x, unsigned char y, const char* text);

/* The last "digits" decimal digits of a number. */
void hires_number(unsigned char x, unsigned char y, unsigned int number, unsigned char digits);

#endif

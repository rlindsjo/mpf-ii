#include <mpf2.h>
#include <string.h>

#include "hires.h"

#define FONT ((const unsigned char*) 0xF200)   /* 8 bytes a character, from @ */

unsigned char* hires_line[192];

void hires_init(void)
{
    unsigned char y;

    for (y = 0; y < 192; ++y) {
        hires_line[y] = MPF_SCREEN + (y & 7) * 0x400
                + ((y >> 3) & 7) * 0x80 + (y >> 6) * 0x28;
    }
    MPF_COLOUR;
    memset(MPF_SCREEN, 0, 0x2000);
}

void hires_char(unsigned char x, unsigned char y, char c)
{
    const unsigned char* glyph = FONT + (c & 0x3F) * 8;
    unsigned char row;

    for (row = 0; row < 8; ++row) {
        /* A lone dot would take a colour, so each is doubled and stays white. */
        hires_line[y + row][x] = (glyph[row] | (glyph[row] << 1)) & 0x7F;
    }
}

void hires_text(unsigned char x, unsigned char y, const char* text)
{
    while (*text) {
        hires_char(x++, y, *text++);
    }
}

void hires_number(unsigned char x, unsigned char y, unsigned int number, unsigned char digits)
{
    while (digits) {
        hires_char(x + --digits, y, '0' + number % 10);
        number /= 10;
    }
}

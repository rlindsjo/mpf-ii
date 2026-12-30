#include <mpf2.h>

/*
 * The MPF-II has 64 characters: ASCII $20 to $5F, sent with the high bit set.
 * Lower case becomes upper case, and what it lacks becomes a question mark.
 */
void __fastcall__ mpf_putc(char c)
{
    if (c == '\n') {
        c = '\r';
    } else if (c >= 'a' && c <= 'z') {
        c -= 'a' - 'A';
    } else if ((unsigned char) c > '_') {
        c = '?';
    }
    mpf_cout((unsigned char) c | 0x80);
}

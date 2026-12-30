/* What stdio output (printf, puts, putchar) ends up calling. */

#include <mpf2.h>
#include <unistd.h>

int __fastcall__ write(int fd, const void* buf, unsigned count)
{
    const char* from = buf;
    unsigned left;

    (void) fd; /* there is only the screen */
    for (left = count; left != 0; --left) {
        mpf_putc(*from++);
    }
    return count;
}

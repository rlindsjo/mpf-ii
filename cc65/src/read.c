/*
 * What stdio input (getchar, fgets, scanf) ends up calling. A line is typed and
 * edited with the ROM's own input routine, then handed out as it is asked for.
 */

#include <mpf2.h>
#include <unistd.h>

#define LINE ((const char*) 0x0200)

static char buffer[256];
static unsigned int length;
static unsigned int taken;

int __fastcall__ read(int fd, void* buf, unsigned count)
{
    char* to = buf;
    unsigned int done = 0;

    (void) fd; /* there is only the keyboard */
    if (count == 0) {
        return 0;
    }
    if (taken == length) {
        length = mpf_getln();
        for (taken = 0; taken < length; ++taken) {
            buffer[taken] = LINE[taken] & 0x7F;
        }
        buffer[length++] = '\n';
        taken = 0;
    }
    while (done < count && taken < length) {
        to[done++] = buffer[taken++];
    }
    return done;
}

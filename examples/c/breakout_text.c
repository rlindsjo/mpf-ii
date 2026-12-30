/*
 * Breakout in C with the ROM's text routines, as breakout_text.asm. A and D, or
 * the left and right arrows, move the paddle.
 */

#include <mpf2.h>

#define ROWS    5           /* rows of bricks, screen rows 2 to 6 */
#define WIDTH   36          /* bricks in a row, from column 2 */
#define PADROW  22
#define PADDLE  5
#define PADMAX  35
#define SPEED   135         /* raise to slow the game down */
#define HITWALL  150        /* pitches of mpf_beep: higher is lower */
#define HITPAD   100
#define HITBRICK 60

#define SPACE   0xA0        /* screen codes have the high bit set */
#define GRAPHIC 0xF2        /* the next one is from the graphic set */
#define DOT     0xDE

/* orange, purple, green, blue, white, for even and odd columns */
static const unsigned char evens[ROWS] = {0xAA, 0x55, 0x2A, 0xD5, 0x7F};
static const unsigned char odds[ROWS] = {0xD5, 0x2A, 0x55, 0xAA, 0x7F};

/* Not static, so that the tests can find them. */
unsigned char bricks[ROWS][40];
unsigned char px, bx, by, lives, left;
signed char dx, dy;
unsigned int score;
static unsigned char tone;          /* the pitch to play, or 0 */

static void text(unsigned char x, unsigned char y, const char* s)
{
    mpf_gotoxy(x, y);
    while (*s) {
        mpf_putc(*s++);
    }
}

static void number(unsigned int n, unsigned char digits)
{
    static char shown[5];
    unsigned char i;

    for (i = digits; i != 0; --i) {
        shown[i - 1] = '0' + n % 10;
        n /= 10;
    }
    for (i = 0; i < digits; ++i) {
        mpf_putc(shown[i]);
    }
}

static void status(void)
{
    text(0, 0, "SCORE: ");
    number(score, 4);
    text(13, 0, "LIVES: ");
    number(lives, 1);
}

static void cell(unsigned char x, unsigned char y, unsigned char code)
{
    mpf_gotoxy(x, y);
    mpf_cout(code);
}

static void paddle_cell(unsigned char x)
{
    mpf_revers(1);
    cell(x, PADROW, SPACE);
    mpf_revers(0);
}

/* Only the columns that change are printed, so the paddle does not flicker. */
static void move_paddle(unsigned char to)
{
    unsigned char x;

    for (x = px; x < px + PADDLE; ++x) {
        if (x < to || x >= to + PADDLE) {
            cell(x, PADROW, SPACE);
        }
    }
    for (x = to; x < to + PADDLE; ++x) {
        if (x < px || x >= px + PADDLE) {
            paddle_cell(x);
        }
    }
    px = to;
}

static void paddle(void)
{
    unsigned char pressed = mpf_keys(2);
    unsigned char go_left = pressed & 32;       /* A */
    unsigned char go_right = pressed & 8;       /* D */

    go_left |= mpf_keys(8) & 1;                 /* and the arrows */
    go_right |= mpf_keys(16) & 1;
    if (go_left) {
        move_paddle(px >= 2 ? px - 2 : 0);
    }
    if (go_right) {
        move_paddle(px <= PADMAX - 2 ? px + 2 : PADMAX);
    }
}

static void draw_ball(void)
{
    mpf_gotoxy(bx, by);
    mpf_cout(GRAPHIC);
    mpf_cout(DOT);
}

/* Removes the brick in column x of screen row y, if there is one. */
static unsigned char strike(unsigned char x, unsigned char y)
{
    if (y < 2 || y >= 2 + ROWS || !bricks[y - 2][x]) {
        return 0;
    }
    bricks[y - 2][x] = 0;
    cell(x, y, SPACE);
    --left;
    score += 10;
    tone = HITBRICK;
    dy = -dy;
    status();
    return 1;
}

static void move(void)
{
    unsigned char nx = bx + dx;
    unsigned char ny;

    if (nx >= 40) {                             /* -1 wraps round to 255 */
        tone = HITWALL;
        dx = -dx;
        nx = bx + dx;
    }
    ny = by + dy;
    if (ny < 1) {                               /* the score line is the ceiling */
        tone = HITWALL;
        dy = -dy;
        ny = by + dy;
    }
    /* A brick straight above or below first; after one the ball stays. */
    if (strike(bx, ny) || strike(nx, ny)) {
        return;
    }
    if (ny == PADROW && nx >= px && nx < px + PADDLE) {
        tone = HITPAD;
        dy = -dy;
        ny = PADROW - 1;
    }
    bx = nx;
    by = ny;
}

static void init(void)
{
    unsigned char row, x;

    mpf_revers(0);
    mpf_clrscr();
    MPF_COLOUR;
    bx = 20;
    by = 16;
    dx = 1;
    dy = -1;
    px = 18;
    lives = 3;
    score = 0;
    left = ROWS * WIDTH;

    for (row = 0; row < ROWS; ++row) {
        mpf_gotoxy(2, row + 2);
        for (x = 2; x < 2 + WIDTH; ++x) {
            bricks[row][x] = 1;
            /* A space flipped with a dot pattern is a colour. */
            MPF_INVERSE = x & 1 ? odds[row] : evens[row];
            mpf_cout(SPACE);
        }
    }
    mpf_revers(0);
    for (x = px; x < px + PADDLE; ++x) {
        paddle_cell(x);
    }
    status();
}

static void play(void)
{
    unsigned char old_x, old_y;

    init();
    while (left) {
        paddle();
        old_x = bx;
        old_y = by;
        move();
        if (by < 23) {
            draw_ball();        /* the new ball before erasing the old: no flicker */
            if (old_x != bx || old_y != by) {
                cell(old_x, old_y, SPACE);
            }
        } else {
            cell(old_x, old_y, SPACE);
            --lives;
            status();
            mpf_beep(100, 255);
            if (!lives) {
                text(15, 11, "GAME OVER");
                return;
            }
            bx = px + 2;        /* serve again from the paddle */
            by = 21;
            dx = 1;
            dy = -1;
            draw_ball();
        }
        if (tone) {
            mpf_beep(14, tone);
            tone = 0;
        }
        mpf_wait(SPEED);
    }
    text(15, 11, "YOU WIN!");
}

int main(void)
{
    for (;;) {
        play();
        text(15, 13, "PRESS SPACE");
        /* Let go first, in case Space was already down. */
        while (mpf_keys(4) & 1) {
        }
        while (!(mpf_keys(4) & 1)) {
        }
    }
    return 0;
}

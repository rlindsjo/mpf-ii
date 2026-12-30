/*
 * Breakout in C drawing its own dots, as breakout.asm. A and D, or the left and
 * right arrows, move the paddle.
 *
 * Where the machine has the floating bus it draws in step with the television;
 * where it does not, it notices and times itself with a delay instead.
 */

#include <mpf2.h>
#include <string.h>

#include "hires.h"

#define LEFT    2           /* first byte column of the field */
#define BALL    5           /* size in dots */
#define XMAX    (252 - BALL)
#define TOP     10          /* the ball bounces here */
#define PADY    176         /* top of the paddle */
#define PADW    35
#define PADMAX  (252 - PADW)
#define PADSTEP 4
#define ROWS    5           /* rows of bricks, 8 lines each */
#define COLS    18          /* bricks in a row, 14 dots each */
#define WALLY   16          /* top of the first row */
#define SPEED   75          /* raise to slow the game down, without floating bus */
#define HITWALL  150        /* pitches of mpf_beep: higher is lower */
#define HITPAD   100
#define HITBRICK 60
#define MARK    0x80        /* lights no dot, and nothing else on the screen is it */

static const unsigned char shape[BALL] = {0x0E, 0x1F, 0x1F, 0x1F, 0x0E};
/* orange, purple, green, blue, white: the two bytes of a brick */
static const unsigned char left_dots[ROWS] = {0xAA, 0x54, 0x2A, 0xD4, 0x7E};
static const unsigned char right_dots[ROWS] = {0x95, 0x2A, 0x15, 0xAA, 0x3F};
static const signed char angle[] = {-3, -2, 1, 2, 3};

/* Dividing by 7 is slow, so look it up: byte column and dot of each position. */
static unsigned char div7[256], mod7[256];
/* The ball shifted to each of the 7 dot positions, over two bytes. */
static unsigned char ball_lo[7][BALL], ball_hi[7][BALL];

/* Not static, so that the tests can find them. */
unsigned char bricks[ROWS][COLS];
unsigned char px, bx, by, lives, left, synced;
signed char dx, dy;
unsigned int score;

/* What move() has worked out, for play() to show. */
static unsigned char next_x, next_y, hit, hit_row, hit_number;
static unsigned char tone;          /* the pitch to play, or 0 */

static void tables(void)
{
    unsigned char x = 0, column = 0, dot = 0, row;
    unsigned int shifted;

    do {
        div7[x] = column;
        mod7[x] = dot;
        if (++dot == 7) {
            dot = 0;
            ++column;
        }
    } while (++x);

    for (dot = 0; dot < 7; ++dot) {
        for (row = 0; row < BALL; ++row) {
            shifted = (unsigned int) shape[row] << dot;
            ball_lo[dot][row] = shifted & 0x7F;     /* a byte holds 7 dots */
            ball_hi[dot][row] = shifted >> 7;
        }
    }
}

/* EORs the ball into the screen, so a second call takes it away again. */
static void ball(void)
{
    const unsigned char* lo = ball_lo[mod7[bx]];
    const unsigned char* hi = ball_hi[mod7[bx]];
    unsigned char column = LEFT + div7[bx];
    unsigned char row;
    unsigned char* to;

    for (row = 0; row < BALL; ++row) {
        to = hires_line[by + row] + column;
        to[0] ^= lo[row];
        to[1] ^= hi[row];
    }
}

/* One line of the field with the paddle in it, copied to six lines. */
static void draw_paddle(void)
{
    static unsigned char line[36];
    unsigned char column = div7[px];
    unsigned char dot = mod7[px];
    unsigned char y;

    memset(line, 0, sizeof line);
    line[column] = (0x7F << dot) & 0x7F;
    memset(line + column + 1, 0x7F, 4);
    if (dot) {
        line[column + 5] = (1 << dot) - 1;
    }
    for (y = PADY; y < PADY + 6; ++y) {
        memcpy(hires_line[y] + LEFT, line, sizeof line);
    }
}

static void status(void)
{
    hires_text(2, 0, "SCORE ");
    hires_number(8, 0, score, 4);
    hires_text(30, 0, "LIVES ");
    hires_number(36, 0, lives, 1);
}

static void draw_brick(unsigned char row, unsigned char number, unsigned char solid)
{
    unsigned char column = LEFT + number * 2;
    unsigned char y = WALLY + 1 + row * 8;      /* leaving a gap above */
    unsigned char* to;
    unsigned char i;

    for (i = 0; i < 6; ++i) {
        to = hires_line[y + i] + column;
        to[0] = solid ? left_dots[row] : 0;
        to[1] = solid ? right_dots[row] : 0;
    }
}

/* Takes the brick at x, y out of the wall, if there is one. */
static unsigned char strike(unsigned char x, unsigned char y)
{
    unsigned char row, number;

    y -= WALLY;                                 /* above the wall wraps round */
    if (y >= ROWS * 8) {
        return 0;
    }
    row = y >> 3;
    number = div7[x] >> 1;                      /* two bytes to a brick */
    if (!bricks[row][number]) {
        return 0;
    }
    bricks[row][number] = 0;
    --left;
    score += 10;
    hit = 1;                                    /* to be erased from the screen */
    tone = HITBRICK;
    hit_row = row;
    hit_number = number;
    return 1;
}

/* A new ball, on its way up from the paddle. */
static void serve(void)
{
    bx = px + 15;
    by = 160;
    dx = 2;
    dy = -2;
}

/*
 * Works out the next position without drawing anything: this takes long, and the
 * ball shows meanwhile.
 */
static void move(void)
{
    unsigned char nx, ny, edge_x, edge_y;
    int offset;

    hit = 0;
    nx = bx + dx;
    if (nx > XMAX) {                            /* below 0 wraps round */
        tone = HITWALL;
        dx = -dx;
        nx = bx + dx;
    }
    ny = by + dy;
    if (ny < TOP) {
        tone = HITWALL;
        dy = -dy;
        ny = by + dy;
    }

    /* The leading edge up or down, then the one to the side, then the corner. */
    edge_y = dy < 0 ? ny : ny + BALL - 1;
    edge_x = dx < 0 ? nx : nx + BALL - 1;
    if (strike(nx + BALL / 2, edge_y)) {
        dy = -dy;
        ny = by;
    } else if (strike(edge_x, ny + BALL / 2)) {
        dx = -dx;
        nx = bx;
    } else if (strike(edge_x, edge_y)) {
        dy = -dy;
        ny = by;
    }

    /* The paddle only catches a falling ball; where it lands decides the angle. */
    if (dy > 0 && ny >= PADY - BALL + 1 && ny < PADY - BALL + 5) {
        offset = (int) nx + BALL - 1 - px;
        if (offset >= 0 && offset < PADW + BALL - 1) {
            dx = angle[offset >> 3];
            tone = HITPAD;
            dy = -dy;
            ny = PADY - BALL;
        }
    }
    next_x = nx;
    next_y = ny;
}

/*
 * Waits until the beam is at the last line. Gives up for good if it has not been
 * seen in longer than a picture takes.
 */
static void sync(void)
{
    static unsigned char inner, outer;

    if (!synced) {
        return;
    }
    outer = 8;
    inner = 0;
    do {
        do {
            if (MPF_COLOUR == MARK) {
                return;
            }
        } while (--inner);
    } while (--outer);
    synced = 0;
}

static void pause(void)
{
    unsigned char i;

    for (i = 0; i < 60; ++i) {
        mpf_wait(SPEED);
    }
}

static void init(void)
{
    unsigned char row, number, y;

    hires_init();
    tables();
    lives = 3;
    score = 0;
    left = ROWS * COLS;
    px = 108;
    synced = 1;                                 /* until it turns out otherwise */

    memset(hires_line[8] + 1, 0x7F, 38);        /* the ceiling */
    for (y = 9; y < 192; ++y) {                 /* the walls */
        hires_line[y][1] = 0x60;
        hires_line[y][38] = 0x03;
    }
    memset(hires_line[191] + LEFT, MARK, 36);

    for (row = 0; row < ROWS; ++row) {
        for (number = 0; number < COLS; ++number) {
            bricks[row][number] = 1;
            draw_brick(row, number, 1);
        }
    }
    status();
    draw_paddle();
    serve();
    ball();
    pause();
}

static void move_paddle(unsigned char go_left, unsigned char go_right)
{
    if (go_left) {
        px = px >= PADSTEP ? px - PADSTEP : 0;
    }
    if (go_right) {
        px = px < PADMAX - PADSTEP ? px + PADSTEP : PADMAX;
    }
}

/*
 * Shows what move() worked out. The ball is off the screen for as little as
 * possible: the paddle is drawn while the ball shows, unless the ball is down
 * among its lines.
 */
static void show(unsigned char redraw)
{
    unsigned char low = by > PADY - BALL || next_y > PADY - BALL;

    ball();                                     /* take it away */
    if (redraw && low) {
        draw_paddle();
    }
    if (hit) {
        draw_brick(hit_row, hit_number, 0);
    }
    bx = next_x;
    by = next_y;
    ball();
    if (redraw && !low) {
        draw_paddle();
    }
    if (hit) {
        status();
    }
    if (tone) {                     /* with the ball back on the screen */
        mpf_beep(14, tone);
        tone = 0;
    }
}

static void play(void)
{
    unsigned char go_left, go_right, redraw;

    init();
    move();
    redraw = 0;
    while (left) {
        sync();                     /* draw first, while the beam is elsewhere */
        show(redraw);
        if (!synced) {
            mpf_wait(SPEED);
        }

        go_left = mpf_keys(2) & 32;             /* A */
        go_right = mpf_keys(2) & 8;             /* D */
        go_left |= mpf_keys(8) & 1;             /* and the arrows */
        go_right |= mpf_keys(16) & 1;
        redraw = go_left || go_right;
        move_paddle(go_left, go_right);
        move();

        if (next_y >= 185) {
            ball();
            --lives;
            status();
            mpf_beep(100, 255);
            if (!lives) {
                hires_text(15, 96, "GAME OVER");
                return;
            }
            serve();
            draw_paddle();
            ball();
            pause();
            move();
            redraw = 0;
        }
    }
    show(redraw);                               /* the last brick */
    hires_text(15, 96, "YOU WIN!");
}

int main(void)
{
    for (;;) {
        play();
        hires_text(15, 112, "PRESS SPACE");
        /* Let go first, in case Space was already down. */
        while (mpf_keys(4) & 1) {
        }
        while (!(mpf_keys(4) & 1)) {
        }
    }
    return 0;
}

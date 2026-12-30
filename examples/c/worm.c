/*
 * Worm in C, as worm.asm. Steer with W, A, S and D or the arrow keys. Eating a
 * fruit makes the worm longer and quicker; running into a wall or itself ends
 * the game.
 *
 * The board is 40 by 24 cells of one byte column and 8 lines each. A cell of the
 * worm holds the direction to the next one towards the head, so the tail can
 * follow without any other list.
 */

#include <mpf2.h>

#include "hires.h"

#define COLS    40
#define ROWS    24
#define TOPWALL 1           /* row 0 is for the score */

#define EMPTY   0
#define UP      1           /* the directions, also what a worm cell holds */
#define RIGHT   2
#define DOWN    3
#define LEFT    4
#define WALL    5
#define FRUIT   6

#define GROWTH  3           /* cells for each fruit */
#define SLOWEST 90          /* time between steps at the start, about 1/8 second */
#define FASTEST 40
#define QUICKER 2           /* less for each fruit */

/* The shapes, in the order of the table below. */
#define HEAD_SHAPE  1
#define BODY_SHAPE  2
#define WALL_SHAPE  3
#define FRUIT_SHAPE 4

/*
 * Colour is a dot in every other place, at odd or even positions of the screen,
 * so each shape differs between even and odd columns. Bit 7 picks the colours.
 */
static const unsigned char shapes[5][2][8] = {
    {{0}, {0}},
    {{0, 0x3E, 0x7F, 0x7F, 0x7F, 0x7F, 0x3E, 0},                /* head: white */
     {0, 0x3E, 0x7F, 0x7F, 0x7F, 0x7F, 0x3E, 0}},
    {{0, 0x2A, 0x2A, 0x2A, 0x2A, 0x2A, 0x2A, 0},                /* body: green */
     {0, 0x55, 0x55, 0x55, 0x55, 0x55, 0x55, 0}},
    {{0xD5, 0xD5, 0xD5, 0xD5, 0xD5, 0xD5, 0xD5, 0xD5},          /* wall: blue */
     {0xAA, 0xAA, 0xAA, 0xAA, 0xAA, 0xAA, 0xAA, 0xAA}},
    {{0, 0x88, 0xAA, 0xAA, 0xAA, 0xAA, 0x88, 0},                /* fruit: orange */
     {0, 0x94, 0xD5, 0xD5, 0xD5, 0xD5, 0x94, 0}},
};

/* For each direction the arrow and the letter: a row to select and its bit. */
static const unsigned char key_row[8] = {64, 4, 16, 2, 32, 2, 8, 2};
static const unsigned char key_bit[8] = {1, 16, 1, 8, 1, 16, 1, 32};
static const unsigned char key_dir[8] = {UP, UP, RIGHT, RIGHT, DOWN, DOWN, LEFT, LEFT};

/* Not static, so that the tests can find them. */
unsigned char grid[ROWS][COLS];
unsigned char headx, heady, tailx, taily, fruitx, fruity;
unsigned char want, dir, dead, grow, delay;
unsigned int score;

static unsigned char last;          /* the direction of the step before */
static unsigned int seed = 0xC35A;

/* A shape leaves the top and bottom line of its cell blank; joins fills them. */
#define JOIN_TOP    1
#define JOIN_BOTTOM 2

static void draw(unsigned char x, unsigned char y, unsigned char shape, unsigned char joins)
{
    const unsigned char* from = shapes[shape][x & 1];
    unsigned char top = y * 8;
    unsigned char i;

    for (i = 0; i < 8; ++i) {
        hires_line[top + i][x] = from[i];
    }
    if (joins & JOIN_TOP) {
        hires_line[top][x] = from[1];
    }
    if (joins & JOIN_BOTTOM) {
        hires_line[top + 7][x] = from[6];
    }
}

/* A 16 bit shift register; returns its low byte. */
static unsigned char random_byte(void)
{
    unsigned char carry = seed & 1;

    seed >>= 1;
    if (carry) {
        seed ^= 0xB400;
    }
    if (!seed) {
        ++seed;                     /* it would stay 0 for ever */
    }
    return seed;
}

static void status(void)
{
    hires_text(2, 0, "SCORE ");
    hires_number(8, 0, score, 4);
}

/* A fruit on a free cell: the first from a random place on. */
static void fruit(void)
{
    unsigned char x, y;
    unsigned int tries;

    do {
        x = random_byte() & 63;
    } while (x >= COLS);
    do {
        y = random_byte() & 31;
    } while (y >= ROWS);

    for (tries = COLS * ROWS; tries; --tries) {
        if (y && !grid[y][x]) {     /* not on the score */
            grid[y][x] = FRUIT;
            fruitx = x;
            fruity = y;
            draw(x, y, FRUIT_SHAPE, 0);
            return;
        }
        if (++x == COLS) {
            x = 0;
            if (++y == ROWS) {
                y = 0;
            }
        }
    }
}

static unsigned char opposite(unsigned char direction)
{
    return ((direction - 1) ^ 2) + 1;
}

/* "want" becomes the direction of a key held down, unless that is straight back. */
static void keys(void)
{
    unsigned char i;

    for (i = 0; i < 8; ++i) {
        if ((mpf_keys(key_row[i]) & key_bit[i]) && opposite(key_dir[i]) != dir) {
            want = key_dir[i];
        }
    }
}

/* The time between two steps, watching the keys all along. */
static void wait(void)
{
    unsigned char i;

    for (i = delay; i; --i) {
        keys();                 /* which takes long enough by itself */
    }
}

static void advance(unsigned char* x, unsigned char* y, unsigned char direction)
{
    switch (direction) {
    case UP:    --*y; break;
    case RIGHT: ++*x; break;
    case DOWN:  ++*y; break;
    default:    --*x; break;
    }
}

/* The worm's head moves into its new cell, joined to where it came from. */
static void enter(void)
{
    unsigned char joins = 0;

    grid[heady][headx] = dir;
    last = dir;
    if (dir == DOWN) {
        joins = JOIN_TOP;
    } else if (dir == UP) {
        joins = JOIN_BOTTOM;
    }
    draw(headx, heady, HEAD_SHAPE, joins);
}

static void init(void)
{
    unsigned char x, y;

    hires_init();
    want = dir = dead = last = 0;
    score = 0;
    grow = GROWTH;
    delay = SLOWEST;

    for (y = 0; y < ROWS; ++y) {
        for (x = 0; x < COLS; ++x) {
            if (y >= TOPWALL && (y == TOPWALL || y == ROWS - 1 || x == 0 || x == COLS - 1)) {
                grid[y][x] = WALL;
                draw(x, y, WALL_SHAPE, 0);
            } else {
                grid[y][x] = EMPTY;
            }
        }
    }
    headx = tailx = COLS / 2;
    heady = taily = ROWS / 2;
    grid[heady][headx] = UP;
    draw(headx, heady, HEAD_SHAPE, 0);
    status();
}

/* One step of the worm. Returns 0 when it runs into something. */
static unsigned char step(void)
{
    unsigned char joins = 0;
    unsigned char there, came;

    wait();
    dir = want;

    /* The head's cell now leads on to the next one, and looks like the body. */
    grid[heady][headx] = dir;
    if (dir == UP || last == DOWN) {
        joins = JOIN_TOP;
    }
    if (dir == DOWN || last == UP) {
        joins |= JOIN_BOTTOM;
    }
    draw(headx, heady, BODY_SHAPE, joins);

    if (grow) {                     /* the tail moves unless the worm is growing */
        --grow;
    } else {
        came = grid[taily][tailx];
        grid[taily][tailx] = EMPTY;
        draw(tailx, taily, EMPTY, 0);
        advance(&tailx, &taily, came);
    }

    advance(&headx, &heady, dir);
    there = grid[heady][headx];
    if (there != EMPTY && there != FRUIT) {
        return 0;                   /* a wall, or the worm itself */
    }
    enter();
    if (there == FRUIT) {
        grow += GROWTH;
        score += 10;
        status();
        mpf_beep(24, 90);           /* two rising notes */
        mpf_beep(36, 60);
        if (delay > FASTEST) {
            delay -= QUICKER;
        }
        fruit();
    }
    return 1;
}

int main(void)
{
    for (;;) {
        init();
        do {                        /* how long this takes makes every game different */
            random_byte();
            keys();
        } while (!want);
        dir = want;
        fruit();

        while (step()) {
        }
        dead = 1;
        mpf_beep(60, 150);          /* three falling ones */
        mpf_beep(50, 200);
        mpf_beep(80, 255);
        hires_text(15, 88, "GAME OVER");
        hires_text(15, 104, "PRESS SPACE");

        /* Let go first, in case Space was already down. */
        while (mpf_keys(4) & 1) {
        }
        while (!(mpf_keys(4) & 1)) {
        }
    }
    return 0;
}

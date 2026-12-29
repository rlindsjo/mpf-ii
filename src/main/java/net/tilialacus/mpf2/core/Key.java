package net.tilialacus.mpf2.core;

/**
 * The MPF-II keys and their matrix positions: the row is the bit written to
 * $C000, the column the bit read back from $C010. Reset is not part of the
 * matrix.
 */
public enum Key {
    SHIFT(0, 0), B(0, 1), V(0, 2), C(0, 3), X(0, 4), Z(0, 5),
    G(1, 1), F(1, 2), D(1, 3), S(1, 4), A(1, 5),
    SPACE(2, 0), T(2, 1), R(2, 2), E(2, 3), W(2, 4), Q(2, 5),
    LEFT(3, 0), DIGIT_5(3, 1), DIGIT_4(3, 2), DIGIT_3(3, 3), DIGIT_2(3, 4), DIGIT_1(3, 5),
    RIGHT(4, 0), DIGIT_6(4, 1), DIGIT_7(4, 2), DIGIT_8(4, 3), DIGIT_9(4, 4), DIGIT_0(4, 5),
    DOWN(5, 0), Y(5, 1), U(5, 2), I(5, 3), O(5, 4), P(5, 5),
    UP(6, 0), H(6, 1), J(6, 2), K(6, 3), L(6, 4), COLON(6, 5),
    RETURN(7, 0), N(7, 1), M(7, 2), COMMA(7, 3), PERIOD(7, 4), SLASH(7, 5),
    CONTROL(8, 0);

    final int row;
    final int column;

    Key(int row, int column) {
        this.row = row;
        this.column = column;
    }
}

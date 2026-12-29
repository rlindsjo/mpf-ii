# mpf-ii

A simulator for the Multitech Micro-Professor II, written in Java.

## Build

Requires JDK 21 or newer.

    ./gradlew build
    ./gradlew run    # boots the ROM, or shows a test pattern without it

To also run Klaus Dormann's 6502 functional test, put
[`6502_functional_test.bin`](https://github.com/Klaus2m5/6502_65C02_functional_tests)
in `src/test/resources`. Without it that test is skipped.

## Layout

- `net.tilialacus.mpf2.core` – machine logic, no UI dependencies
- `net.tilialacus.mpf2.app` – Swing presentation and input

## ROM

The system ROM is not included. See `src/main/resources/roms/README.md`.

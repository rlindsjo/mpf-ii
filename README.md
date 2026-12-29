# mpf-ii

A simulator for the Multitech Micro-Professor II, written in Java.

## Build

Requires JDK 21 or newer.

    ./gradlew build
    ./gradlew run    # shows a test pattern; there is no CPU yet

## Layout

- `net.tilialacus.mpf2.core` – machine logic, no UI dependencies
- `net.tilialacus.mpf2.app` – Swing presentation and input

## ROM

The system ROM is not included. See `src/main/resources/roms/README.md`.

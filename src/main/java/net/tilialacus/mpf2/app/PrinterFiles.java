package net.tilialacus.mpf2.app;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import javax.imageio.ImageIO;

import net.tilialacus.mpf2.core.PrinterPaper;

/**
 * The paper as two files: {@code printer.txt} with the text and
 * {@code printer.png} with the dots. Both grow like a roll of paper, also from
 * one run to the next; delete them to tear it off.
 */
final class PrinterFiles {

    private static final int DOTS = PrinterPaper.LINE_BYTES * 7;
    /** Each printed dot is this many pixels square. */
    static final int SCALE = 2;

    private final PrinterPaper paper;
    private final Path text;
    private final Path picture;

    PrinterFiles(PrinterPaper paper, Path folder) {
        this.paper = paper;
        text = folder.resolve("printer.txt");
        picture = folder.resolve("printer.png");
    }

    /** Adds what has been printed since the last call to the files. */
    void save() throws IOException {
        if (!paper.hasOutput()) {
            return;
        }
        Files.writeString(text, paper.takeText(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        List<byte[]> lines = paper.takeDotLines();
        if (!lines.isEmpty()) {
            append(lines);
        }
    }

    private void append(List<byte[]> lines) throws IOException {
        BufferedImage before = Files.exists(picture) ? ImageIO.read(picture.toFile()) : null;
        int top = before == null ? 0 : before.getHeight();
        BufferedImage image = new BufferedImage(DOTS * SCALE, top + lines.size() * SCALE,
                BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        if (before != null) {
            graphics.drawImage(before, 0, 0, null);
        }
        graphics.setColor(Color.BLACK);
        for (int y = 0; y < lines.size(); y++) {
            for (int x = 0; x < DOTS; x++) {
                // Seven dots a byte, the lowest bit leftmost, as on the screen.
                if ((lines.get(y)[x / 7] >> x % 7 & 1) != 0) {
                    graphics.fillRect(x * SCALE, top + y * SCALE, SCALE, SCALE);
                }
            }
        }
        graphics.dispose();
        ImageIO.write(image, "png", picture.toFile());
    }
}

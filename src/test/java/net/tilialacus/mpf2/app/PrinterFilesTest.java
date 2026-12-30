package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import net.tilialacus.mpf2.core.PrinterPaper;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PrinterFilesTest {

    @TempDir
    Path folder;

    private final PrinterPaper paper = new PrinterPaper(new SystemRom(new byte[SystemRom.SIZE]));

    /** A dot line with only its leftmost dot. */
    private void dotLine() {
        paper.accept(0x05);
        paper.accept(1);
        for (int i = 1; i < PrinterPaper.LINE_BYTES; i++) {
            paper.accept(0);
        }
    }

    @Test
    void nothingPrintedLeavesNoFiles() throws IOException {
        new PrinterFiles(paper, folder).save();

        assertFalse(Files.exists(folder.resolve("printer.txt")));
        assertFalse(Files.exists(folder.resolve("printer.png")));
    }

    @Test
    void bothFilesGrowAlsoFromOneRunToTheNext() throws IOException {
        paper.accept('A');
        dotLine();
        new PrinterFiles(paper, folder).save();
        paper.accept('B');
        dotLine();
        dotLine();
        new PrinterFiles(paper, folder).save();

        assertEquals("AB", Files.readString(folder.resolve("printer.txt")));
        BufferedImage picture = ImageIO.read(folder.resolve("printer.png").toFile());
        assertEquals(280 * PrinterFiles.SCALE, picture.getWidth());
        assertEquals(3 * PrinterFiles.SCALE, picture.getHeight());
        assertEquals(0xFF000000, picture.getRGB(0, 0), "the dot, from the first run");
        assertEquals(0xFFFFFFFF, picture.getRGB(PrinterFiles.SCALE, 0));
    }
}

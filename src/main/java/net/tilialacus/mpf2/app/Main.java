package net.tilialacus.mpf2.app;

import java.awt.image.BufferedImage;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import net.tilialacus.mpf2.core.Mpf2Bus;
import net.tilialacus.mpf2.core.SystemRom;

public final class Main {

    private static final int SCALE = 3;
    private static final int FRAME_MILLIS = 1000 / 60;

    private Main() {
    }

    public static void main(String[] args) {
        // Nothing executes the ROM yet, so a blank image stands in when it is missing.
        SystemRom rom = SystemRom.fromClasspath()
                .orElseGet(() -> new SystemRom(new byte[SystemRom.SIZE]));
        Mpf2Bus bus = new Mpf2Bus(rom);
        TestPattern.draw(bus);
        SwingUtilities.invokeLater(() -> open(bus));
    }

    private static void open(Mpf2Bus bus) {
        FrameRenderer renderer = new FrameRenderer();
        BufferedImage image = renderer.render(bus);
        ScreenPanel screen = new ScreenPanel(image, SCALE);

        JFrame window = new JFrame("MPF-II");
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.add(screen);
        window.pack();
        window.setLocationByPlatform(true);
        window.setVisible(true);

        Timer refresh = new Timer(FRAME_MILLIS, event -> {
            renderer.render(bus);
            screen.repaint();
        });
        refresh.start();
        window.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent event) {
                refresh.stop();
            }
        });
    }
}

package net.tilialacus.mpf2.app;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;

import net.tilialacus.mpf2.core.HiRes;

/** Shows a frame scaled by a whole number, with sharp pixels. */
final class ScreenPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient BufferedImage frame;

    ScreenPanel(BufferedImage frame, int scale) {
        this.frame = frame;
        setPreferredSize(new Dimension(HiRes.WIDTH * scale, HiRes.HEIGHT * scale));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(frame, 0, 0, getWidth(), getHeight(), null);
    }
}

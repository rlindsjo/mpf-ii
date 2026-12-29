package net.tilialacus.mpf2.app;

import java.awt.Component;
import java.io.File;
import java.io.UncheckedIOException;

import javax.swing.JFileChooser;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.TapeContents;

/** Choosing the file that SAVE and LOAD use. */
final class TapeMenu extends JMenu {

    private static final long serialVersionUID = 1L;

    TapeMenu(Component parent, Mpf2Machine machine) {
        super("Tape");
        JMenuItem rewind = new JMenuItem("Rewind");
        JMenuItem eject = new JMenuItem("Eject");
        JMenuItem insert = new JMenuItem("Insert...");
        JMenuItem contents = new JMenuItem("Contents...");
        contents.setEnabled(false);
        rewind.setEnabled(false);
        eject.setEnabled(false);

        FileTape[] inserted = new FileTape[1];
        File[] last = new File[1];
        insert.addActionListener(event -> {
            File start = suggestion(last[0], System.getProperty("user.dir"));
            JFileChooser chooser = new JFileChooser(start.getParentFile());
            chooser.setSelectedFile(start);
            // A new name makes an empty tape; the file appears on the first SAVE.
            if (chooser.showDialog(parent, "Insert tape") == JFileChooser.APPROVE_OPTION) {
                File file = chooser.getSelectedFile();
                last[0] = file;
                inserted[0] = new FileTape(file.toPath());
                machine.insertTape(inserted[0]);
                setText("Tape: " + file.getName());
                rewind.setEnabled(true);
                eject.setEnabled(true);
                contents.setEnabled(true);
            }
        });
        rewind.addActionListener(event -> inserted[0].rewind());
        eject.addActionListener(event -> {
            machine.ejectTape();
            inserted[0] = null;
            setText("Tape");
            rewind.setEnabled(false);
            eject.setEnabled(false);
            contents.setEnabled(false);
        });
        contents.addActionListener(event -> showContents(parent, inserted[0]));

        add(insert);
        add(contents);
        add(rewind);
        add(eject);
    }

    /** The tape used last, or else one in the folder the emulator was started from. */
    static File suggestion(File last, String startedIn) {
        return last != null ? last : new File(startedIn, "programs.tape");
    }

    private static void showContents(Component parent, FileTape tape) {
        try {
            JTextArea list = new JTextArea(TapeListing.of(TapeContents.of(tape.blocks())), 12, 36);
            list.setEditable(false);
            JOptionPane.showMessageDialog(parent, new JScrollPane(list), "Tape contents",
                    JOptionPane.PLAIN_MESSAGE);
        } catch (UncheckedIOException e) {
            JOptionPane.showMessageDialog(parent, e.getCause().getMessage(), "Tape contents",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}

package net.tilialacus.mpf2.app;

import java.awt.Component;
import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.Tape;

/** Choosing the file that SAVE and LOAD use. */
final class TapeMenu extends JMenu {

    private static final long serialVersionUID = 1L;

    TapeMenu(Component parent, Mpf2Machine machine) {
        super("Tape");
        JMenuItem rewind = new JMenuItem("Rewind");
        JMenuItem eject = new JMenuItem("Eject");
        JMenuItem insert = new JMenuItem("Insert...");
        rewind.setEnabled(false);
        eject.setEnabled(false);

        Tape[] inserted = new Tape[1];
        insert.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("programs.tape"));
            // A new name makes an empty tape; the file appears on the first SAVE.
            if (chooser.showDialog(parent, "Insert tape") == JFileChooser.APPROVE_OPTION) {
                File file = chooser.getSelectedFile();
                inserted[0] = new FileTape(file.toPath());
                machine.insertTape(inserted[0]);
                setText("Tape: " + file.getName());
                rewind.setEnabled(true);
                eject.setEnabled(true);
            }
        });
        rewind.addActionListener(event -> inserted[0].rewind());
        eject.addActionListener(event -> {
            machine.ejectTape();
            inserted[0] = null;
            setText("Tape");
            rewind.setEnabled(false);
            eject.setEnabled(false);
        });

        add(insert);
        add(rewind);
        add(eject);
    }
}

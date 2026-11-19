package com.lendloop.view.dialogs;

import com.lendloop.model.Loan;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrVerification;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.Toast;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.Consumer;

/** Shows the borrower's single-use handoff QR code, large enough to scan from the screen. */
public class QrCodeDialog extends ModalDialog {

    public QrCodeDialog(Component parent, Loan loan, QrVerification code, BufferedImage image, Consumer<File> onSave) {
        super(parent, code.getPurpose() == QrPurpose.PICKUP ? "Pickup code" : "Return code",
                "Show this to " + loan.getLenderName() + " at the handoff. It works only once.", 460);

        RoundedPanel qrCard = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0", "[grow,center]"));
        qrCard.setFill(Theme.SURFACE_MUTED).setRadius(16).setPadding(20, 20, 18, 20);
        qrCard.add(new QrImage(image, 264));
        JLabel codeLabel = UI.label(code.getDisplayCode(), Fonts.bold(22f), Theme.TEXT);
        qrCard.add(codeLabel, "gaptop 14");
        JLabel copy = UI.link("Copy code", () -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code.getDisplayCode()), null);
            Toast.success("Code copied to the clipboard.");
        });
        qrCard.add(copy, "gaptop 4");
        body.add(qrCard, "gapbottom 16");

        JPanel details = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 2, gap 6 10, fillx", "[][grow,fill]"));
        details.add(UI.icon("package", 15, Theme.TEXT_MUTED));
        details.add(UI.label(loan.getItemTitle(), Fonts.semibold(13f), Theme.TEXT));
        details.add(UI.icon("calendar-days", 15, Theme.TEXT_MUTED));
        details.add(UI.label(DateUtil.range(loan.getStartDate(), loan.getEndDate()) + "  ·  "
                + DateUtil.dueText(loan.getEndDate()), Fonts.regular(13f), Theme.TEXT_SECONDARY));
        details.add(UI.icon("shield-check", 15, Theme.SUCCESS));
        details.add(UI.label(code.getPurpose() == QrPurpose.PICKUP
                ? "Scanning this confirms the pickup time." : "Scanning this confirms the return time.", Fonts.regular(13f), Theme.TEXT_SECONDARY));
        body.add(details);

        LLButton save = addButton("Save as image", LLButton.Variant.SECONDARY, () -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Save QR code");
            chooser.setSelectedFile(new File("LendLoop-" + code.getPurpose().getLabel().toLowerCase() + "-" + code.getToken() + ".png"));
            chooser.setFileFilter(new FileNameExtensionFilter("PNG image", "png"));
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                File file = chooser.getSelectedFile();
                if (!file.getName().toLowerCase().endsWith(".png")) {
                    file = new File(file.getParentFile(), file.getName() + ".png");
                }
                onSave.accept(file);
            }
        });
        save.setIconName("download");
        LLButton done = addButton("Done", LLButton.Variant.PRIMARY, () -> close(true));
        setDefault(done);
    }

    /** QR image on a white rounded tile. */
    private static final class QrImage extends JComponent {
        private final BufferedImage image;
        private final int size;

        QrImage(BufferedImage image, int size) {
            this.image = image;
            this.size = size;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(size, size);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            g2.setColor(java.awt.Color.WHITE);
            g2.fill(Gfx.round(0, 0, size, size, 14));
            g2.drawImage(image, 6, 6, size - 12, size - 12, null);
            g2.dispose();
        }
    }

    /** Icon used when no code is available. */
    public static javax.swing.Icon emptyIcon() {
        return Icons.get("qr-code", 18, Theme.TEXT_MUTED);
    }
}

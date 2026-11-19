package com.lendloop.view.dialogs;

import com.lendloop.utils.WebcamQrScanner;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.ModalDialog;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/** Live webcam preview that closes itself as soon as a QR code is recognised. */
public class CameraScanDialog extends ModalDialog {

    private final WebcamQrScanner scanner = new WebcamQrScanner();
    private final Preview preview = new Preview();
    private final JLabel status = UI.label("Starting the camera…", Fonts.regular(13f), Theme.TEXT_SECONDARY);
    private String result;

    public CameraScanDialog(Component parent) {
        super(parent, "Scan with camera", "Hold the borrower's QR code inside the frame.", 560);
        body.add(preview, "h 360!, gapbottom 12");
        body.add(status);
        addButton("Cancel", LLButton.Variant.SECONDARY, () -> close(false));
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                startScanner();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                scanner.stop();
            }
        });
    }

    private void startScanner() {
        scanner.start(new WebcamQrScanner.Listener() {
            @Override
            public void frame(BufferedImage image) {
                SwingUtilities.invokeLater(() -> {
                    preview.setFrame(image);
                    status.setText("Looking for a LendLoop QR code…");
                });
            }

            @Override
            public void decoded(String text) {
                SwingUtilities.invokeLater(() -> {
                    result = text;
                    close(true);
                });
            }

            @Override
            public void failed(String message) {
                SwingUtilities.invokeLater(() -> {
                    preview.setFailed();
                    status.setText(message);
                    status.setForeground(Theme.DANGER_TEXT);
                });
            }
        });
    }

    /** Opens the dialog and passes the decoded text to the callback if a code was found. */
    public void scan(Consumer<String> onDecoded) {
        if (open() && result != null) {
            onDecoded.accept(result);
        }
    }

    @Override
    protected void close(boolean ok) {
        scanner.stop();
        super.close(ok);
    }

    /** Mirrored camera frame with a scanning frame overlay. */
    private static final class Preview extends JComponent {
        private BufferedImage frame;
        private boolean failed;
        private final LoadingPanel.Spinner spinner = new LoadingPanel.Spinner(30);

        Preview() {
            setLayout(null);
            add(spinner);
        }

        void setFrame(BufferedImage image) {
            this.frame = image;
            spinner.setVisible(false);
            repaint();
        }

        void setFailed() {
            failed = true;
            spinner.setVisible(false);
            repaint();
        }

        @Override
        public void doLayout() {
            spinner.setBounds((getWidth() - 30) / 2, (getHeight() - 30) / 2, 30, 30);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(480, 360);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Gfx.smooth(g);
            int w = getWidth();
            int h = getHeight();
            g2.setClip(Gfx.round(0, 0, w, h, 14));
            g2.setColor(new Color(0x0F172A));
            g2.fillRect(0, 0, w, h);
            if (frame != null) {
                double scale = Math.max(w / (double) frame.getWidth(), h / (double) frame.getHeight());
                int iw = (int) (frame.getWidth() * scale);
                int ih = (int) (frame.getHeight() * scale);
                // Mirror horizontally so moving the code feels natural
                g2.drawImage(frame, (w + iw) / 2, (h - ih) / 2, -iw, ih, null);
            }
            int box = (int) (Math.min(w, h) * 0.62);
            int bx = (w - box) / 2;
            int by = (h - box) / 2;
            g2.setColor(new Color(0, 0, 0, 90));
            g2.fillRect(0, 0, w, by);
            g2.fillRect(0, by + box, w, h - by - box);
            g2.fillRect(0, by, bx, box);
            g2.fillRect(bx + box, by, w - bx - box, box);
            g2.setColor(failed ? Theme.DANGER : new Color(0x818CF8));
            g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int c = 28;
            g2.drawLine(bx, by, bx + c, by);
            g2.drawLine(bx, by, bx, by + c);
            g2.drawLine(bx + box, by, bx + box - c, by);
            g2.drawLine(bx + box, by, bx + box, by + c);
            g2.drawLine(bx, by + box, bx + c, by + box);
            g2.drawLine(bx, by + box, bx, by + box - c);
            g2.drawLine(bx + box, by + box, bx + box - c, by + box);
            g2.drawLine(bx + box, by + box, bx + box, by + box - c);
            g2.dispose();
        }
    }
}

package com.lendloop.view.components;

import com.lendloop.utils.ImageUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.TransferHandler;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/** Photo picker that accepts drag-and-drop or a file chooser, with a live preview. */
public class ImageDropZone extends JComponent {

    private File file;
    private BufferedImage preview;
    private String existingPath;
    private boolean removed;
    private boolean dragging;
    private final Anim.Hover hover;
    private Rectangle removeButton = new Rectangle();
    private Consumer<String> onError;
    private Runnable onChange;

    public ImageDropZone() {
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hover = Anim.Hover.install(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (hasImage() && removeButton.contains(e.getPoint())) {
                    clear();
                } else {
                    browse();
                }
            }
        });
        setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                boolean ok = support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
                if (dragging != ok) {
                    dragging = ok;
                    repaint();
                }
                return ok;
            }

            @Override
            @SuppressWarnings("unchecked")
            public boolean importData(TransferSupport support) {
                dragging = false;
                try {
                    List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (!files.isEmpty()) {
                        accept(files.get(0));
                        return true;
                    }
                } catch (Exception e) {
                    error("That file could not be dropped here.");
                }
                repaint();
                return false;
            }
        });
    }

    public void onError(Consumer<String> onError) {
        this.onError = onError;
    }

    public void onChange(Runnable onChange) {
        this.onChange = onChange;
    }

    private void error(String message) {
        if (onError != null) {
            onError.accept(message);
        }
    }

    private void browse() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose a photo");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg", "gif", "bmp"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            accept(chooser.getSelectedFile());
        }
    }

    private void accept(File candidate) {
        try {
            preview = ImageUtil.readUserImage(candidate);
            file = candidate;
            removed = false;
            repaint();
            if (onChange != null) {
                onChange.run();
            }
        } catch (IOException e) {
            error(e.getMessage());
        }
    }

    public void clear() {
        file = null;
        preview = null;
        removed = existingPath != null;
        existingPath = null;
        repaint();
        if (onChange != null) {
            onChange.run();
        }
    }

    /** Shows a photo that is already saved (edit mode). */
    public void setExisting(String path) {
        this.existingPath = path;
        repaint();
    }

    public File getFile() {
        return file;
    }

    public BufferedImage getPreview() {
        return preview;
    }

    public String getExistingPath() {
        return existingPath;
    }

    /** True when the user removed a previously saved photo. */
    public boolean isRemoved() {
        return removed;
    }

    public boolean hasImage() {
        return preview != null || (existingPath != null && ImageUtil.load(existingPath) != null);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(320, 220);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        int w = getWidth();
        int h = getHeight();
        if (hasImage()) {
            ItemImage.paintImage(g2, 0, 0, w, h, 14, false, 1.0, existingPath, preview, Theme.PRIMARY, "image", this);
            g2.setPaint(new GradientPaint(0, h - 70, new Color(15, 23, 42, 0), 0, h, new Color(15, 23, 42, 150)));
            g2.fill(Gfx.round(0, h - 70, w, 70, 0));
            g2.setFont(Fonts.semibold(12.5f));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            Icons.get("refresh-cw", 14, Color.WHITE).paintIcon(this, g2, 14, h - 28);
            g2.drawString("Click or drop to replace", 34, h - 21 + fm.getAscent() / 2 - 4);
            String remove = "Remove";
            int rw = fm.stringWidth(remove) + 34;
            removeButton = new Rectangle(w - rw - 12, h - 40, rw, 28);
            g2.setColor(new Color(255, 255, 255, 235));
            g2.fill(Gfx.round(removeButton.x, removeButton.y, rw, 28, 8));
            Icons.get("trash-2", 13, Theme.DANGER).paintIcon(this, g2, removeButton.x + 10, removeButton.y + 8);
            g2.setColor(Theme.DANGER_TEXT);
            g2.drawString(remove, removeButton.x + 27, removeButton.y + (28 - fm.getHeight()) / 2 + fm.getAscent());
        } else {
            double hv = hover.value();
            g2.setColor(dragging ? Theme.PRIMARY_SOFT : Theme.mix(Theme.SURFACE_MUTED, Theme.PRIMARY_SOFT, hv * 0.6));
            g2.fill(Gfx.round(0, 0, w, h, 14));
            g2.setColor(dragging ? Theme.PRIMARY : Theme.mix(Theme.BORDER_STRONG, Theme.PRIMARY_LIGHT, hv));
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 5f}, 0f));
            g2.draw(Gfx.round(1, 1, w - 2, h - 2, 13));
            int bubble = 52;
            int by = h / 2 - 50;
            g2.setColor(Color.WHITE);
            g2.fillOval((w - bubble) / 2, by, bubble, bubble);
            Icons.get("image-plus", 24, Theme.PRIMARY).paintIcon(this, g2, (w - 24) / 2, by + 14);
            g2.setFont(Fonts.semibold(13.5f));
            FontMetrics fm = g2.getFontMetrics();
            String a = "Drop a photo here, or ";
            String b = "browse";
            int tw = fm.stringWidth(a + b);
            int tx = (w - tw) / 2;
            int ty = by + bubble + 26;
            g2.setColor(Theme.TEXT);
            g2.drawString(a, tx, ty);
            g2.setColor(Theme.PRIMARY);
            g2.drawString(b, tx + fm.stringWidth(a), ty);
            g2.setFont(Fonts.regular(12f));
            FontMetrics sfm = g2.getFontMetrics();
            String hint = "PNG, JPG, GIF or BMP · up to 10 MB";
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString(hint, (w - sfm.stringWidth(hint)) / 2, ty + 22);
        }
        g2.dispose();
    }
}

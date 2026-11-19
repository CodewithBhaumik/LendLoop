package com.lendloop.view.components;

import com.lendloop.model.Item;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Marketplace card for one item. Painted entirely in Java2D for crisp rendering and smooth
 * hover effects (lift, shadow, image zoom) even with dozens of cards on screen.
 */
public class ItemCard extends JComponent {

    public static final int HEIGHT = 330;
    private static final int MARGIN = 7;
    private static final int RADIUS = 14;
    private static final int IMAGE_HEIGHT = 172;

    private final Item item;
    private final Anim.Hover hover;
    private Rectangle borrowButton = new Rectangle();
    private boolean buttonHover;
    private java.awt.image.BufferedImage previewImage;

    private static final Font TITLE = Fonts.semibold(14.5f);
    private static final Font META = Fonts.regular(12.5f);
    private static final Font META_BOLD = Fonts.semibold(12.5f);
    private static final Font PILL = Fonts.semibold(11.5f);
    private static final Font BUTTON = Fonts.semibold(12.5f);

    public ItemCard(Item item, Consumer<Item> onOpen, Consumer<Item> onBorrow) {
        this.item = item;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(null);
        hover = Anim.Hover.install(this);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                if (borrowButton.contains(e.getPoint()) && onBorrow != null) {
                    onBorrow.accept(item);
                } else if (onOpen != null) {
                    onOpen.accept(item);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                boolean over = borrowButton.contains(e.getPoint());
                if (over != buttonHover) {
                    buttonHover = over;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                buttonHover = false;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public Item getItem() {
        return item;
    }

    /** Shows an unsaved photo (used by the live preview on the listing form). */
    public void setPreviewImage(java.awt.image.BufferedImage image) {
        this.previewImage = image;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(280, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Gfx.smooth(g);
        double h = hover.value();
        int lift = (int) Math.round(h * 3);
        int x = MARGIN;
        int y = MARGIN - lift;
        int w = getWidth() - MARGIN * 2;
        int ch = getHeight() - MARGIN * 2;
        Color accent = item.getCategoryColorValue();

        // Shadow grows as the card lifts
        Gfx.shadow(g2, x, y, w, ch, RADIUS, 6 + (int) (h * 6), 2 + (int) (h * 5), 0.10f + (float) h * 0.16f);
        g2.setColor(Theme.SURFACE);
        g2.fill(Gfx.round(x, y, w, ch, RADIUS));

        // Photo with a gentle zoom on hover
        ItemImage.paintImage(g2, x, y, w, IMAGE_HEIGHT, RADIUS, true, 1.0 + h * 0.045, item.getImagePath(), previewImage,
                accent, item.getCategoryIcon(), this);

        // Overlay pills on the photo
        Color pillBg = new Color(255, 255, 255, 235);
        Badge.paintPill(g2, x + 10, y + 10, 24, item.getCategoryName(), PILL, Theme.shade(accent, 0.3), pillBg, accent);
        String availability;
        Color dot;
        if (item.isAvailableNow()) {
            availability = "Available";
            dot = Theme.SUCCESS;
        } else if (item.getBusyUntil() != null) {
            availability = "Back " + DateUtil.shortDate(item.getBusyUntil().plusDays(1));
            dot = Theme.WARNING;
        } else {
            availability = item.getStatus().getLabel();
            dot = Theme.TEXT_MUTED;
        }
        FontMetrics pfm = g2.getFontMetrics(PILL);
        int pillW = pfm.stringWidth(availability) + 32;
        Badge.paintPill(g2, x + w - pillW - 10, y + 10, 24, availability, PILL, Theme.TEXT, pillBg, dot);

        // Title (two lines max)
        int tx = x + 14;
        int tw = w - 28;
        int ty = y + IMAGE_HEIGHT + 14;
        g2.setFont(TITLE);
        FontMetrics fm = g2.getFontMetrics();
        List<String> lines = TextWrap.lines(item.getTitle(), fm, tw, 2);
        g2.setColor(Theme.TEXT);
        for (int i = 0; i < lines.size(); i++) {
            g2.drawString(lines.get(i), tx, ty + fm.getAscent() + i * 19);
        }

        // Owner and rating
        int oy = ty + 2 * 19 + 10;
        Avatar.paint(g2, tx, oy, 20, item.getOwnerName(), item.getOwnerAvatar());
        g2.setFont(META);
        FontMetrics mfm = g2.getFontMetrics();
        int ratingWidth = 46;
        String owner = TextWrap.ellipsize(item.getOwnerName(), mfm, tw - 28 - ratingWidth);
        int textBase = oy + (20 - mfm.getHeight()) / 2 + mfm.getAscent();
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(owner, tx + 27, textBase);
        String rating = item.getOwnerReviewCount() > 0 ? String.format(Locale.ROOT, "%.1f", item.getOwnerRating()) : "New";
        g2.setFont(META_BOLD);
        int rw = g2.getFontMetrics().stringWidth(rating);
        int rx = x + w - 14 - rw;
        g2.setColor(Theme.TEXT);
        g2.drawString(rating, rx, textBase);
        g2.setColor(Theme.STAR);
        g2.fill(RatingStars.star(rx - 17, oy + 3, 13));

        // Divider and footer
        int dy = oy + 20 + 14;
        g2.setColor(Theme.BORDER);
        g2.fillRect(x + 14, dy, w - 28, 1);
        int fy = dy + 12;
        int btnH = 30;
        g2.setFont(META);
        FontMetrics ffm = g2.getFontMetrics();
        String footer = item.getCondition().getLabel() + " · " + item.getMaxBorrowDays() + (item.getMaxBorrowDays() == 1 ? " day" : " days") + " max";
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(footer, tx, fy + (btnH - ffm.getHeight()) / 2 + ffm.getAscent());

        // "Borrow" button: soft at rest, solid when the card or button is hovered
        g2.setFont(BUTTON);
        FontMetrics bfm = g2.getFontMetrics();
        String label = "Borrow";
        int bw = bfm.stringWidth(label) + 16 + 22;
        int bx = x + w - 14 - bw;
        borrowButton = new Rectangle(bx, fy, bw, btnH);
        Color bg = buttonHover ? Theme.PRIMARY_HOVER : Theme.mix(Theme.PRIMARY_SOFT, Theme.PRIMARY, h);
        Color fg = Theme.mix(Theme.PRIMARY_TEXT, Color.WHITE, buttonHover ? 1 : h);
        g2.setColor(bg);
        g2.fill(Gfx.round(bx, fy, bw, btnH, 8));
        g2.setColor(fg);
        g2.drawString(label, bx + 12, fy + (btnH - bfm.getHeight()) / 2 + bfm.getAscent());
        Icons.get("arrow-right", 14, fg).paintIcon(this, g2, bx + bw - 24, fy + (btnH - 14) / 2);

        // Border last so it sits on top of the photo edge
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(Theme.mix(Theme.BORDER, Theme.PRIMARY_LIGHT, h * 0.55));
        g2.draw(Gfx.round(x + 0.5, y + 0.5, w - 1, ch - 1, RADIUS));
        g2.dispose();
    }
}

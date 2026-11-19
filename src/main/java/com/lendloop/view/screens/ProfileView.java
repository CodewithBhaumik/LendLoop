package com.lendloop.view.screens;

import com.lendloop.controller.ProfileController;
import com.lendloop.model.Loan;
import com.lendloop.model.Review;
import com.lendloop.model.ReviewRole;
import com.lendloop.model.User;
import com.lendloop.model.UserStats;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.ProgressLine;
import com.lendloop.view.components.RatingStars;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.StatCard;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Student profile with ratings, reviews and borrowing history. */
public class ProfileView extends JPanel {

    private final ProfileController controller;

    public ProfileView(ProfileController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        add(new LoadingPanel("Loading profile…"));
    }

    public void showError(String message) {
        removeAll();
        LLButton back = new LLButton("Go back", LLButton.Variant.SECONDARY, LLButton.Size.MD, "arrow-left");
        back.addActionListener(e -> controller.back());
        add(new EmptyState("user-x", "Profile not available", message, back));
        revalidate();
        repaint();
    }

    public void render(ProfileController.Data d) {
        removeAll();
        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(header(d), "gapbottom 20");
        page.add(stats(d.stats()), "gapbottom 20");
        JPanel columns = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 20, fillx", "[grow,fill][360!]", "[top]"));
        columns.add(reviews(d.reviews()), "wmin 0");
        JPanel right = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 20, fillx", "[grow,fill]"));
        right.add(breakdown(d.stats()));
        if (d.own() || !d.history().isEmpty()) {
            right.add(history(d.history(), d.user()));
        }
        columns.add(right);
        page.add(columns);
        add(UI.scroll(page));
        revalidate();
        repaint();
    }

    private JComponent header(ProfileController.Data d) {
        User u = d.user();
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill]", "[110!][]")) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = Gfx.smooth(g);
                g2.clip(com.lendloop.view.components.ItemImage.topRounded(1, 1, getWidth() - 2, 110, 15));
                g2.setPaint(new GradientPaint(0, 0, new Color(0xE0E7FF), getWidth(), 110, new Color(0xC7D2FE)));
                g2.fillRect(0, 0, getWidth(), 112);
                g2.setColor(new Color(255, 255, 255, 90));
                for (int i = 0; i < 4; i++) {
                    int r = 60 + i * 40;
                    g2.drawOval(getWidth() - 160 - r, 55 - r, r * 2, r * 2);
                }
                g2.dispose();
            }
        };
        card.setPadding(0, 0, 22, 0);
        card.add(UI.transparent(new BorderLayout()), "cell 0 0");

        JPanel body = UI.transparent(new MigLayout("novisualpadding, insets 0 28 0 28, gap 0, fillx", "[]20[grow,fill][]", "[]"));
        Avatar avatar = new Avatar(u.getFullName(), u.getAvatarPath(), 96).withRing();
        body.add(avatar, "aligny top, gaptop -48");

        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 14 0 0 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        JPanel nameRow = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[][][]", "[center]"));
        nameRow.add(UI.label(u.getFullName(), Fonts.bold(24f), Theme.TEXT));
        if (u.isAdmin()) {
            nameRow.add(Badge.info("Administrator"));
        }
        if (u.isEmailVerified()) {
            nameRow.add(UI.iconText("badge-check", "Verified", Fonts.semibold(12.5f), Theme.SUCCESS_TEXT));
        }
        if (u.isSuspended()) {
            nameRow.add(Badge.danger("Suspended"));
        }
        info.add(nameRow, "gapbottom 6");
        String dept = u.getDepartmentName() == null ? "" : u.getDepartmentName() + (u.getYearOfStudy() == null ? "" : "  ·  Year " + u.getYearOfStudy()) + "  ·  ";
        info.add(UI.label(dept + "Member since " + u.getCreatedAt().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                Fonts.regular(13f), Theme.TEXT_SECONDARY), "gapbottom 8");
        JPanel contact = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 18"));
        contact.add(UI.iconText("mail", u.getEmail(), Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        if (u.getPhone() != null && (d.own() || !d.history().isEmpty())) {
            contact.add(UI.iconText("phone", u.getPhone(), Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        }
        info.add(contact, "gapbottom 10");
        if (u.getBio() != null) {
            info.add(UI.paragraph(u.getBio(), Fonts.regular(13.5f), Theme.TEXT), "w ::640");
        } else if (d.own()) {
            info.add(UI.label("Add a short bio so lenders know who you are.", Fonts.regular(13f), Theme.TEXT_MUTED));
        }
        body.add(info, "wmin 0");

        JPanel actions = UI.transparent(new MigLayout("novisualpadding, insets 14 0 0 0, gap 8"));
        if (d.own()) {
            LLButton photo = new LLButton(u.getAvatarPath() == null ? "Add photo" : "Change photo", LLButton.Variant.SECONDARY,
                    LLButton.Size.MD, "camera");
            photo.addActionListener(e -> controller.changePhoto());
            actions.add(photo);
            if (u.getAvatarPath() != null) {
                LLButton remove = LLButton.icon("trash-2", "Remove photo", LLButton.Variant.SECONDARY);
                remove.addActionListener(e -> controller.removePhoto());
                actions.add(remove);
            }
            LLButton edit = new LLButton("Edit profile", LLButton.Variant.PRIMARY, LLButton.Size.MD, "pencil");
            edit.addActionListener(e -> controller.edit(d));
            actions.add(edit);
        } else {
            LLButton report = new LLButton("Report user", LLButton.Variant.GHOST, LLButton.Size.MD, "flag");
            report.addActionListener(e -> controller.report(u));
            actions.add(report);
        }
        body.add(actions, "aligny top");
        card.add(body, "cell 0 1");
        return card;
    }

    private JComponent stats(UserStats s) {
        JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 16, fillx", "[grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat][grow,fill,sg stat]"));
        row.add(new StatCard("star", new Color(0xF59E0B), "Average rating",
                s.getReviewCount() == 0 ? "—" : String.format(Locale.ROOT, "%.1f", s.getAvgRating()),
                s.getReviewCount() + (s.getReviewCount() == 1 ? " review" : " reviews")));
        row.add(new StatCard("handshake", new Color(0x14B8A6), "Times lent", String.valueOf(s.getTimesLent()),
                s.getItemsListed() + " items listed"));
        row.add(new StatCard("repeat", Theme.PRIMARY, "Times borrowed", String.valueOf(s.getTimesBorrowed()),
                s.getActiveBorrowings() + " active now"));
        StatCard reliability = new StatCard("shield-check", Theme.SUCCESS, "Reliability", s.getReliabilityPercent() + "%",
                "Returned on time");
        reliability.setCaption(s.getOverdueBorrowings() > 0 ? s.getOverdueBorrowings() + " currently overdue" : "Returned on time",
                s.getOverdueBorrowings() > 0 ? Theme.DANGER_TEXT : Theme.TEXT_MUTED);
        row.add(reliability);
        return row;
    }

    private JComponent reviews(List<Review> reviews) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 22, 14, 22);
        JPanel title = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][]", "[baseline]"));
        title.add(UI.label("Reviews", Fonts.semibold(15.5f), Theme.TEXT));
        title.add(UI.label(reviews.size() + " total", Fonts.regular(12.5f), Theme.TEXT_MUTED));
        card.add(title, "gapbottom 8");
        if (reviews.isEmpty()) {
            card.add(new EmptyState("message-square", "No reviews yet",
                    "Reviews appear after completed loans. Both lenders and borrowers can leave one."));
            return card;
        }
        for (int i = 0; i < reviews.size(); i++) {
            Review r = reviews.get(i);
            if (i > 0) {
                card.add(UI.divider(), "h 1!");
            }
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 14 0 14 0, gap 0, fillx", "[]14[grow,fill]", "[top]"));
            row.add(new Avatar(r.getReviewerName(), r.getReviewerAvatar(), 40));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
            JPanel top = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8, fillx", "[][]push[]", "[center]"));
            top.add(UI.label(r.getReviewerName(), Fonts.semibold(13.5f), Theme.TEXT));
            top.add(Badge.neutral(r.getRevieweeRole() == ReviewRole.LENDER ? "As lender" : "As borrower"));
            top.add(UI.label(DateUtil.relative(r.getCreatedAt()), Fonts.regular(12f), Theme.TEXT_MUTED));
            text.add(top, "gapbottom 4");
            text.add(new RatingStars(r.getRating(), 13), "gapbottom 6");
            if (r.getComment() != null) {
                text.add(UI.paragraph(r.getComment(), Fonts.regular(13.5f), Theme.TEXT_SECONDARY), "gapbottom 4");
            }
            text.add(UI.label("for " + r.getItemTitle(), Fonts.regular(12f), Theme.TEXT_MUTED));
            row.add(text, "wmin 0");
            card.add(row);
        }
        return card;
    }

    private JComponent breakdown(UserStats s) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 22, 20, 22);
        card.add(UI.label("Trust overview", Fonts.semibold(15.5f), Theme.TEXT), "gapbottom 14");
        card.add(scoreRow("As a lender", s.getLenderRating(), Theme.PRIMARY), "gapbottom 12");
        card.add(scoreRow("As a borrower", s.getBorrowerRating(), new Color(0x14B8A6)), "gapbottom 12");
        JPanel rel = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill][]", "[]6[]"));
        rel.add(UI.label("On-time returns", Fonts.regular(13f), Theme.TEXT_SECONDARY), "cell 0 0");
        rel.add(UI.label(s.getReliabilityPercent() + "%", Fonts.semibold(13f), Theme.TEXT), "cell 1 0");
        rel.add(new ProgressLine(s.getReliabilityPercent() / 100.0, Theme.SUCCESS, 8), "cell 0 1 2 1, h 8!");
        card.add(rel);
        return card;
    }

    private static JComponent scoreRow(String label, double rating, Color color) {
        JPanel p = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[grow,fill][]", "[]6[]"));
        p.add(UI.label(label, Fonts.regular(13f), Theme.TEXT_SECONDARY), "cell 0 0");
        p.add(UI.label(rating == 0 ? "No ratings" : String.format(Locale.ROOT, "%.1f / 5", rating), Fonts.semibold(13f), Theme.TEXT), "cell 1 0");
        p.add(new ProgressLine(rating / 5.0, color, 8), "cell 0 1 2 1, h 8!");
        return p;
    }

    private JComponent history(List<Loan> loans, User user) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 22, 12, 22);
        card.add(UI.label("Borrowing history", Fonts.semibold(15.5f), Theme.TEXT), "gapbottom 8");
        if (loans.isEmpty()) {
            card.add(UI.label("No loans yet.", Fonts.regular(13f), Theme.TEXT_MUTED), "gapbottom 8");
        }
        for (int i = 0; i < Math.min(8, loans.size()); i++) {
            Loan l = loans.get(i);
            boolean borrowed = l.getBorrowerId() == user.getId();
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 8 0 8 0, gap 0, fillx", "[]12[grow,fill]8[]", "[center]"));
            row.add(new StatCard.IconTile(borrowed ? "arrow-down-up" : "handshake", borrowed ? Theme.PRIMARY : new Color(0x14B8A6), 32));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 1", "[grow,fill]"));
            text.add(UI.label(UI.shorten(l.getItemTitle(), 30), Fonts.semibold(12.5f), Theme.TEXT), "wmin 0");
            text.add(UI.label((borrowed ? "from " + l.getLenderName() : "to " + l.getBorrowerName()) + " · "
                    + DateUtil.range(l.getStartDate(), l.getEndDate()), Fonts.regular(11.5f), Theme.TEXT_MUTED), "wmin 0");
            row.add(text, "wmin 0");
            row.add(Badge.of(l.getState()));
            UI.onClick(row, () -> controller.openItem(l.getItemId()));
            card.add(row);
        }
        return card;
    }
}

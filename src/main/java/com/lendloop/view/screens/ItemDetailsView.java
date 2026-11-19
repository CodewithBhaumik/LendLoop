package com.lendloop.view.screens;

import com.lendloop.controller.ItemDetailsController;
import com.lendloop.model.BorrowRequest;
import com.lendloop.model.DateRange;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.utils.AppConfig;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.CalendarPanel;
import com.lendloop.view.components.DatePicker;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.Gfx;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.RatingStars;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/** Large photo, description, terms, availability calendar, owner card and the request form. */
public class ItemDetailsView extends JPanel {

    private final ItemDetailsController controller;
    private LLButton submit;
    private DatePicker start;
    private DatePicker end;
    private JLabel summary;
    private CalendarPanel calendar;
    private List<DateRange> booked;
    private Item item;

    public ItemDetailsView(ItemDetailsController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        add(new LoadingPanel("Loading item…"));
    }

    public void showError(String message) {
        removeAll();
        LLButton back = new LLButton("Go back", LLButton.Variant.SECONDARY, LLButton.Size.MD, "arrow-left");
        back.addActionListener(e -> controller.back());
        add(new EmptyState("package-x", "This item isn't available", message, back));
        revalidate();
        repaint();
    }

    public void render(ItemDetailsController.Data d) {
        removeAll();
        this.item = d.item();
        this.booked = d.booked();
        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 22 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));

        JLabel back = UI.link("Back", controller::back);
        back.setIcon(Icons.get("arrow-left", 14, Theme.PRIMARY_TEXT));
        page.add(back, "growx 0, gapbottom 16");

        JPanel columns = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 24, fillx", "[grow,fill][390!]", "[top]"));
        columns.add(leftColumn(d), "wmin 0");
        columns.add(rightColumn(d));
        page.add(columns);
        add(UI.scroll(page));
        revalidate();
        repaint();
    }

    private JComponent leftColumn(ItemDetailsController.Data d) {
        Item it = d.item();
        JPanel col = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 18, fillx", "[grow,fill]"));
        ItemImage image = new ItemImage(it.getImagePath(), it.getCategoryColorValue(), it.getCategoryIcon(), 600, 400);
        image.setRadius(18);
        col.add(image, "h 400!");

        RoundedPanel about = section("About this item");
        about.add(UI.paragraph(it.getDescription(), Fonts.regular(14f), Theme.TEXT_SECONDARY));
        col.add(about);

        RoundedPanel terms = section("Borrowing terms");
        JPanel facts = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 2, gap 14 28, fillx", "[grow,fill][grow,fill]"));
        facts.add(fact("calendar-clock", "Maximum period", DateUtil.days(it.getMaxBorrowDays())));
        facts.add(fact("map-pin", "Pickup location", it.getPickupLocation()));
        facts.add(fact("sparkles", "Condition", it.getCondition().getLabel()));
        facts.add(fact("qr-code", "Handoff", "QR verified pickup & return"));
        terms.add(facts);
        if (it.getBorrowingTerms() != null) {
            RoundedPanel note = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 10", "[][grow,fill]", "[top]"));
            note.setFill(Theme.WARNING_SOFT).setBorderColor(new Color(0xFDE68A)).setRadius(10).setPadding(12, 14, 12, 14);
            note.add(UI.icon("info", 16, Theme.WARNING));
            note.add(UI.paragraph("Owner's note: " + it.getBorrowingTerms(), Fonts.regular(13f), Theme.WARNING_TEXT));
            terms.add(note, "gaptop 16");
        }
        col.add(terms);

        RoundedPanel availability = section("Availability");
        calendar = new CalendarPanel(YearMonth.now());
        calendar.setBooked(d.booked());
        calendar.setBounds(YearMonth.now(), YearMonth.now().plusMonths(2));
        calendar.setDisabled(day -> day.isBefore(LocalDate.now()));
        JPanel calRow = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 28", "[][grow,fill]", "[top]"));
        calRow.add(calendar);
        JPanel legend = UI.transparent(new MigLayout("novisualpadding, insets 6 0 0 0, wrap 1, gap 12"));
        legend.add(legend(Theme.DANGER_SOFT, Theme.DANGER, "Booked by someone"));
        legend.add(legend(Theme.PRIMARY, Theme.PRIMARY, "Your selected dates"));
        legend.add(legend(Color.WHITE, Theme.PRIMARY, "Today"));
        String bookedText = d.booked().isEmpty() ? "No upcoming bookings — pick any dates."
                : d.booked().size() + (d.booked().size() == 1 ? " upcoming booking." : " upcoming bookings.");
        legend.add(UI.label(bookedText, Fonts.regular(12.5f), Theme.TEXT_MUTED), "gaptop 8");
        calRow.add(legend);
        availability.add(calRow);
        col.add(availability);
        return col;
    }

    private JComponent rightColumn(ItemDetailsController.Data d) {
        Item it = d.item();
        JPanel col = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 16, fillx", "[grow,fill]"));

        JPanel head = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        JPanel badges = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 6"));
        badges.add(Badge.category(it.getCategoryName(), it.getCategoryColorValue()));
        badges.add(Badge.of(it.getCondition()));
        if (it.getStatus() != ItemStatus.AVAILABLE) {
            badges.add(Badge.of(it.getStatus()));
        } else if (it.isAvailableNow()) {
            badges.add(Badge.success("Available now"));
        } else if (it.getBusyUntil() != null) {
            badges.add(Badge.warning("Back " + DateUtil.shortDate(it.getBusyUntil().plusDays(1))));
        }
        head.add(badges, "gapbottom 12");
        head.add(UI.paragraph(it.getTitle(), Fonts.bold(24f), Theme.TEXT), "gapbottom 10, wmin 0");
        JPanel meta = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 14"));
        meta.add(UI.iconText("map-pin", it.getPickupLocation(), Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        meta.add(UI.iconText("repeat", "Borrowed " + it.getTimesBorrowed() + "×", Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        head.add(meta);
        col.add(head, "gapbottom 4");

        if (d.own()) {
            col.add(ownerPanel(it));
        } else if (d.myPendingRequest() != null) {
            col.add(pendingPanel(d.myPendingRequest()));
        } else if (it.getStatus() != ItemStatus.AVAILABLE) {
            RoundedPanel paused = new RoundedPanel(new BorderLayout());
            paused.add(new EmptyState("pause", "Not available right now",
                    it.getStatus() == ItemStatus.PAUSED ? "The owner has paused this listing. Check back later."
                            : "This listing has been removed and can no longer be borrowed."));
            col.add(paused);
        } else {
            col.add(requestPanel(it));
        }
        col.add(ownerCard(it));

        if (!d.own()) {
            JLabel report = UI.link("Report this listing", () -> controller.report(it));
            report.setIcon(Icons.get("flag", 13, Theme.PRIMARY_TEXT));
            col.add(report, "growx 0, gapleft 4");
        }
        return col;
    }

    private JComponent requestPanel(Item it) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 2, gap 0, fillx", "[grow,fill]12[grow,fill]"));
        card.setShadow(14).setShadowOpacity(0.06f).setPadding(20, 20, 20, 20);
        JPanel price = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][]", "[baseline]"));
        price.add(UI.label("Free", Fonts.bold(22f), Theme.TEXT));
        price.add(UI.label("to borrow · up to " + DateUtil.days(it.getMaxBorrowDays()), Fonts.regular(13f), Theme.TEXT_SECONDARY));
        card.add(price, "span 2, gapbottom 16");

        start = new DatePicker("Start date");
        end = new DatePicker("End date");
        LocalDate today = LocalDate.now();
        LocalDate last = today.plusDays(AppConfig.maxAdvanceBookingDays());
        start.setBooked(booked);
        end.setBooked(booked);
        start.setMonthBounds(YearMonth.now(), YearMonth.from(last));
        end.setMonthBounds(YearMonth.now(), YearMonth.from(last.plusDays(it.getMaxBorrowDays())));
        start.setDisabledDates(day -> day.isBefore(today) || day.isAfter(last));
        end.setDisabledDates(day -> start.getValue() == null || day.isBefore(start.getValue())
                || ChronoUnit.DAYS.between(start.getValue(), day) + 1 > it.getMaxBorrowDays() || crossesBooking(start.getValue(), day));
        start.onChange(day -> {
            LocalDate e = end.getValue();
            if (e == null || e.isBefore(day) || ChronoUnit.DAYS.between(day, e) + 1 > it.getMaxBorrowDays() || crossesBooking(day, e)) {
                LocalDate proposal = day.plusDays(Math.min(2, it.getMaxBorrowDays() - 1));
                while (proposal.isAfter(day) && crossesBooking(day, proposal)) {
                    proposal = proposal.minusDays(1);
                }
                end.setValue(proposal);
            }
            updateSummary();
        });
        end.onChange(day -> updateSummary());
        FormField startField = new FormField("From", start);
        FormField endField = new FormField("Until", end);
        card.add(startField, "gapbottom 12, wmin 0");
        card.add(endField, "gapbottom 12, wmin 0");

        summary = UI.label("Pick dates that are free on the calendar.", Fonts.regular(12.5f), Theme.TEXT_MUTED);
        summary.setIcon(Icons.get("calendar-days", 14, Theme.TEXT_MUTED));
        summary.setIconTextGap(6);
        card.add(summary, "span 2, gapbottom 14");

        JTextArea message = Inputs.area("Add a note for " + it.getOwnerName().split(" ")[0] + " (optional): why you need it, when you can pick it up…", 3);
        Inputs.limit(message, 300);
        card.add(new FormField("Message", "Optional", Inputs.areaScroll(message)), "span 2, h 118!, gapbottom 16");

        submit = new LLButton("Request to borrow", LLButton.Variant.PRIMARY, LLButton.Size.LG, "send");
        submit.addActionListener(e -> {
            boolean ok = true;
            if (start.getValue() == null) {
                startField.setError("Pick a start date.");
                start.setError(true);
                ok = false;
            } else {
                startField.setError(null);
            }
            if (end.getValue() == null) {
                endField.setError("Pick an end date.");
                end.setError(true);
                ok = false;
            } else {
                endField.setError(null);
            }
            if (ok) {
                controller.requestBorrow(start.getValue(), end.getValue(), message.getText());
            }
        });
        card.add(submit, "span 2, h 46!");
        JLabel note = UI.label("You'll get a pickup QR code once approved.", Fonts.regular(12f), Theme.TEXT_MUTED);
        note.setIcon(Icons.get("shield-check", 13, Theme.SUCCESS));
        note.setIconTextGap(6);
        card.add(note, "span 2, gaptop 12, growx 0, align center");
        return card;
    }

    private boolean crossesBooking(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return false;
        }
        for (DateRange r : booked) {
            if (r.overlaps(from, to)) {
                return true;
            }
        }
        return false;
    }

    private void updateSummary() {
        if (start.getValue() != null && end.getValue() != null) {
            long days = ChronoUnit.DAYS.between(start.getValue(), end.getValue()) + 1;
            summary.setText(DateUtil.days(days) + "  ·  " + DateUtil.dayDate(start.getValue()) + "  →  " + DateUtil.dayDate(end.getValue()));
            summary.setForeground(Theme.PRIMARY_TEXT);
            summary.setIcon(Icons.get("calendar-check", 14, Theme.PRIMARY));
            start.setRange(start.getValue(), end.getValue());
            end.setRange(start.getValue(), end.getValue());
            calendar.setRange(start.getValue(), end.getValue());
            calendar.setMonth(YearMonth.from(start.getValue()));
        }
    }

    public void setSubmitting(boolean busy) {
        if (submit != null) {
            submit.setEnabled(!busy);
            submit.setText(busy ? "Sending request…" : "Request to borrow");
        }
    }

    private JComponent pendingPanel(BorrowRequest r) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 20, 20, 20).setFill(Theme.PRIMARY_SOFT).setBorderColor(Theme.PRIMARY_SOFT_HOVER);
        card.add(Badge.warning("Request pending"), "growx 0, gapbottom 12");
        card.add(UI.label("You asked for " + DateUtil.range(r.getStartDate(), r.getEndDate()) + " (" + DateUtil.days(r.getDays()) + ")",
                Fonts.semibold(14f), Theme.TEXT), "gapbottom 6");
        card.add(UI.label("Sent " + DateUtil.relative(r.getCreatedAt()) + ". You'll be notified when " + r.getOwnerName().split(" ")[0]
                + " responds.", Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "gapbottom 16");
        LLButton cancel = new LLButton("Withdraw request", LLButton.Variant.SECONDARY, LLButton.Size.MD, "undo-2");
        cancel.addActionListener(e -> controller.cancelRequest(r));
        card.add(cancel, "growx 0");
        return card;
    }

    private JComponent ownerPanel(Item it) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 20, 20, 20);
        card.add(UI.label("This is your listing", Fonts.semibold(15f), Theme.TEXT), "gapbottom 6");
        card.add(UI.label(it.getPendingRequests() == 0 ? "No pending requests right now."
                        : it.getPendingRequests() + (it.getPendingRequests() == 1 ? " request is" : " requests are") + " waiting for you.",
                Fonts.regular(13f), Theme.TEXT_SECONDARY), "gapbottom 16");
        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][grow,fill]"));
        LLButton edit = new LLButton("Edit listing", LLButton.Variant.SECONDARY, LLButton.Size.MD, "pencil");
        edit.addActionListener(e -> controller.edit());
        LLButton requests = new LLButton("View requests", LLButton.Variant.PRIMARY, LLButton.Size.MD, "inbox");
        requests.addActionListener(e -> controller.viewRequests());
        buttons.add(edit);
        buttons.add(requests);
        if (it.getStatus() == ItemStatus.REMOVED) {
            card.add(UI.label("Removed by an administrator: " + it.getRemovedReason(), Fonts.regular(12.5f), Theme.DANGER_TEXT), "gapbottom 12");
        } else {
            card.add(buttons);
        }
        return card;
    }

    private JComponent ownerCard(Item it) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]14[grow,fill][]", "[]2[]4[]"));
        card.setPadding(18, 18, 18, 18);
        card.add(new Avatar(it.getOwnerName(), it.getOwnerAvatar(), 48), "cell 0 0 1 3, aligny center");
        card.add(UI.label(it.getOwnerName(), Fonts.semibold(14.5f), Theme.TEXT), "cell 1 0");
        card.add(UI.label("Owner · " + (it.getOwnerDepartment() == null ? "Student" : it.getOwnerDepartment()),
                Fonts.regular(12.5f), Theme.TEXT_MUTED), "cell 1 1");
        JPanel rating = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 6", "[][]", "[center]"));
        rating.add(new RatingStars(it.getOwnerRating(), 13));
        rating.add(UI.label(it.getOwnerReviewCount() == 0 ? "No reviews yet"
                        : String.format(Locale.ROOT, "%.1f · %d %s", it.getOwnerRating(), it.getOwnerReviewCount(),
                        it.getOwnerReviewCount() == 1 ? "review" : "reviews"),
                Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        card.add(rating, "cell 1 2");
        LLButton profile = new LLButton("Profile", LLButton.Variant.SECONDARY, LLButton.Size.SM, null);
        profile.addActionListener(e -> controller.openOwner(it.getOwnerId()));
        card.add(profile, "cell 2 0 1 3, aligny center");
        return card;
    }

    // ---- helpers -------------------------------------------------------------------------

    private static RoundedPanel section(String title) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(20, 22, 22, 22);
        card.add(UI.label(title, Fonts.semibold(15.5f), Theme.TEXT), "gapbottom 12");
        return card;
    }

    private static JComponent fact(String icon, String label, String value) {
        JPanel p = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0", "[]12[grow,fill]", "[]2[]"));
        p.add(new com.lendloop.view.components.StatCard.IconTile(icon, Theme.PRIMARY, 34), "cell 0 0 1 2");
        p.add(UI.label(label, Fonts.regular(12f), Theme.TEXT_MUTED), "cell 1 0");
        p.add(UI.label(value, Fonts.semibold(13f), Theme.TEXT), "cell 1 1, wmin 0");
        return p;
    }

    private static JComponent legend(Color fill, Color border, String text) {
        JPanel p = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][]", "[center]"));
        JComponent swatch = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                java.awt.Graphics2D g2 = Gfx.smooth(g);
                g2.setColor(fill);
                g2.fill(Gfx.round(0, 0, 16, 16, 5));
                g2.setColor(border);
                g2.draw(Gfx.round(0.5, 0.5, 15, 15, 5));
                g2.dispose();
            }
        };
        swatch.setPreferredSize(new java.awt.Dimension(16, 16));
        swatch.setMinimumSize(new java.awt.Dimension(16, 16));
        p.add(swatch);
        p.add(UI.label(text, Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        return p;
    }
}

package com.lendloop.view.screens;

import com.lendloop.controller.QrController;
import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrVerification;
import com.lendloop.service.QrService;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Anim;
import com.lendloop.view.components.Avatar;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.StatCard;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.List;

/** QR verification centre. */
public class QrView extends JPanel {

    private final QrController controller;
    private final JTextField code = Inputs.text("Type a code, e.g. K7QX-2MPA-9DHT", "keyboard");
    private final JPanel result = UI.transparent(new BorderLayout());
    private final JPanel side = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 18, fillx", "[grow,fill]"));
    private LLButton confirmButton;

    public QrView(QrController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(new PageHeader("QR Handoff", "Every pickup and return is verified in person with a single-use QR code."), "gapbottom 22");
        JPanel columns = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 24, fillx", "[grow,fill][380!]", "[top]"));
        columns.add(verifyCard(), "wmin 0");
        columns.add(side);
        side.add(new LoadingPanel("Loading…"));
        page.add(columns);
        add(UI.scroll(page));
        showIdle();
    }

    private JComponent verifyCard() {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(24, 24, 24, 24);
        card.add(UI.label("Verify a handoff", Fonts.semibold(17f), Theme.TEXT), "gapbottom 4");
        card.add(UI.label("Lending something? Scan the borrower's code to record the pickup or the return.",
                Fonts.regular(13f), Theme.TEXT_SECONDARY), "gapbottom 20");

        JPanel methods = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 12, fillx", "[grow,fill][grow,fill][grow,fill]"));
        methods.add(method("camera", Theme.PRIMARY, "Scan with camera", "Use your webcam", controller::scanWithCamera));
        methods.add(method("image", new Color(0x0EA5E9), "Upload QR image", "Photo or screenshot", controller::scanFromFile));
        methods.add(method("keyboard", new Color(0x14B8A6), "Enter the code", "12 characters", () -> code.requestFocusInWindow()));
        card.add(methods, "gapbottom 18");

        JPanel manual = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][]", "[center]"));
        Inputs.limit(code, 40);
        code.addActionListener(e -> lookupTyped());
        manual.add(code, "h 42!");
        LLButton lookup = new LLButton("Look up", LLButton.Variant.PRIMARY, LLButton.Size.MD, "search");
        lookup.addActionListener(e -> lookupTyped());
        manual.add(lookup, "h 42!");
        card.add(manual, "gapbottom 20");
        card.add(UI.divider(), "h 1!, gapbottom 20");
        card.add(result);
        return card;
    }

    private void lookupTyped() {
        String text = code.getText().trim();
        if (!text.isEmpty()) {
            controller.lookup(text);
        }
    }

    private JComponent method(String icon, Color color, String title, String subtitle, Runnable action) {
        RoundedPanel tile = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0", "[grow,fill]"));
        tile.setRadius(12).setFill(Theme.SURFACE_MUTED).setPadding(16, 16, 16, 16);
        tile.add(new StatCard.IconTile(icon, color, 38), "growx 0, gapbottom 12");
        tile.add(UI.label(title, Fonts.semibold(13.5f), Theme.TEXT), "gapbottom 2");
        tile.add(UI.label(subtitle, Fonts.regular(12f), Theme.TEXT_MUTED));
        UI.onClick(tile, action);
        Anim.Hover hover = Anim.Hover.install(tile);
        hover.onChange(() -> {
            tile.setFill(Theme.mix(Theme.SURFACE_MUTED, Theme.tint(color, 0.9), hover.value()));
            tile.setBorderColor(Theme.mix(Theme.BORDER, Theme.tint(color, 0.5), hover.value()));
        });
        return tile;
    }

    // ---- result states -------------------------------------------------------------------

    private void setResult(JComponent component) {
        result.removeAll();
        result.add(component);
        result.revalidate();
        result.repaint();
    }

    private void showIdle() {
        JPanel idle = UI.transparent(new MigLayout("novisualpadding, insets 18 0 18 0, wrap 1, gap 0, fillx", "[center]"));
        idle.add(new EmptyState.IconBubble("scan-qr-code", 56), "gapbottom 12");
        idle.add(UI.label("Scan or enter a code to see the handoff details here.", Fonts.regular(13f), Theme.TEXT_MUTED));
        setResult(idle);
    }

    public void showLookingUp() {
        setResult(new LoadingPanel("Checking the code…"));
    }

    public void showProblem(String message) {
        RoundedPanel box = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 12", "[][grow,fill][]", "[center]"));
        box.setFill(Theme.DANGER_SOFT).setBorderColor(new Color(0xFECACA)).setRadius(12).setPadding(16, 16, 16, 16);
        box.add(new StatCard.IconTile("circle-x", Theme.DANGER, 36));
        JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 2", "[grow,fill]"));
        text.add(UI.label("Can't verify this code", Fonts.semibold(14f), Theme.DANGER_TEXT));
        text.add(UI.paragraph(message, Fonts.regular(13f), Theme.DANGER_TEXT), "wmin 0");
        box.add(text, "wmin 0");
        LLButton reset = new LLButton("Try again", LLButton.Variant.SECONDARY, LLButton.Size.SM, "rotate-ccw");
        reset.addActionListener(e -> {
            code.setText("");
            showIdle();
        });
        box.add(reset);
        setResult(box);
    }

    public void showPreview(QrService.Preview preview) {
        Loan loan = preview.loan();
        QrVerification qr = preview.code();
        if (!preview.canVerify()) {
            showProblem(preview.problem());
            return;
        }
        boolean pickup = qr.getPurpose() == QrPurpose.PICKUP;
        JPanel panel = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        RoundedPanel details = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]16[grow,fill]", "[top]"));
        details.setRadius(14).setPadding(16, 16, 16, 16).setFill(Theme.SURFACE_MUTED);
        details.add(new ItemImage(loan.getImagePath(), Theme.PRIMARY, "package", 76, 76), "w 76!, h 76!");
        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        JPanel top = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][]", "[center]"));
        top.add(pickup ? Badge.info("Pickup") : Badge.success("Return"));
        top.add(UI.label("Code " + qr.getDisplayCode(), Fonts.regular(12.5f), Theme.TEXT_MUTED));
        info.add(top, "gapbottom 8");
        info.add(UI.label(loan.getItemTitle(), Fonts.semibold(15f), Theme.TEXT), "gapbottom 8");
        JPanel who = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8", "[][]", "[center]"));
        who.add(new Avatar(loan.getBorrowerName(), null, 22));
        who.add(UI.label("Borrower: " + loan.getBorrowerName(), Fonts.regular(13f), Theme.TEXT_SECONDARY));
        info.add(who, "gapbottom 6");
        info.add(UI.iconText("calendar-days", DateUtil.range(loan.getStartDate(), loan.getEndDate())
                + (pickup ? "  ·  due back " + DateUtil.date(loan.getEndDate())
                : "  ·  " + (loan.isOverdue() ? DateUtil.dueText(loan.getEndDate()) : "on time")),
                Fonts.regular(12.5f), loan.isOverdue() ? Theme.DANGER_TEXT : Theme.TEXT_SECONDARY));
        details.add(info, "wmin 0");
        panel.add(details, "gapbottom 14");

        JLabel hint = UI.label(pickup ? "Hand the item to " + loan.getBorrowerName().split(" ")[0] + ", then confirm. The pickup time is recorded."
                : "Check the item is complete and undamaged, then confirm the return.", Fonts.regular(12.5f), Theme.TEXT_SECONDARY);
        hint.setIcon(Icons.get("info", 14, Theme.TEXT_MUTED));
        hint.setIconTextGap(6);
        panel.add(hint, "gapbottom 14");
        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[][]"));
        confirmButton = new LLButton(pickup ? "Confirm pickup" : "Confirm return", LLButton.Variant.SUCCESS, LLButton.Size.LG, "circle-check");
        confirmButton.addActionListener(e -> controller.confirm());
        LLButton cancel = new LLButton("Cancel", LLButton.Variant.SECONDARY, LLButton.Size.LG, null);
        cancel.addActionListener(e -> {
            code.setText("");
            showIdle();
        });
        buttons.add(confirmButton);
        buttons.add(cancel);
        panel.add(buttons);
        setResult(panel);
    }

    public void setConfirming(boolean busy) {
        if (confirmButton != null) {
            confirmButton.setEnabled(!busy);
            confirmButton.setText(busy ? "Confirming…" : confirmButton.getText());
        }
    }

    public void showSuccess(QrService.Result r) {
        boolean pickup = r.purpose() == QrPurpose.PICKUP;
        Loan loan = r.loan();
        RoundedPanel box = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[center]"));
        box.setFill(Theme.SUCCESS_SOFT).setBorderColor(new Color(0xA7F3D0)).setRadius(14).setPadding(26, 20, 24, 20);
        box.add(new StatCard.IconTile("circle-check", Theme.SUCCESS, 52), "gapbottom 14");
        box.add(UI.label(pickup ? "Pickup confirmed" : "Return confirmed", Fonts.semibold(18f), Theme.SUCCESS_TEXT), "gapbottom 6");
        String when = DateUtil.dateTime(pickup ? loan.getPickedUpAt() : loan.getReturnedAt());
        box.add(UI.label(loan.getItemTitle() + "  ·  " + loan.getBorrowerName() + "  ·  " + when,
                Fonts.regular(13f), Theme.SUCCESS_TEXT), "gapbottom 6");
        box.add(UI.label(pickup ? "Due back " + DateUtil.date(loan.getEndDate()) + ". A return code was sent to the borrower."
                        : (r.late() ? "It came back after the due date; this is reflected in their reliability score."
                        : "Returned on time. Don't forget to rate the borrower."),
                Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "gapbottom 16");
        LLButton next = new LLButton("Verify another", LLButton.Variant.SECONDARY, LLButton.Size.MD, "scan-qr-code");
        next.addActionListener(e -> {
            code.setText("");
            showIdle();
        });
        box.add(next);
        setResult(box);
        Anim.run(300, t -> box.setShadowOpacity((float) (0.12 * (1 - t))), null);
    }

    // ---- side panels ---------------------------------------------------------------------

    public void renderSide(QrController.Data d) {
        side.removeAll();
        side.add(myCodes(d.myCodes()));
        side.add(expected(d.expected()));
        side.add(recent(d.recent()));
        side.revalidate();
        side.repaint();
    }

    private JComponent myCodes(List<Loan> loans) {
        RoundedPanel card = sideCard("Your handoff codes", "Show these when you pick up or return an item.");
        if (loans.isEmpty()) {
            card.add(UI.label("No active borrowings.", Fonts.regular(13f), Theme.TEXT_MUTED), "gaptop 4");
        }
        for (Loan loan : loans) {
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 8 0 8 0, gap 0, fillx", "[]12[grow,fill]10[]", "[center]"));
            row.add(new StatCard.IconTile("qr-code", loan.getState() == LoanState.AWAITING_PICKUP ? Theme.PRIMARY : Theme.SUCCESS, 36));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 2", "[grow,fill]"));
            text.add(UI.label(UI.shorten(loan.getItemTitle(), 30), Fonts.semibold(13f), Theme.TEXT), "wmin 0");
            text.add(UI.label((loan.getState() == LoanState.AWAITING_PICKUP ? "Pickup code" : "Return code") + " · "
                    + loan.getLenderName(), Fonts.regular(12f), Theme.TEXT_MUTED), "wmin 0");
            row.add(text, "wmin 0");
            LLButton show = new LLButton("Show", LLButton.Variant.SOFT, LLButton.Size.SM, null);
            show.addActionListener(e -> controller.showCode(loan));
            row.add(show);
            card.add(row);
        }
        return card;
    }

    private JComponent expected(List<Loan> loans) {
        RoundedPanel card = sideCard("Handoffs to verify", "Items of yours waiting for a pickup or return scan.");
        if (loans.isEmpty()) {
            card.add(UI.label("Nothing to verify right now.", Fonts.regular(13f), Theme.TEXT_MUTED), "gaptop 4");
        }
        for (Loan loan : loans) {
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 8 0 8 0, gap 0, fillx", "[]12[grow,fill]", "[center]"));
            row.add(new Avatar(loan.getBorrowerName(), null, 34));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 2", "[grow,fill]"));
            text.add(UI.label(UI.shorten(loan.getItemTitle(), 32), Fonts.semibold(13f), Theme.TEXT), "wmin 0");
            String what = loan.getState() == LoanState.AWAITING_PICKUP ? "Pickup by " : "Return from ";
            text.add(UI.label(what + loan.getBorrowerName() + (loan.isOverdue() ? " · overdue" : ""), Fonts.regular(12f),
                    loan.isOverdue() ? Theme.DANGER_TEXT : Theme.TEXT_MUTED), "wmin 0");
            row.add(text, "wmin 0");
            card.add(row);
        }
        return card;
    }

    private JComponent recent(List<QrVerification> list) {
        RoundedPanel card = sideCard("Recent verifications", null);
        if (list.isEmpty()) {
            card.add(UI.label("Codes you verify will be listed here.", Fonts.regular(13f), Theme.TEXT_MUTED), "gaptop 4");
        }
        for (QrVerification q : list) {
            JPanel row = UI.transparent(new MigLayout("novisualpadding, insets 6 0 6 0, gap 0, fillx", "[]12[grow,fill]", "[center]"));
            row.add(UI.icon(q.getPurpose() == QrPurpose.PICKUP ? "package-open" : "package-check", 18,
                    q.getPurpose() == QrPurpose.PICKUP ? Theme.PRIMARY : Theme.SUCCESS));
            JPanel text = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 1", "[grow,fill]"));
            text.add(UI.label(q.getPurpose().getLabel() + " · " + UI.shorten(q.getItemTitle(), 30), Fonts.semibold(12.5f), Theme.TEXT), "wmin 0");
            text.add(UI.label(q.getBorrowerName() + " · " + DateUtil.relative(q.getVerifiedAt()), Fonts.regular(12f), Theme.TEXT_MUTED));
            row.add(text, "wmin 0");
            card.add(row);
        }
        return card;
    }

    private static RoundedPanel sideCard(String title, String subtitle) {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        card.setPadding(18, 20, 14, 20);
        card.add(UI.label(title, Fonts.semibold(15f), Theme.TEXT), subtitle == null ? "gapbottom 8" : "gapbottom 2");
        if (subtitle != null) {
            card.add(UI.label(subtitle, Fonts.regular(12.5f), Theme.TEXT_MUTED), "gapbottom 8");
        }
        return card;
    }
}

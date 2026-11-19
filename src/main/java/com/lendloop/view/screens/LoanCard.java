package com.lendloop.view.screens;

import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.ItemImage;
import com.lendloop.view.components.ProgressLine;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Icons;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.time.LocalDate;
import java.util.List;

/** One loan (borrowed or lent) with dates, countdown, status and actions. */
public class LoanCard extends RoundedPanel {

    public LoanCard(Loan loan, boolean viewerIsBorrower, List<JComponent> actions, Runnable openItem) {
        super(new MigLayout("novisualpadding, insets 0, gap 0, fillx", "[]18[grow,fill]18[]", "[top]"));
        setPadding(16, 16, 16, 18);

        ItemImage thumb = new ItemImage(loan.getImagePath(), Theme.PRIMARY, "package", 84, 84);
        UI.onClick(thumb, openItem);
        add(thumb, "w 84!, h 84!");

        JPanel info = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 0, wrap 1, fillx", "[grow,fill]"));
        JPanel titleRow = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "[][]", "[center]"));
        JLabel title = UI.label(UI.shorten(loan.getItemTitle(), 52), Fonts.semibold(15f), Theme.TEXT);
        UI.onClick(title, openItem);
        titleRow.add(title);
        titleRow.add(Badge.of(loan.getState()));
        info.add(titleRow, "gapbottom 4");
        String counterpart = viewerIsBorrower ? "from " + loan.getLenderName() : "lent to " + loan.getBorrowerName();
        info.add(UI.label(counterpart + "  ·  " + loan.getCategoryName(), Fonts.regular(12.5f), Theme.TEXT_SECONDARY), "gapbottom 10");

        JPanel facts = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 18"));
        facts.add(UI.iconText("calendar-days", DateUtil.range(loan.getStartDate(), loan.getEndDate()) + " · "
                + DateUtil.days(loan.getTotalDays()), Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
        LoanState state = loan.getState();
        switch (state) {
            case AWAITING_PICKUP:
                facts.add(UI.iconText("hourglass", loan.getStartDate().isAfter(LocalDate.now())
                        ? "Pickup from " + DateUtil.dayDate(loan.getStartDate()) : "Ready for pickup", Fonts.semibold(12.5f), Theme.PRIMARY_TEXT));
                break;
            case ACTIVE:
            case OVERDUE:
                Color c = state == LoanState.OVERDUE ? Theme.DANGER_TEXT : loan.getDaysRemaining() <= 1 ? Theme.WARNING_TEXT : Theme.SUCCESS_TEXT;
                facts.add(UI.iconText("timer", DateUtil.dueText(loan.getEndDate()), Fonts.semibold(12.5f), c));
                facts.add(UI.iconText("package-check", "Picked up " + DateUtil.dateTime(loan.getPickedUpAt()), Fonts.regular(12.5f), Theme.TEXT_MUTED));
                break;
            case COMPLETED:
                facts.add(UI.iconText("circle-check", "Returned " + DateUtil.dateTime(loan.getReturnedAt()),
                        Fonts.regular(12.5f), Theme.TEXT_SECONDARY));
                if (loan.wasReturnedLate()) {
                    facts.add(UI.iconText("triangle-alert", "Returned late", Fonts.semibold(12.5f), Theme.WARNING_TEXT));
                }
                break;
            default:
                facts.add(UI.iconText("ban", "Cancelled before pickup", Fonts.regular(12.5f), Theme.TEXT_MUTED));
        }
        info.add(facts);
        if (state == LoanState.ACTIVE || state == LoanState.OVERDUE) {
            Color barColor = state == LoanState.OVERDUE ? Theme.DANGER : loan.getDaysRemaining() <= 1 ? Theme.WARNING : Theme.PRIMARY;
            info.add(new ProgressLine(loan.getProgress(), barColor, 6), "gaptop 12, w 320!, h 6!");
        }
        if (loan.getReturnNote() != null && state == LoanState.COMPLETED) {
            JLabel note = UI.label("Owner's note: “" + loan.getReturnNote() + "”", Fonts.regular(12.5f), Theme.TEXT_MUTED);
            note.setIcon(Icons.get("message-square", 13, Theme.TEXT_MUTED));
            note.setIconTextGap(6);
            info.add(note, "gaptop 10");
        }
        add(info, "wmin 0");

        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 8", "[fill]"));
        for (JComponent action : actions) {
            buttons.add(action);
        }
        add(buttons, "aligny center");
    }
}

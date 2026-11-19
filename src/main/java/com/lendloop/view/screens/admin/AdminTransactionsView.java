package com.lendloop.view.screens.admin;

import com.lendloop.controller.AdminController;
import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.ListTableModel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.Tables;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/** Every borrowing transaction, filterable by state. */
public class AdminTransactionsView extends JPanel {

    private static final LoanState[] STATES = {null, LoanState.AWAITING_PICKUP, LoanState.ACTIVE, LoanState.OVERDUE,
            LoanState.COMPLETED, LoanState.CANCELLED};

    private final AdminController controller;
    private final SegmentedControl filter = new SegmentedControl("All", "Awaiting pickup", "Active", "Overdue", "Completed", "Cancelled");
    private final JTextField search = Inputs.search("Search item, borrower or lender");
    private final ListTableModel<Loan> model = new ListTableModel<>();
    private final JTable table = new JTable(model);
    private final JLabel count = UI.label(" ", Fonts.regular(13f), Theme.TEXT_SECONDARY);

    public AdminTransactionsView(AdminController controller) {
        super(new MigLayout("novisualpadding, insets 28 32 28 32, wrap 1, gap 0, fill", "[grow,fill]", "[][][grow,fill]"));
        this.controller = controller;
        setOpaque(false);
        add(new PageHeader("Transactions", "Monitor pickups, returns and overdue loans.", count), "gapbottom 18");
        JPanel bar = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 12, fillx", "[][grow,fill]", "[center]"));
        bar.add(filter);
        bar.add(search, "h 38!, wmin 200");
        add(bar, "gapbottom 14");

        model.column("Item", l -> l)
                .column("Borrower", Loan::getBorrowerName)
                .column("Lender", Loan::getLenderName)
                .column("Period", l -> DateUtil.range(l.getStartDate(), l.getEndDate()))
                .column("Status", l -> l)
                .column("Picked up", l -> DateUtil.dateTime(l.getPickedUpAt()))
                .column("Returned", l -> l.getReturnedAt() == null ? "—"
                        : DateUtil.dateTime(l.getReturnedAt()) + (l.wasReturnedLate() ? "  (late)" : ""));
        Tables.style(table);
        table.getColumnModel().getColumn(0).setCellRenderer(new Tables.TwoLineRenderer(o -> {
            Loan l = (Loan) o;
            return new String[]{l.getItemTitle(), l.getCategoryName() + "  ·  #" + l.getId()};
        }));
        table.getColumnModel().getColumn(4).setCellRenderer(new Tables.BadgeRenderer(o -> Badge.of(((Loan) o).getState())));
        for (int c : new int[]{1, 2, 3, 5, 6}) {
            table.getColumnModel().getColumn(c).setCellRenderer(new Tables.TextRenderer(c != 1 && c != 2));
        }
        int[] widths = {320, 140, 140, 120, 140, 140, 150};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        add(Tables.card(table), "grow");

        filter.onChange(i -> refresh());
        Timer debounce = new Timer(300, e -> refresh());
        debounce.setRepeats(false);
        Inputs.onChange(search, debounce::restart);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.getSelectedRow();
                if (e.getClickCount() == 2 && row >= 0) {
                    controller.viewItem(model.getRow(row).getItemId());
                }
            }
        });
    }

    private void refresh() {
        controller.searchTransactions(state(), query());
    }

    public LoanState state() {
        return STATES[filter.getSelected()];
    }

    public String query() {
        return search.getText().trim();
    }

    public void render(List<Loan> loans) {
        model.setRows(loans);
        count.setText(loans.size() + (loans.size() == 1 ? " transaction" : " transactions"));
    }
}

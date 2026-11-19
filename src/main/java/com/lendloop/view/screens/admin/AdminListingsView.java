package com.lendloop.view.screens.admin;

import com.lendloop.controller.AdminController;
import com.lendloop.model.Item;
import com.lendloop.model.ItemStatus;
import com.lendloop.utils.DateUtil;
import com.lendloop.view.components.Badge;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.ListTableModel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.Tables;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/** All listings with moderation actions (remove / restore). */
public class AdminListingsView extends JPanel {

    private final AdminController controller;
    private final JTextField search = Inputs.search("Search by item or owner");
    private final JComboBox<Object> status = Inputs.combo("Any status", ItemStatus.AVAILABLE, ItemStatus.PAUSED,
            ItemStatus.REMOVED, ItemStatus.DELETED);
    private final ListTableModel<Item> model = new ListTableModel<>();
    private final JTable table = new JTable(model);
    private final JLabel count = UI.label(" ", Fonts.regular(13f), Theme.TEXT_SECONDARY);
    private final LLButton view = new LLButton("View", LLButton.Variant.SECONDARY, LLButton.Size.SM, "eye");
    private final LLButton remove = new LLButton("Remove", LLButton.Variant.DANGER_SOFT, LLButton.Size.SM, "ban");

    public AdminListingsView(AdminController controller) {
        super(new MigLayout("novisualpadding, insets 28 32 28 32, wrap 1, gap 0, fill", "[grow,fill]", "[][][grow,fill]"));
        this.controller = controller;
        setOpaque(false);
        add(new PageHeader("Listings", "Monitor items and remove anything inappropriate.", count), "gapbottom 18");

        RoundedPanel bar = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][190!,fill]16[][]", "[center]"));
        bar.setPadding(12, 14, 12, 14);
        bar.add(search, "h 40!");
        bar.add(status, "h 40!");
        bar.add(view);
        bar.add(remove);
        add(bar, "gapbottom 14");

        model.column("Item", i -> i)
                .column("Owner", Item::getOwnerName)
                .column("Status", i -> i)
                .column("Condition", i -> i.getCondition().getLabel())
                .column("Borrowed", i -> i.getTimesBorrowed() + "×")
                .column("Listed", i -> DateUtil.date(i.getCreatedAt().toLocalDate()));
        Tables.style(table);
        table.getColumnModel().getColumn(0).setCellRenderer(new Tables.TwoLineRenderer(o -> {
            Item i = (Item) o;
            return new String[]{i.getTitle(), i.getCategoryName() + (i.getRemovedReason() != null ? "  ·  " + i.getRemovedReason() : "")};
        }));
        table.getColumnModel().getColumn(2).setCellRenderer(new Tables.BadgeRenderer(o -> Badge.of(((Item) o).getStatus())));
        for (int c : new int[]{3, 4, 5}) {
            table.getColumnModel().getColumn(c).setCellRenderer(new Tables.TextRenderer(true));
        }
        int[] widths = {380, 160, 150, 100, 90, 120};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        add(Tables.card(table), "grow");

        Timer debounce = new Timer(300, e -> refresh());
        debounce.setRepeats(false);
        Inputs.onChange(search, debounce::restart);
        status.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> updateActions());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && selected() != null) {
                    controller.viewItem(selected().getId());
                }
            }
        });
        view.addActionListener(e -> controller.viewItem(selected().getId()));
        remove.addActionListener(e -> {
            Item i = selected();
            if (i.getStatus() == ItemStatus.REMOVED) {
                controller.restoreListing(i);
            } else {
                controller.removeListing(i);
            }
        });
        updateActions();
    }

    private Item selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.getRow(table.convertRowIndexToModel(row));
    }

    private void updateActions() {
        Item i = selected();
        view.setEnabled(i != null);
        remove.setEnabled(i != null && i.getStatus() != ItemStatus.DELETED);
        if (i != null) {
            boolean removed = i.getStatus() == ItemStatus.REMOVED;
            remove.setText(removed ? "Restore" : "Remove");
            remove.setVariant(removed ? LLButton.Variant.SOFT : LLButton.Variant.DANGER_SOFT);
            remove.setIconName(removed ? "rotate-ccw" : "ban");
            remove.revalidate();
        }
    }

    private void refresh() {
        controller.searchListings(query(), status());
    }

    public String query() {
        return search.getText().trim();
    }

    public ItemStatus status() {
        return status.getSelectedItem() instanceof ItemStatus ? (ItemStatus) status.getSelectedItem() : null;
    }

    public void render(List<Item> items) {
        model.setRows(items);
        count.setText(items.size() + (items.size() == 1 ? " listing" : " listings"));
        updateActions();
    }
}

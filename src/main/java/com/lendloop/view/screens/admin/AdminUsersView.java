package com.lendloop.view.screens.admin;

import com.lendloop.controller.AdminController;
import com.lendloop.model.Role;
import com.lendloop.model.User;
import com.lendloop.model.UserStatus;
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

/** User directory with search, filters and account actions. */
public class AdminUsersView extends JPanel {

    private final AdminController controller;
    private final JTextField search = Inputs.search("Search by name or email");
    private final JComboBox<Object> role = Inputs.combo("All roles", Role.STUDENT, Role.ADMIN);
    private final JComboBox<Object> status = Inputs.combo("Any status", UserStatus.ACTIVE, UserStatus.SUSPENDED);
    private final ListTableModel<User> model = new ListTableModel<>();
    private final JTable table = new JTable(model);
    private final JLabel count = UI.label(" ", Fonts.regular(13f), Theme.TEXT_SECONDARY);
    private final LLButton view = new LLButton("View profile", LLButton.Variant.SECONDARY, LLButton.Size.SM, "user-round");
    private final LLButton suspend = new LLButton("Suspend", LLButton.Variant.DANGER_SOFT, LLButton.Size.SM, "ban");
    private final LLButton role2 = new LLButton("Make admin", LLButton.Variant.SECONDARY, LLButton.Size.SM, "shield-check");

    public AdminUsersView(AdminController controller) {
        super(new MigLayout("novisualpadding, insets 28 32 28 32, wrap 1, gap 0, fill", "[grow,fill]", "[][][grow,fill]"));
        this.controller = controller;
        setOpaque(false);
        add(new PageHeader("Users", "Everyone registered on LendLoop.", count), "gapbottom 18");

        RoundedPanel bar = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][170!,fill][170!,fill]16[][][]", "[center]"));
        bar.setPadding(12, 14, 12, 14);
        bar.add(search, "h 40!");
        bar.add(role, "h 40!");
        bar.add(status, "h 40!");
        bar.add(view);
        bar.add(role2);
        bar.add(suspend);
        add(bar, "gapbottom 14");

        model.column("User", u -> u)
                .column("Department", u -> u.getDepartmentCode() == null ? "—" : u.getDepartmentCode() + (u.getYearOfStudy() == null ? "" : " · Y" + u.getYearOfStudy()))
                .column("Role", u -> u)
                .column("Status", u -> u)
                .column("Rating", u -> new double[]{u.getAvgRating(), u.getReviewCount()})
                .column("Items", User::getItemCount)
                .column("Loans", User::getLoanCount)
                .column("Joined", u -> DateUtil.date(u.getCreatedAt().toLocalDate()));
        Tables.style(table);
        table.getColumnModel().getColumn(0).setCellRenderer(new Tables.PersonRenderer(o -> {
            User u = (User) o;
            return new String[]{u.getFullName(), u.getEmail(), u.getAvatarPath()};
        }));
        table.getColumnModel().getColumn(2).setCellRenderer(new Tables.BadgeRenderer(o ->
                ((User) o).isAdmin() ? Badge.info("Admin") : Badge.neutral("Student")));
        table.getColumnModel().getColumn(3).setCellRenderer(new Tables.BadgeRenderer(o ->
                ((User) o).isSuspended() ? Badge.danger("Suspended") : Badge.success("Active")));
        table.getColumnModel().getColumn(4).setCellRenderer(new Tables.RatingRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(new Tables.TextRenderer(true));
        table.getColumnModel().getColumn(6).setCellRenderer(new Tables.TextRenderer(true));
        table.getColumnModel().getColumn(7).setCellRenderer(new Tables.TextRenderer(true));
        int[] widths = {300, 110, 100, 110, 130, 70, 70, 120};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        add(Tables.card(table), "grow");

        Timer debounce = new Timer(300, e -> refresh());
        debounce.setRepeats(false);
        Inputs.onChange(search, debounce::restart);
        role.addActionListener(e -> refresh());
        status.addActionListener(e -> refresh());
        table.getSelectionModel().addListSelectionListener(e -> updateActions());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && selected() != null) {
                    controller.viewProfile(selected().getId());
                }
            }
        });
        view.addActionListener(e -> controller.viewProfile(selected().getId()));
        suspend.addActionListener(e -> {
            User u = selected();
            if (u.isSuspended()) {
                controller.reactivate(u);
            } else {
                controller.suspend(u);
            }
        });
        role2.addActionListener(e -> controller.toggleAdmin(selected()));
        updateActions();
    }

    private User selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.getRow(table.convertRowIndexToModel(row));
    }

    private void updateActions() {
        User u = selected();
        view.setEnabled(u != null);
        suspend.setEnabled(u != null && !u.isAdmin());
        role2.setEnabled(u != null);
        if (u != null) {
            suspend.setText(u.isSuspended() ? "Reactivate" : "Suspend");
            suspend.setVariant(u.isSuspended() ? LLButton.Variant.SOFT : LLButton.Variant.DANGER_SOFT);
            role2.setText(u.isAdmin() ? "Remove admin" : "Make admin");
        }
        suspend.revalidate();
        role2.revalidate();
    }

    private void refresh() {
        controller.searchUsers(query(), role(), status());
    }

    public String query() {
        return search.getText().trim();
    }

    public Role role() {
        return role.getSelectedItem() instanceof Role ? (Role) role.getSelectedItem() : null;
    }

    public UserStatus status() {
        return status.getSelectedItem() instanceof UserStatus ? (UserStatus) status.getSelectedItem() : null;
    }

    public void render(List<User> users) {
        model.setRows(users);
        count.setText(users.size() + (users.size() == 1 ? " user" : " users"));
        updateActions();
    }
}

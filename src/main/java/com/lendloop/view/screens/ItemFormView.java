package com.lendloop.view.screens;

import com.lendloop.controller.ItemFormController;
import com.lendloop.model.Category;
import com.lendloop.model.Item;
import com.lendloop.model.ItemCondition;
import com.lendloop.model.User;
import com.lendloop.view.components.FormField;
import com.lendloop.view.components.ImageDropZone;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.ItemCard;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.SegmentedControl;
import com.lendloop.view.components.Toast;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/** "List an item" / "Edit listing" form with a live preview of the marketplace card. */
public class ItemFormView extends JPanel {

    private static final ItemCondition[] CONDITIONS = ItemCondition.values();

    private final ItemFormController controller;
    private final boolean editing;
    private final User me;

    private final ImageDropZone photo = new ImageDropZone();
    private final JTextField title = Inputs.text("e.g. Casio fx-991EX scientific calculator");
    private final JComboBox<Category> category = Inputs.combo();
    private final SegmentedControl condition = new SegmentedControl("New", "Like new", "Good", "Fair");
    private final JTextArea description = Inputs.area("What is it, what's included, anything borrowers should know…", 5);
    private final JSpinner maxDays = Inputs.number(7, 1, 30);
    private final JTextField location = Inputs.text("e.g. CSE Block lobby", "map-pin");
    private final JTextArea terms = Inputs.area("e.g. Please return it charged. No food near the keyboard.", 3);
    private final JLabel descriptionCount = UI.label("0 / 2000", Fonts.regular(11.5f), Theme.TEXT_MUTED);

    private final FormField titleField = new FormField("Title", title);
    private final FormField categoryField = new FormField("Category", category);
    private final FormField descriptionField = new FormField("Description", Inputs.areaScroll(description));
    private final FormField locationField = new FormField("Pickup location", location);

    private final JPanel previewHolder = UI.transparent(new BorderLayout());
    private LLButton save;
    private Item existing;

    public ItemFormView(ItemFormController controller, boolean editing, User me) {
        super(new BorderLayout());
        this.controller = controller;
        this.editing = editing;
        this.me = me;
        setOpaque(false);
        add(new LoadingPanel("Preparing the form…"));
    }

    public void render(ItemFormController.Data d) {
        removeAll();
        existing = d.item();
        for (Category c : d.categories()) {
            category.addItem(c);
        }
        category.setSelectedIndex(-1);
        Inputs.placeholder(category, "Choose a category");
        condition.setSelected(2, false);
        Inputs.limit(title, 120);
        Inputs.limit(description, 2000);
        Inputs.limit(location, 120);
        Inputs.limit(terms, 500);

        if (existing != null) {
            title.setText(existing.getTitle());
            for (int i = 0; i < category.getItemCount(); i++) {
                if (category.getItemAt(i).getId() == existing.getCategoryId()) {
                    category.setSelectedIndex(i);
                }
            }
            condition.setSelected(existing.getCondition().ordinal(), false);
            description.setText(existing.getDescription());
            maxDays.setValue(existing.getMaxBorrowDays());
            location.setText(existing.getPickupLocation());
            terms.setText(existing.getBorrowingTerms() == null ? "" : existing.getBorrowingTerms());
            photo.setExisting(existing.getImagePath());
        }

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(new PageHeader(editing ? "Edit listing" : "List an item",
                editing ? "Update the details students see on your listing."
                        : "Share something you own. It's free to borrow and you stay in control."), "gapbottom 22");

        JPanel columns = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 24, fillx", "[grow,fill][320!]", "[top]"));
        columns.add(form(), "wmin 0");
        columns.add(preview());
        page.add(columns);
        add(UI.scroll(page));

        Runnable refresh = this::updatePreview;
        Inputs.onChange(title, refresh);
        Inputs.onChange(location, refresh);
        Inputs.onChange(description, () -> {
            descriptionCount.setText(description.getText().length() + " / 2000");
            refresh.run();
        });
        category.addActionListener(e -> refresh.run());
        condition.onChange(i -> refresh.run());
        maxDays.addChangeListener(e -> refresh.run());
        photo.onChange(refresh);
        photo.onError(Toast::warning);
        descriptionCount.setText(description.getText().length() + " / 2000");
        updatePreview();
        revalidate();
        repaint();
    }

    private JComponent form() {
        RoundedPanel card = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 2, gap 0, fillx", "[grow,fill]16[grow,fill]"));
        card.setPadding(24, 24, 24, 24);
        card.add(UI.label("Photo", Fonts.semibold(12.5f), Theme.TEXT), "span 2, gapbottom 6");
        card.add(photo, "span 2, h 230!, gapbottom 6");
        card.add(UI.label("A clear photo on a plain background gets more requests.", Fonts.regular(12f), Theme.TEXT_MUTED),
                "span 2, gapbottom 18");
        card.add(titleField, "span 2, gapbottom 14");
        card.add(categoryField, "gapbottom 14, wmin 0");
        JPanel conditionBox = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0", "[grow,fill]"));
        conditionBox.add(UI.label("Condition", Fonts.semibold(12.5f), Theme.TEXT), "gapbottom 6");
        conditionBox.add(condition, "growx 0, h 40!");
        card.add(conditionBox, "gapbottom 14, aligny top");
        card.add(descriptionField, "span 2, h 160!");
        card.add(descriptionCount, "span 2, align right, gaptop 4, gapbottom 10");
        card.add(new FormField("Maximum borrowing period (days)", maxDays), "gapbottom 14, wmin 0");
        card.add(locationField, "gapbottom 14, wmin 0");
        card.add(new FormField("Borrowing terms", "Optional", Inputs.areaScroll(terms)), "span 2, h 116!, gapbottom 24");

        JPanel buttons = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 10", "push[][]"));
        LLButton cancel = new LLButton("Cancel", LLButton.Variant.SECONDARY, LLButton.Size.LG, null);
        cancel.addActionListener(e -> controller.cancel());
        save = new LLButton(editing ? "Save changes" : "Publish listing", LLButton.Variant.PRIMARY, LLButton.Size.LG,
                editing ? "check" : "sparkles");
        save.addActionListener(e -> submit());
        buttons.add(cancel);
        buttons.add(save);
        card.add(buttons, "span 2");
        return card;
    }

    private JComponent preview() {
        JPanel col = UI.transparent(new MigLayout("novisualpadding, insets 0, wrap 1, gap 0, fillx", "[grow,fill]"));
        col.add(UI.caption("Live preview"), "gapbottom 8, gapleft 4");
        col.add(previewHolder, "h " + ItemCard.HEIGHT + "!, gapbottom 18");
        RoundedPanel tips = new RoundedPanel(new MigLayout("novisualpadding, insets 0, wrap 1, gap 10", "[grow,fill]"));
        tips.setFill(Theme.PRIMARY_SOFT).setBorderColor(Theme.PRIMARY_SOFT_HOVER).setPadding(18, 18, 18, 18);
        tips.add(UI.label("Tips for a great listing", Fonts.semibold(14f), Theme.TEXT));
        tips.add(tip("camera", "Use a bright, uncluttered photo."));
        tips.add(tip("badge-check", "Be honest about the condition."));
        tips.add(tip("map-pin", "Pick a pickup spot you pass daily."));
        tips.add(tip("calendar-clock", "Short loans let more people borrow."));
        col.add(tips);
        return col;
    }

    private static JComponent tip(String icon, String text) {
        return UI.iconText(icon, text, Fonts.regular(12.5f), Theme.PRIMARY_TEXT);
    }

    private Item draft() {
        Item item = new Item();
        item.setTitle(title.getText().trim());
        Category c = (Category) category.getSelectedItem();
        item.setCategoryId(c == null ? 0 : c.getId());
        item.setCategoryName(c == null ? "Category" : c.getName());
        item.setCategoryColor(c == null ? "#6366F1" : c.getColorHex());
        item.setCategoryIcon(c == null ? "package" : c.getIconKey());
        item.setCondition(CONDITIONS[Math.max(0, condition.getSelected())]);
        item.setDescription(description.getText().trim());
        item.setMaxBorrowDays((Integer) maxDays.getValue());
        item.setPickupLocation(location.getText().trim());
        item.setBorrowingTerms(terms.getText().trim());
        return item;
    }

    private void updatePreview() {
        Item item = draft();
        if (item.getTitle().isEmpty()) {
            item.setTitle("Your item title");
        }
        item.setOwnerName(me.getFullName());
        item.setOwnerAvatar(me.getAvatarPath());
        item.setImagePath(photo.getPreview() == null && !photo.isRemoved() ? photo.getExistingPath() : null);
        ItemCard card = new ItemCard(item, null, null);
        card.setPreviewImage(photo.getPreview());
        previewHolder.removeAll();
        previewHolder.add(card);
        previewHolder.revalidate();
        previewHolder.repaint();
    }

    private void submit() {
        boolean ok = true;
        String t = title.getText().trim();
        titleField.setError(t.length() < 3 ? "Give your item a title (3+ characters)." : null);
        ok &= t.length() >= 3;
        categoryField.setError(category.getSelectedItem() == null ? "Choose a category." : null);
        ok &= category.getSelectedItem() != null;
        String desc = description.getText().trim();
        descriptionField.setError(desc.length() < 10 ? "Describe the item in at least 10 characters." : null);
        ok &= desc.length() >= 10;
        String loc = location.getText().trim();
        locationField.setError(loc.length() < 3 ? "Where can borrowers pick it up?" : null);
        ok &= loc.length() >= 3;
        if (!ok) {
            Toast.warning("Please fix the highlighted fields.");
            return;
        }
        controller.save(draft(), photo.getFile(), photo.isRemoved());
    }

    public void setSaving(boolean saving) {
        save.setEnabled(!saving);
        save.setText(saving ? "Saving…" : editing ? "Save changes" : "Publish listing");
    }
}

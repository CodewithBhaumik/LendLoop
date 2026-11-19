package com.lendloop.view.screens;

import com.lendloop.controller.ExploreController;
import com.lendloop.model.Category;
import com.lendloop.model.Item;
import com.lendloop.model.ItemCondition;
import com.lendloop.model.ItemFilter;
import com.lendloop.view.components.Chip;
import com.lendloop.view.components.EmptyState;
import com.lendloop.view.components.Inputs;
import com.lendloop.view.components.ItemCard;
import com.lendloop.view.components.LLButton;
import com.lendloop.view.components.LoadingPanel;
import com.lendloop.view.components.PageHeader;
import com.lendloop.view.components.ResponsiveGrid;
import com.lendloop.view.components.RoundedPanel;
import com.lendloop.view.components.ScrollablePanel;
import com.lendloop.view.components.UI;
import com.lendloop.view.theme.Fonts;
import com.lendloop.view.theme.Theme;
import net.miginfocom.swing.MigLayout;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** Explore screen: search box, filters, category chips and a responsive grid of item cards. */
public class ExploreView extends JPanel {

    private final ExploreController controller;
    private final ItemFilter filter;
    private final JPanel chips = UI.transparent(new MigLayout("novisualpadding, insets 0, gap 8"));
    private final List<Chip> chipList = new ArrayList<>();
    private final JPanel results = UI.transparent(new BorderLayout());
    private final JLabel count = UI.label(" ", Fonts.regular(13f), Theme.TEXT_SECONDARY);
    private final Timer debounce;

    public ExploreView(ExploreController controller, ItemFilter filter) {
        super(new BorderLayout());
        this.controller = controller;
        this.filter = filter;
        setOpaque(false);

        ScrollablePanel page = new ScrollablePanel(new MigLayout("novisualpadding, insets 28 32 40 32, wrap 1, gap 0, fillx", "[grow,fill]"));
        page.add(new PageHeader("Explore", "Discover items shared by students across campus.", count), "gapbottom 20");

        RoundedPanel bar = new RoundedPanel(new MigLayout("novisualpadding, insets 0, gap 10, fillx", "[grow,fill][200!,fill][190!,fill][]", "[center]"));
        bar.setPadding(14, 14, 14, 14);
        JTextField search = Inputs.search("Search by name, description or category");
        search.setText(filter.getQuery() == null ? "" : filter.getQuery());
        debounce = new Timer(300, e -> {
            filter.setQuery(search.getText().trim());
            controller.search();
        });
        debounce.setRepeats(false);
        Inputs.onChange(search, debounce::restart);
        bar.add(search, "h 42!");

        JComboBox<Object> condition = Inputs.combo("Any condition", ItemCondition.NEW, ItemCondition.LIKE_NEW,
                ItemCondition.GOOD, ItemCondition.FAIR);
        condition.addActionListener(e -> {
            Object v = condition.getSelectedItem();
            filter.setCondition(v instanceof ItemCondition ? (ItemCondition) v : null);
            controller.search();
        });
        bar.add(condition, "h 42!");

        JComboBox<ItemFilter.Sort> sort = Inputs.combo(ItemFilter.Sort.values());
        sort.setSelectedItem(filter.getSort());
        sort.addActionListener(e -> {
            filter.setSort((ItemFilter.Sort) sort.getSelectedItem());
            controller.search();
        });
        bar.add(sort, "h 42!");

        Chip available = new Chip("Available now", "circle-check", Theme.SUCCESS);
        available.setSelected(filter.isAvailableNowOnly());
        available.onClick(() -> {
            available.setSelected(!available.isSelected());
            filter.setAvailableNowOnly(available.isSelected());
            controller.search();
        });
        bar.add(available, "h 38!");
        page.add(bar, "gapbottom 16");

        page.add(chips, "gapbottom 20");
        page.add(results);
        add(UI.scroll(page));
    }

    public void setCategories(List<Category> categories) {
        chips.removeAll();
        chipList.clear();
        int total = categories.stream().mapToInt(Category::getItemCount).sum();
        Chip all = new Chip("All items", "layout-grid", Theme.PRIMARY);
        all.setCount(total);
        all.onClick(() -> selectCategory(null, all));
        chips.add(all);
        chipList.add(all);
        all.setSelected(filter.getCategoryId() == null);
        for (Category c : categories) {
            Chip chip = new Chip(c.getName(), c.getIconKey(), c.getColor());
            chip.setCount(c.getItemCount());
            chip.setSelected(filter.getCategoryId() != null && filter.getCategoryId() == c.getId());
            chip.onClick(() -> selectCategory(c.getId(), chip));
            chips.add(chip);
            chipList.add(chip);
        }
        chips.revalidate();
        chips.repaint();
    }

    private void selectCategory(Integer categoryId, Chip selected) {
        chipList.forEach(c -> c.setSelected(c == selected));
        filter.setCategoryId(categoryId);
        controller.search();
    }

    public void showLoading() {
        if (results.getComponentCount() == 0) {
            results.add(new LoadingPanel("Finding items…"));
            results.revalidate();
        }
    }

    public void showItems(List<Item> items) {
        results.removeAll();
        count.setText(items.size() + (items.size() == 1 ? " item" : " items"));
        if (items.isEmpty()) {
            RoundedPanel empty = new RoundedPanel(new BorderLayout());
            LLButton list = new LLButton("List an item", LLButton.Variant.PRIMARY, LLButton.Size.MD, "plus");
            list.addActionListener(e -> controller.listItem());
            empty.add(new EmptyState("search", "No items match your search",
                    "Try a different keyword, clear a filter, or list the item yourself so others can borrow it.", list));
            results.add(empty);
        } else {
            ResponsiveGrid grid = new ResponsiveGrid(250, ItemCard.HEIGHT, 10);
            for (Item item : items) {
                grid.add(new ItemCard(item, controller::openItem, controller::openItem));
            }
            results.add(grid);
        }
        results.revalidate();
        results.repaint();
    }
}

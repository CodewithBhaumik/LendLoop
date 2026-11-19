package com.lendloop.controller;

import com.lendloop.model.Category;
import com.lendloop.model.Item;
import com.lendloop.model.ItemFilter;
import com.lendloop.service.AppContext;
import com.lendloop.view.screens.ExploreView;

import javax.swing.JComponent;
import java.util.List;

/** Browse and search the catalogue of available items. */
public class ExploreController extends BaseController {

    private final ExploreView view;
    private final ItemFilter filter = new ItemFilter();
    private int requestSequence;

    /** @param parameter a search text (String) or a category id (Integer), or null */
    public ExploreController(AppContext ctx, Navigator nav, Object parameter) {
        super(ctx, nav);
        if (parameter instanceof String) {
            filter.setQuery((String) parameter);
        } else if (parameter instanceof Integer) {
            filter.setCategoryId((Integer) parameter);
        }
        view = new ExploreView(this, filter);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> ctx.items().categories(), (List<Category> categories) -> view.setCategories(categories));
        search();
    }

    /** Runs the current filter; out-of-order results from older searches are ignored. */
    public void search() {
        int sequence = ++requestSequence;
        view.showLoading();
        async(() -> ctx.items().browse(filter), (List<Item> items) -> {
            if (sequence == requestSequence) {
                view.showItems(items);
            }
        });
    }

    public ItemFilter filter() {
        return filter;
    }

    public void openItem(Item item) {
        nav.go(Route.ITEM_DETAILS, item.getId());
    }

    public void listItem() {
        nav.go(Route.ADD_ITEM);
    }
}

package com.lendloop.controller;

import com.lendloop.model.Category;
import com.lendloop.model.Item;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Toast;
import com.lendloop.view.screens.ItemFormView;

import javax.swing.JComponent;
import java.io.File;
import java.util.List;

/** Create a new listing or edit an existing one. */
public class ItemFormController extends BaseController {

    /** Data for the form: categories and, when editing, the item. */
    public record Data(List<Category> categories, Item item) {
    }

    private final Integer itemId;
    private final ItemFormView view;

    public ItemFormController(AppContext ctx, Navigator nav, Integer itemId) {
        super(ctx, nav);
        this.itemId = itemId;
        this.view = new ItemFormView(this, itemId != null, me());
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> new Data(ctx.items().categories(), itemId == null ? null : ctx.items().getItem(itemId)), view::render);
    }

    public void save(Item draft, File image, boolean removeImage) {
        view.setSaving(true);
        async(() -> {
            if (itemId == null) {
                return ctx.items().create(draft, image);
            }
            ctx.items().update(itemId, draft, image, removeImage);
            return itemId;
        }, id -> {
            Toast.success(itemId == null ? "Your item is live! Students can now request it." : "Listing updated.");
            nav.refreshBadges();
            nav.go(Route.ITEM_DETAILS, id);
        }, error -> {
            view.setSaving(false);
            Errors.toast(error);
        });
    }

    public void cancel() {
        nav.back();
    }
}

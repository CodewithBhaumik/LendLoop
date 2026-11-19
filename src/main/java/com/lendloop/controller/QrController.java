package com.lendloop.controller;

import com.lendloop.model.Loan;
import com.lendloop.model.LoanState;
import com.lendloop.model.QrPurpose;
import com.lendloop.model.QrVerification;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.CameraScanDialog;
import com.lendloop.view.screens.QrView;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.util.List;
import java.util.stream.Collectors;

/** QR handoff: owners verify pickups/returns; borrowers display their codes. */
public class QrController extends BaseController {

    /** Data for the side panels. */
    public record Data(List<Loan> myCodes, List<Loan> expected, List<QrVerification> recent) {
    }

    private final QrView view;
    private String lastCode;

    public QrController(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        view = new QrView(this);
    }

    @Override
    public JComponent getView() {
        return view;
    }

    @Override
    public void load() {
        async(() -> {
            List<Loan> mine = ctx.borrowing().myBorrowings().stream()
                    .filter(l -> l.getState() == LoanState.AWAITING_PICKUP || l.getState() == LoanState.ACTIVE
                            || l.getState() == LoanState.OVERDUE)
                    .collect(Collectors.toList());
            List<Loan> expected = ctx.borrowing().myLendings().stream()
                    .filter(l -> l.getState() == LoanState.AWAITING_PICKUP || l.getState() == LoanState.ACTIVE
                            || l.getState() == LoanState.OVERDUE)
                    .collect(Collectors.toList());
            return new Data(mine, expected, ctx.qr().recentVerifications());
        }, view::renderSide);
    }

    /** Looks a code up and shows its details for confirmation. */
    public void lookup(String raw) {
        lastCode = raw;
        view.showLookingUp();
        async(() -> ctx.qr().preview(raw), view::showPreview, error -> {
            Errors.log(error);
            view.showProblem(Errors.message(error));
        });
    }

    public void confirm() {
        if (lastCode == null) {
            return;
        }
        view.setConfirming(true);
        async(() -> ctx.qr().verify(lastCode), result -> {
            Toast.success(result.purpose() == QrPurpose.PICKUP ? "Pickup confirmed. Enjoy lending!" : "Return confirmed. Thanks for sharing!");
            view.showSuccess(result);
            nav.refreshBadges();
            load();
        }, error -> {
            Errors.log(error);
            view.showProblem(Errors.message(error));
        });
    }

    public void scanFromFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose a photo or screenshot of the QR code");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (PNG, JPG, GIF, BMP)", "png", "jpg", "jpeg", "gif", "bmp"));
        if (chooser.showOpenDialog(nav.window()) == JFileChooser.APPROVE_OPTION) {
            view.showLookingUp();
            async(() -> ctx.qr().decodeFile(chooser.getSelectedFile()), this::lookup, error -> view.showProblem(Errors.message(error)));
        }
    }

    public void scanWithCamera() {
        new CameraScanDialog(nav.window()).scan(this::lookup);
    }

    public void showCode(Loan loan) {
        HandoffCodes.show(ctx, nav, loan);
    }

    public void openItem(int itemId) {
        nav.go(Route.ITEM_DETAILS, itemId);
    }
}

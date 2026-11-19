package com.lendloop.controller;

import com.lendloop.model.Loan;
import com.lendloop.model.QrVerification;
import com.lendloop.service.AppContext;
import com.lendloop.view.components.Toast;
import com.lendloop.view.dialogs.QrCodeDialog;

import java.awt.image.BufferedImage;
import java.util.Optional;

/** Opens the borrower's current pickup/return QR code for a loan (shared by several screens). */
final class HandoffCodes {

    private HandoffCodes() {
    }

    static void show(AppContext ctx, Navigator nav, Loan loan) {
        UiTask.run(() -> {
            Optional<QrVerification> code = ctx.qr().currentCode(loan.getId());
            if (code.isEmpty()) {
                return null;
            }
            BufferedImage image = ctx.qr().render(code.get(), 600);
            return new Object[]{code.get(), image};
        }, result -> {
            if (result == null) {
                Toast.warning("There is no active handoff code for this loan.");
                return;
            }
            QrVerification code = (QrVerification) result[0];
            new QrCodeDialog(nav.window(), loan, code, (BufferedImage) result[1], file -> UiTask.run(() -> {
                ctx.qr().exportPng(code, file);
                return file;
            }, f -> Toast.success("Saved " + f.getName()), Errors::toast)).open();
        }, Errors::toast);
    }
}

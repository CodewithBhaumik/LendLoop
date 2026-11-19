package com.lendloop.model;

/** The role the reviewed person played in the deal. */
public enum ReviewRole {
    LENDER("as a lender"),
    BORROWER("as a borrower"),
    SELLER("as a seller"),
    BUYER("as a buyer");

    private final String label;

    ReviewRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** True for the person who owned the item (lender or seller). */
    public boolean isOwnerSide() {
        return this == LENDER || this == SELLER;
    }
}

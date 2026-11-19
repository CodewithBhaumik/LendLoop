package com.lendloop.common;

import com.lendloop.catalog.Category;
import com.lendloop.listing.Listing;
import com.lendloop.user.User;

/** Small JSON shapes shared by many responses. */
public final class Refs {

    private Refs() {
    }

    /** Public view of a person (never contains e-mail or phone). */
    public record PersonRef(Long id, String name, String avatarUrl, boolean verified) {
        public static PersonRef of(User u) {
            return u == null ? null : new PersonRef(u.getId(), u.getFullName(), imageUrl(u.getAvatarPath()), u.isVerified());
        }
    }

    public record CategoryRef(Long id, String name, String icon, String color) {
        public static CategoryRef of(Category c) {
            return new CategoryRef(c.getId(), c.getName(), c.getIconKey(), c.getColorHex());
        }
    }

    public record ListingRef(Long id, String title, String type, String status, String imageUrl, CategoryRef category) {
        public static ListingRef of(Listing l) {
            return new ListingRef(l.getId(), l.getTitle(), l.getType().name(), l.getStatus().name(),
                    Refs.imageUrl(l.getImagePath()), CategoryRef.of(l.getCategory()));
        }
    }

    /**
     * Converts a stored image path to a URL the browser can load: {@code res:images/items/x.png}
     * is a bundled demo image served by the frontend, {@code upload:abc.jpg} an uploaded file
     * served by {@code /api/files}.
     */
    public static String imageUrl(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        if (path.startsWith("res:")) {
            return "/" + path.substring(4);
        }
        if (path.startsWith("upload:")) {
            return "/api/files/" + path.substring(7);
        }
        return null;
    }
}

package com.lendloop.listing;

import com.lendloop.common.PageResult;
import com.lendloop.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Listings: explore, details, create/edit/manage, wishlist and discovery. */
@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final ListingService listings;
    private final CurrentUser currentUser;

    public ListingController(ListingService listings, CurrentUser currentUser) {
        this.listings = listings;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResult<ListingDtos.Card> browse(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) Long categoryId,
                                               @RequestParam(required = false) Listing.Type type,
                                               @RequestParam(required = false) Long locationId,
                                               @RequestParam(required = false) BigDecimal maxPrice,
                                               @RequestParam(required = false) Listing.Condition condition,
                                               @RequestParam(defaultValue = "false") boolean availableNow,
                                               @RequestParam(defaultValue = "false") boolean verifiedOnly,
                                               @RequestParam(defaultValue = "false") boolean negotiableOnly,
                                               @RequestParam(defaultValue = "NEWEST") String sort,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "24") int size) {
        return PageResult.of(listings.browse(currentUser.get(), new ListingDtos.Search(q, categoryId, type, locationId, maxPrice,
                condition, availableNow, verifiedOnly, negotiableOnly, sort, page, size)));
    }

    @GetMapping("/discover")
    public ListingDtos.Discover discover() {
        return listings.discover(currentUser.get());
    }

    @GetMapping("/mine")
    public List<ListingDtos.Card> mine() {
        return listings.mine(currentUser.get());
    }

    @GetMapping("/saved")
    public List<ListingDtos.Card> saved() {
        return listings.saved(currentUser.get());
    }

    @GetMapping("/{id}")
    public ListingDtos.Detail detail(@PathVariable Long id) {
        return listings.detail(currentUser.get(), id);
    }

    @GetMapping("/{id}/quote")
    public ListingDtos.Quote quote(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return listings.quote(id, start, end);
    }

    /** Multipart: a JSON part "listing" and an optional "image" file. */
    @PostMapping(consumes = "multipart/form-data")
    public Map<String, Long> create(@Valid @RequestPart("listing") ListingDtos.ListingRequest listing,
                                    @RequestPart(value = "image", required = false) MultipartFile image) {
        return Map.of("id", listings.create(currentUser.get(), listing, image));
    }

    @PutMapping(value = "/{id}", consumes = "multipart/form-data")
    public ResponseEntity<Void> update(@PathVariable Long id, @Valid @RequestPart("listing") ListingDtos.ListingRequest listing,
                                       @RequestPart(value = "image", required = false) MultipartFile image,
                                       @RequestParam(defaultValue = "false") boolean removeImage) {
        listings.update(currentUser.get(), id, listing, image, removeImage);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<Void> pause(@PathVariable Long id) {
        listings.setPaused(currentUser.get(), id, true);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<Void> resume(@PathVariable Long id) {
        listings.setPaused(currentUser.get(), id, false);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/renew")
    public ResponseEntity<Void> renew(@PathVariable Long id) {
        listings.renew(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        listings.delete(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/save")
    public Map<String, Boolean> toggleSaved(@PathVariable Long id) {
        return Map.of("saved", listings.toggleSaved(currentUser.get(), id));
    }

    @PostMapping("/{id}/blocks")
    public ResponseEntity<Void> block(@PathVariable Long id, @Valid @RequestBody ListingDtos.BlockRequest request) {
        listings.blockDates(currentUser.get(), id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/blocks/{blockId}")
    public ResponseEntity<Void> unblock(@PathVariable Long id, @PathVariable Long blockId) {
        listings.unblockDates(currentUser.get(), id, blockId);
        return ResponseEntity.noContent().build();
    }
}

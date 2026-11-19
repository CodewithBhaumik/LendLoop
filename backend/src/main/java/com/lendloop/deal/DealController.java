package com.lendloop.deal;

import com.lendloop.review.ReviewService;
import com.lendloop.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Deals (rentals, loans, sales), simulated payments, deposits, reviews and QR handoffs. */
@RestController
public class DealController {

    private final DealService deals;
    private final HandoffService handoffs;
    private final ReviewService reviews;
    private final CurrentUser currentUser;

    public DealController(DealService deals, HandoffService handoffs, ReviewService reviews, CurrentUser currentUser) {
        this.deals = deals;
        this.handoffs = handoffs;
        this.reviews = reviews;
        this.currentUser = currentUser;
    }

    @GetMapping("/api/deals")
    public DealDtos.Deals myDeals() {
        return deals.myDeals(currentUser.get());
    }

    @GetMapping("/api/rentals/{id}")
    public DealDtos.RentalDetail rental(@PathVariable Long id) {
        return deals.rentalDetail(currentUser.get(), id);
    }

    @GetMapping("/api/sales/{id}")
    public DealDtos.SaleDetail sale(@PathVariable Long id) {
        return deals.saleDetail(currentUser.get(), id);
    }

    @PostMapping("/api/rentals/{id}/cancel")
    public ResponseEntity<Void> cancelRental(@PathVariable Long id, @Valid @RequestBody DealDtos.CancelRequest request) {
        deals.cancelRental(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/sales/{id}/cancel")
    public ResponseEntity<Void> cancelSale(@PathVariable Long id, @Valid @RequestBody DealDtos.CancelRequest request) {
        deals.cancelSale(currentUser.get(), id, request.reason());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/rentals/{id}/settlement")
    public DealDtos.Settlement settlementPreview(@PathVariable Long id, @RequestParam(required = false) BigDecimal damage) {
        return deals.settlementPreview(currentUser.get(), id, damage);
    }

    @PostMapping("/api/rentals/{id}/settle")
    public DealDtos.RentalDto settle(@PathVariable Long id, @Valid @RequestBody DealDtos.SettleRequest request) {
        return deals.settleDeposit(currentUser.get(), id, request.damage(), request.reason());
    }

    @PostMapping("/api/rentals/{id}/review")
    public ResponseEntity<Void> reviewRental(@PathVariable Long id, @Valid @RequestBody ReviewService.ReviewRequest request) {
        reviews.reviewRental(currentUser.get(), id, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/sales/{id}/review")
    public ResponseEntity<Void> reviewSale(@PathVariable Long id, @Valid @RequestBody ReviewService.ReviewRequest request) {
        reviews.reviewSale(currentUser.get(), id, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/payments")
    public List<DealDtos.PaymentDto> payments() {
        return deals.myPayments(currentUser.get());
    }

    /** Simulated UPI payment: records the payment as paid; no real money moves. */
    @PostMapping("/api/payments/{id}/pay")
    public DealDtos.PaymentDto pay(@PathVariable Long id) {
        return deals.pay(currentUser.get(), id);
    }

    // ---- QR handoff ----

    @GetMapping("/api/{kind:rentals|sales}/{id}/qr.png")
    public ResponseEntity<byte[]> qr(@PathVariable String kind, @PathVariable Long id) {
        byte[] png = handoffs.qrImage(currentUser.get(), kind.equals("rentals") ? "rental" : "sale", id);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore()).body(png);
    }

    @PostMapping("/api/handoffs/preview")
    public DealDtos.HandoffPreview preview(@Valid @RequestBody DealDtos.CodeRequest request) {
        return handoffs.preview(currentUser.get(), request.code());
    }

    @PostMapping("/api/handoffs/verify")
    public DealDtos.HandoffResult verify(@Valid @RequestBody DealDtos.CodeRequest request) {
        return handoffs.verify(currentUser.get(), request.code());
    }

    /** Reads a QR code from an uploaded photo or screenshot (fallback when no camera is available). */
    @PostMapping(value = "/api/handoffs/decode", consumes = "multipart/form-data")
    public Map<String, String> decode(@RequestParam("image") MultipartFile image) {
        currentUser.get();
        return Map.of("text", handoffs.decode(image));
    }

    @GetMapping("/api/handoffs/recent")
    public List<DealDtos.RecentHandoff> recent() {
        return handoffs.recent(currentUser.get());
    }
}

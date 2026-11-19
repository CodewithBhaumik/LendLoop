package com.lendloop.negotiation;

import com.lendloop.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Chats, offers and counter-offers. */
@RestController
public class ConversationController {

    private final OfferService offers;
    private final CurrentUser currentUser;

    public ConversationController(OfferService offers, CurrentUser currentUser) {
        this.offers = offers;
        this.currentUser = currentUser;
    }

    @GetMapping("/api/conversations")
    public List<NegotiationDtos.Summary> conversations() {
        return offers.conversations(currentUser.get());
    }

    @GetMapping("/api/conversations/{id}")
    public NegotiationDtos.Conversation conversation(@PathVariable Long id) {
        return offers.conversation(currentUser.get(), id);
    }

    @PostMapping("/api/conversations/{id}/messages")
    public ResponseEntity<Void> send(@PathVariable Long id, @Valid @RequestBody NegotiationDtos.MessageRequest request) {
        offers.sendMessage(currentUser.get(), id, request.body());
        return ResponseEntity.noContent().build();
    }

    /** Asks the owner a question about a listing (creates the conversation if needed). */
    @PostMapping("/api/listings/{listingId}/conversation")
    public Map<String, Long> start(@PathVariable Long listingId, @Valid @RequestBody NegotiationDtos.MessageRequest request) {
        return Map.of("conversationId", offers.startConversation(currentUser.get(), listingId, request.body()));
    }

    @PostMapping("/api/listings/{listingId}/offers")
    public Map<String, Long> makeOffer(@PathVariable Long listingId, @Valid @RequestBody NegotiationDtos.OfferRequest request) {
        return Map.of("conversationId", offers.makeOffer(currentUser.get(), listingId, request));
    }

    @PostMapping("/api/offers/{id}/counter")
    public ResponseEntity<Void> counter(@PathVariable Long id, @Valid @RequestBody NegotiationDtos.OfferRequest request) {
        offers.counterOffer(currentUser.get(), id, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/offers/{id}/accept")
    public NegotiationDtos.DealCreated accept(@PathVariable Long id) {
        return offers.acceptOffer(currentUser.get(), id);
    }

    @PostMapping("/api/offers/{id}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long id, @Valid @RequestBody(required = false) NegotiationDtos.ReasonRequest request) {
        offers.rejectOffer(currentUser.get(), id, request == null ? null : request.reason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/offers/{id}/withdraw")
    public ResponseEntity<Void> withdraw(@PathVariable Long id) {
        offers.withdrawOffer(currentUser.get(), id);
        return ResponseEntity.noContent().build();
    }
}

package kh.karazin.foodwise.cart.consumer;

import kh.karazin.foodwise.cart.repository.CartItemRepository;
import kh.karazin.foodwise.cart.service.CartService;
import kh.karazin.foodwise.common.event.DomainEvent;
import kh.karazin.foodwise.common.event.EventTopics;
import kh.karazin.foodwise.common.event.payload.MenuItemUpdatedPayload;
import kh.karazin.foodwise.common.event.payload.OrderCreatedPayload;
import kh.karazin.foodwise.common.event.payload.StockUpdatedPayload;
import kh.karazin.foodwise.common.idempotency.IdempotentConsumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kafka consumer for cart-related events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CartEventConsumer {

    private final CartItemRepository cartItemRepository;
    private final CartService cartService;
    private final IdempotentConsumer idempotentConsumer;
    private final JsonMapper objectMapper;

    /**
     * Handles menu item updates: syncs name, price, and imageUrl in cart items.
     *
     * <p>Acknowledges only on success. On failure the exception bubbles to
     * the shared {@link kh.karazin.foodwise.common.kafka.KafkaErrorHandlerConfig}
     * error handler, which retries with exponential backoff and ultimately
     * routes the record to {@code menu-item.updated.DLT}.
     */
    @KafkaListener(
            topics = EventTopics.MENU_ITEM_UPDATED,
            groupId = "cart-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleMenuItemUpdated(DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            MenuItemUpdatedPayload payload = objectMapper.convertValue(
                    event.payload(), MenuItemUpdatedPayload.class);

            var cartItems = cartItemRepository.findByItemId(payload.menuItemId().toString());
            for (var cartItem : cartItems) {
                cartItem.setName(payload.name());
                cartItem.setPrice(payload.price());
                cartItem.setImageUrl(payload.imageUrl());
                cartItemRepository.save(cartItem);
            }
            log.info("Updated {} cart items for menu item {}", cartItems.size(), payload.menuItemId());
        });
        ack.acknowledge();
    }

    /**
     * Handles surprise box stock updates: removes items from carts when stock reaches 0.
     *
     * <p>Ack semantics identical to {@link #handleMenuItemUpdated}: success
     * acks, failure rethrows to {@code KafkaErrorHandlerConfig} → retry → DLT.
     */
    @KafkaListener(
            topics = EventTopics.SURPRISE_BOX_STOCK_UPDATED,
            groupId = "cart-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleStockUpdated(DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            StockUpdatedPayload payload = objectMapper.convertValue(
                    event.payload(), StockUpdatedPayload.class);

            if (payload.newStock() == 0) {
                var cartItems = cartItemRepository.findByItemId(payload.boxId().toString());
                if (!cartItems.isEmpty()) {
                    cartItemRepository.deleteAll(cartItems);
                    log.info("Removed {} cart items for out-of-stock box {}",
                            cartItems.size(), payload.boxId());
                }
            }
        });
        ack.acknowledge();
    }

    /**
     * Handles order.created: empties the buyer's cart once an order is placed.
     *
     * <p>The server-side cart is the source of truth the UI renders, so without
     * this the cart visibly survives checkout. Idempotent via event id; a missing
     * cart is a normal no-op. Ack semantics match the other listeners: success
     * acks, failure rethrows to {@code KafkaErrorHandlerConfig} → retry → DLT.
     */
    @KafkaListener(
            topics = EventTopics.ORDER_CREATED,
            groupId = "cart-service",
            containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleOrderCreated(DomainEvent<Object> event, Acknowledgment ack) {
        idempotentConsumer.processIfNew(event.eventId(), event.eventType(), () -> {
            OrderCreatedPayload payload = objectMapper.convertValue(
                    event.payload(), OrderCreatedPayload.class);

            cartService.clearCartIfPresent(payload.profileId());
            log.info("Cleared cart for profile {} after order {}",
                    payload.profileId(), payload.orderId());
        });
        ack.acknowledge();
    }
}

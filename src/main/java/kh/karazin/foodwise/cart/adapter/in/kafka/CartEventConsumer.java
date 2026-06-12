package kh.karazin.foodwise.cart.adapter.in.kafka;

import kh.karazin.foodwise.cart.application.port.in.SyncCartItemsUseCase;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;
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
 * Kafka adapter for cart-related events. Deserializes payloads, deduplicates
 * by event id and delegates the business decision to {@link SyncCartItemsUseCase}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class CartEventConsumer {

    private final SyncCartItemsUseCase syncCartItems;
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

            int updated = syncCartItems.applyMenuItemUpdate(
                    new ItemId(payload.menuItemId().toString()),
                    payload.name(), payload.price(), payload.imageUrl());
            log.info("Updated {} cart items for menu item {}", updated, payload.menuItemId());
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
                int removed = syncCartItems.removeItemFromAllCarts(
                        new ItemId(payload.boxId().toString()));
                if (removed > 0) {
                    log.info("Removed {} cart items for out-of-stock box {}",
                            removed, payload.boxId());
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

            syncCartItems.clearCartIfPresent(new ProfileId(payload.profileId()));
            log.info("Cleared cart for profile {} after order {}",
                    payload.profileId(), payload.orderId());
        });
        ack.acknowledge();
    }
}

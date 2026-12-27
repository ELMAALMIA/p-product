package com.eTrust.product.event;

import com.eTrust.product.entity.ProductEntity;
import org.springframework.context.ApplicationEvent;

public class ProductCreatedEvent extends ApplicationEvent {

    private final ProductEntity product;
    private final EventUser user;

    public ProductCreatedEvent(Object source, ProductEntity product, EventUser user) {
        super(source);
        this.product = product;
        this.user = user;
    }

    public ProductEntity getProduct() { return product; }

    public String getUserName() { return user.name(); }

    public String getUserEmail() { return user.email(); }
}

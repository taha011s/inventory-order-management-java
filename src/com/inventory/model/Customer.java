package com.inventory.model;

import java.time.LocalDateTime;

public final class Customer {
    private final int id;
    private final String name;
    private final String email;
    private final String phone;
    private final LocalDateTime createdAt;

    public Customer(String name, String email, String phone) {
        this(0, name, email, phone, null);
    }

    public Customer(int id, String name, String email, String phone,
            LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

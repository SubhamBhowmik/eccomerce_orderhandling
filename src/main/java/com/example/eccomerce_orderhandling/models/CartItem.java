package com.example.eccomerce_orderhandling.models;

import lombok.Data;

@Data
public class CartItem {
    private String productId;
    private String productName;
    private int quantity;
    private double price;
}

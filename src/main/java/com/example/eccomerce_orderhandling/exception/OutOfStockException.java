package com.example.eccomerce_orderhandling.exception;

public class OutOfStockException extends RuntimeException {
    public OutOfStockException(String msg){
        super(msg);
    }
}

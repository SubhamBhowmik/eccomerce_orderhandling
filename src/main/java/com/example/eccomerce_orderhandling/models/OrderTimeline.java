package com.example.eccomerce_orderhandling.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class OrderTimeline {
    private String status;
    private String message;
    private LocalDateTime timestamp;
    private String updatedBy;
}
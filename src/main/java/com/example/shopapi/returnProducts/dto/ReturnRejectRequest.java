package com.example.shopapi.returnProducts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReturnRejectRequest(
        @NotBlank
        @Size(max = 1000)
        String reason
) {}
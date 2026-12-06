package com.rentaly.payments.dto;

import jakarta.validation.constraints.NotBlank;

public class PaymentSubmitRequest {

    @NotBlank(message = "Please enter a 12-digit UPI Reference ID.")
    private String upiReferenceId;

    public String getUpiReferenceId() {
        return upiReferenceId;
    }

    public void setUpiReferenceId(String upiReferenceId) {
        this.upiReferenceId = upiReferenceId;
    }
}

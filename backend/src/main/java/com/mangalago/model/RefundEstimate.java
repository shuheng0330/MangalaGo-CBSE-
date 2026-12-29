package com.mangalago.model;

import java.math.BigDecimal;

public record RefundEstimate(BigDecimal bookingAmount, BigDecimal feeAmount, BigDecimal refundAmount) {
}

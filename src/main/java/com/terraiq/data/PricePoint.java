package com.terraiq.data;

import java.time.LocalDate;

public record PricePoint(LocalDate date, double totalPrice) {
}

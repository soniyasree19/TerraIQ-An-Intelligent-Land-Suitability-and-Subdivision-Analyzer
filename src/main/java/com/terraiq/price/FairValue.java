package com.terraiq.price;

/**
 * Income-based value: what the land can earn each year, and what that income supports.
 *
 * @param fairValuePerAcre net income divided by the capitalisation rate (assumption)
 * @param paybackYears     asking price per acre divided by net income per acre
 */
public record FairValue(String crop, double netIncomePerAcre, double fairValuePerAcre, double paybackYears) {
}

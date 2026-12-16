package com.terraiq.engine;

import com.terraiq.data.ListingData;
import com.terraiq.data.PricePoint;
import com.terraiq.price.FairValue;
import com.terraiq.price.PriceVerdict;
import com.terraiq.price.RiskResult;
import com.terraiq.usage.CropMatch;

import java.util.List;
import java.util.Optional;

/** Everything the price check shows for one listing. */
public record PriceReport(ListingData listing, PriceVerdict verdict, Optional<FairValue> fairValue,
                          RiskResult risk, List<CropMatch> topCrops, List<PricePoint> history,
                          double trendPercent, String mapName) {
}

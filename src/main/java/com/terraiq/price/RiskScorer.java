package com.terraiq.price;

import com.terraiq.model.RiskLevel;
import com.terraiq.usage.Finding;

import java.util.ArrayList;
import java.util.List;

/**
 * Adds up risk points (0 = safe, 100 = very risky). It is a checklist signal, not a legal verification.
 */
public final class RiskScorer {

    public record Input(RiskLevel floodRisk, int missingDocuments, PriceVerdict.Level priceLevel,
                        boolean inBoundaryDispute, Double waterDistance) {
    }

    public RiskResult score(Input in) {
        List<Finding> f = new ArrayList<>();
        int total = 0;

        if (in.floodRisk() != null) {
            int pts = in.floodRisk() == RiskLevel.HIGH ? 30 : in.floodRisk() == RiskLevel.MEDIUM ? 15 : 0;
            f.add(new Finding("flood", pts, in.floodRisk().name().toLowerCase() + " flood risk"));
            total += pts;
        }
        int docPts = Math.min(30, in.missingDocuments() * 10);
        f.add(new Finding("documents", docPts, in.missingDocuments() == 0 ? "all documents recorded"
                : in.missingDocuments() + " of 3 documents missing"));
        total += docPts;

        int pricePts = in.priceLevel() == PriceVerdict.Level.HIGH ? 20 : in.priceLevel() == PriceVerdict.Level.LOW ? 10 : 0;
        String priceWhy = switch (in.priceLevel()) {
            case HIGH -> "asking price is unusually high";
            case LOW -> "asking price is unusually low (check why)";
            case FAIR -> "price is in the normal range";
            case INSUFFICIENT_DATA -> "not enough similar land to judge the price";
        };
        f.add(new Finding("price", pricePts, priceWhy));
        total += pricePts;

        int disputePts = in.inBoundaryDispute() ? 25 : 0;
        f.add(new Finding("boundary", disputePts, in.inBoundaryDispute() ? "survey claim overlaps another claim"
                : "no overlapping claims"));
        total += disputePts;

        if (in.waterDistance() != null) {
            int pts = in.waterDistance() > 300 ? 15 : 0;
            f.add(new Finding("water", pts, String.format("water %.0fm away", in.waterDistance())));
            total += pts;
        }
        int score = Math.min(100, total);
        return score < 25 ? new RiskResult.Low(score, f) : score < 55 ? new RiskResult.Medium(score, f)
                : new RiskResult.High(score, f);
    }
}

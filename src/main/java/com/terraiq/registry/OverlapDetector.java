package com.terraiq.registry;

import com.terraiq.model.Claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Finds overlapping claims with a sweep line over the row intervals. */
public final class OverlapDetector {

    public List<Overlap> detect(List<Claim> claims) {
        List<Claim> sorted = new ArrayList<>(claims);
        sorted.sort(Comparator.comparingInt(Claim::r1).thenComparingInt(Claim::c1));
        List<Claim> active = new ArrayList<>();
        List<Overlap> result = new ArrayList<>();
        for (Claim a : sorted) {
            active.removeIf(b -> b.r2() < a.r1()); // ended above this claim
            for (Claim b : active) {
                int c1 = Math.max(a.c1(), b.c1());
                int c2 = Math.min(a.c2(), b.c2());
                if (c1 <= c2) {
                    int r1 = a.r1(); // b started earlier, so the rows overlap from a's top row
                    int r2 = Math.min(a.r2(), b.r2());
                    result.add(new Overlap(b, a, (r2 - r1 + 1) * (c2 - c1 + 1), r1, c1, r2, c2));
                }
            }
            active.add(a);
        }
        result.sort(Comparator.comparing((Overlap o) -> o.a().surveyNo()).thenComparing(o -> o.b().surveyNo()));
        return result;
    }
}

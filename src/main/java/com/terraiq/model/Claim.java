package com.terraiq.model;

/** A registered survey claim: a rectangle of cells claimed by an owner. */
public record Claim(String surveyNo, String owner, int r1, int c1, int r2, int c2) {

    public Claim {
        if (r1 > r2) {
            int t = r1;
            r1 = r2;
            r2 = t;
        }
        if (c1 > c2) {
            int t = c1;
            c1 = c2;
            c2 = t;
        }
    }

    public int area() {
        return (r2 - r1 + 1) * (c2 - c1 + 1);
    }
}

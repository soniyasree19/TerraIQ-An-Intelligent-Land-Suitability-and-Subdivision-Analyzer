package com.terraiq.registry;

import com.terraiq.model.Claim;

/** Two survey claims that cover some of the same cells. */
public record Overlap(Claim a, Claim b, int cells, int r1, int c1, int r2, int c2) {
}

package com.terraiq.subdivide;

import com.terraiq.model.Parcel;

public interface SubdivisionStrategy {
    String name();

    /**
     * Splits the parcel into n parts.
     *
     * @throws IllegalArgumentException if n is less than 2 or more than the number of cells
     */
    SubdivisionResult split(Parcel parcel, int n, ValueModel values);
}

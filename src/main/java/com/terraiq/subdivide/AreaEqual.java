package com.terraiq.subdivide;

import com.terraiq.model.Parcel;

/** Every part gets (almost) the same number of cells. */
public final class AreaEqual implements SubdivisionStrategy {

    @Override
    public String name() {
        return "Area-Equal";
    }

    @Override
    public SubdivisionResult split(Parcel parcel, int n, ValueModel values) {
        FairnessScorer.validate(parcel.area(), n);
        return FairnessScorer.build(name(), parcel.label(),
                CellOrder.equalCounts(CellOrder.alongLongerSide(parcel), n), values);
    }
}

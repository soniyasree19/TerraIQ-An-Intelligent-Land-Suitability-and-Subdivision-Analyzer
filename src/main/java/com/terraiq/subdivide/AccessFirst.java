package com.terraiq.subdivide;

import com.terraiq.model.Parcel;

/**
 * Every part should touch a road. Both strip directions are tried (horizontal and vertical bands of equal area)
 * and the one that gives road access to the most parts wins; ties go to the smaller value spread.
 */
public final class AccessFirst implements SubdivisionStrategy {

    @Override
    public String name() {
        return "Access-First";
    }

    @Override
    public SubdivisionResult split(Parcel parcel, int n, ValueModel values) {
        FairnessScorer.validate(parcel.area(), n);
        SubdivisionResult rows = FairnessScorer.build(name(), parcel.label(),
                CellOrder.equalCounts(CellOrder.byRows(parcel), n), values);
        SubdivisionResult cols = FairnessScorer.build(name(), parcel.label(),
                CellOrder.equalCounts(CellOrder.byCols(parcel), n), values);
        if (rows.accessParts() != cols.accessParts()) {
            return rows.accessParts() > cols.accessParts() ? rows : cols;
        }
        return rows.valueSpread() <= cols.valueSpread() ? rows : cols;
    }
}

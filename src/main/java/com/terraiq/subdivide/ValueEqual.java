package com.terraiq.subdivide;

import com.terraiq.model.Cell;
import com.terraiq.model.Parcel;

import java.util.ArrayList;
import java.util.List;

/**
 * Every part gets (almost) the same total value. Dynamic programming picks the cut points of the ordered cells
 * that minimise the sum of squared differences from the ideal value (total / n).
 */
public final class ValueEqual implements SubdivisionStrategy {

    @Override
    public String name() {
        return "Value-Equal";
    }

    @Override
    public SubdivisionResult split(Parcel parcel, int n, ValueModel values) {
        FairnessScorer.validate(parcel.area(), n);
        List<Cell> ordered = CellOrder.alongLongerSide(parcel);
        int m = ordered.size();
        double[] prefix = new double[m + 1];
        for (int i = 0; i < m; i++) {
            prefix[i + 1] = prefix[i] + values.value(ordered.get(i));
        }
        double target = prefix[m] / n;

        // dp[k][i]: best cost when the first i cells form k parts; cut[k][i]: where the k-th part starts
        double[][] dp = new double[n + 1][m + 1];
        int[][] cut = new int[n + 1][m + 1];
        for (double[] row : dp) {
            java.util.Arrays.fill(row, Double.MAX_VALUE);
        }
        dp[0][0] = 0;
        for (int k = 1; k <= n; k++) {
            for (int i = k; i <= m; i++) {
                for (int j = k - 1; j < i; j++) {
                    if (dp[k - 1][j] == Double.MAX_VALUE) {
                        continue;
                    }
                    double d = prefix[i] - prefix[j] - target;
                    double cost = dp[k - 1][j] + d * d;
                    if (cost < dp[k][i]) {
                        dp[k][i] = cost;
                        cut[k][i] = j;
                    }
                }
            }
        }
        List<List<Cell>> groups = new ArrayList<>();
        int end = m;
        for (int k = n; k >= 1; k--) {
            int start = cut[k][end];
            groups.add(0, new ArrayList<>(ordered.subList(start, end)));
            end = start;
        }
        return FairnessScorer.build(name(), parcel.label(), groups, values);
    }
}

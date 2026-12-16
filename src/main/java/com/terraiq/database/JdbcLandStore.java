package com.terraiq.database;

import com.terraiq.data.LandStore;
import com.terraiq.data.ListingData;
import com.terraiq.data.MapAssembler;
import com.terraiq.data.MapEntry;
import com.terraiq.data.PricePoint;
import com.terraiq.data.QueryResult;
import com.terraiq.data.QueryScript;
import com.terraiq.exception.InvalidMapException;
import com.terraiq.model.Cell;
import com.terraiq.model.Claim;
import com.terraiq.model.LandMap;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;
import com.terraiq.usage.CropRequirement;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/** Reads everything from the SQL database with plain SQL (JdbcTemplate). The SQL is visible on purpose. */
@Component
public class JdbcLandStore implements LandStore {

    private final JdbcTemplate jdbc;
    private final List<QueryScript.Query> queries;

    public JdbcLandStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.queries = readQueries();
    }

    private static List<QueryScript.Query> readQueries() {
        try (InputStream in = JdbcLandStore.class.getResourceAsStream("/queries.sql")) {
            if (in == null) {
                return List.of();
            }
            return QueryScript.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read queries.sql", e);
        }
    }

    // ----------------------------------------------------------------- maps

    private static final RowMapper<MapEntry> MAP_ENTRY = (rs, i) ->
            new MapEntry(rs.getLong("id"), rs.getString("name"), rs.getString("district"));

    @Override
    public List<MapEntry> maps() {
        return jdbc.query("SELECT id, name, district FROM land_map ORDER BY id", MAP_ENTRY);
    }

    @Override
    public Optional<MapEntry> map(long id) {
        List<MapEntry> found = jdbc.query("SELECT id, name, district FROM land_map WHERE id = ?", MAP_ENTRY, id);
        return found.stream().findFirst();
    }

    @Override
    public LandMap loadMap(long id) {
        List<Object[]> head = jdbc.query("SELECT name, district, cell_size FROM land_map WHERE id = ?",
                (rs, i) -> new Object[]{rs.getString("name"), rs.getString("district"), rs.getDouble("cell_size")}, id);
        if (head.isEmpty()) {
            throw new NoSuchElementException("No map with id " + id);
        }
        LinkedHashMap<Integer, String> owners = new LinkedHashMap<>();
        jdbc.query("SELECT owner_id, name FROM land_owner WHERE map_id = ? ORDER BY owner_id",
                (RowMapper<Object>) (rs, i) -> owners.put(rs.getInt("owner_id"), rs.getString("name")), id);

        List<Claim> claims = jdbc.query(
                "SELECT survey_no, owner_name, r1, c1, r2, c2 FROM land_claim WHERE map_id = ? ORDER BY survey_no",
                (rs, i) -> new Claim(rs.getString("survey_no"), rs.getString("owner_name"), rs.getInt("r1"),
                        rs.getInt("c1"), rs.getInt("r2"), rs.getInt("c2")), id);

        List<Cell> cells = jdbc.query(
                "SELECT row_no, col_no, elevation, soil, water_dist, road_dist, zone, owner_id "
                        + "FROM land_cell WHERE map_id = ? ORDER BY row_no, col_no",
                (rs, i) -> new Cell(rs.getInt("row_no"), rs.getInt("col_no"), rs.getDouble("elevation"),
                        SoilType.parse(rs.getString("soil")), rs.getDouble("water_dist"), rs.getDouble("road_dist"),
                        Zone.parse(rs.getString("zone")), rs.getInt("owner_id")), id);

        Object[] h = head.get(0);
        try {
            return MapAssembler.assemble((String) h[0], (String) h[1], (Double) h[2], cells, owners, claims);
        } catch (InvalidMapException e) {
            throw new InvalidMapException("Map '" + h[0] + "' in the database is not valid: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------- crops

    @Override
    public List<CropRequirement> crops() {
        return jdbc.query("SELECT name, soils, ph_min, ph_max, rain_min, rain_max, max_water_dist, max_slope, "
                + "yield_qtl_per_acre, price_per_qtl, cost_per_acre FROM crop ORDER BY name", (rs, i) -> {
            Set<SoilType> soils = EnumSet.noneOf(SoilType.class);
            for (String s : rs.getString("soils").split("\\|")) {
                soils.add(SoilType.parse(s));
            }
            return new CropRequirement(rs.getString("name"), soils, rs.getDouble("ph_min"), rs.getDouble("ph_max"),
                    rs.getDouble("rain_min"), rs.getDouble("rain_max"), rs.getDouble("max_water_dist"),
                    rs.getDouble("max_slope"), rs.getDouble("yield_qtl_per_acre"), rs.getDouble("price_per_qtl"),
                    rs.getDouble("cost_per_acre"));
        });
    }

    // ----------------------------------------------------------------- listings

    private static final String LISTING_SQL = "SELECT id, survey_no, map_id, parcel_label, district, soil, "
            + "area_acres, asking_price, soil_ph, rainfall_mm, title_deed, survey_sketch, encumbrance_cert FROM listing";

    private static final RowMapper<ListingData> LISTING = (rs, i) -> {
        long mapId = rs.getLong("map_id");
        Long mapIdOrNull = rs.wasNull() ? null : mapId;
        double ph = rs.getDouble("soil_ph");
        Double phOrNull = rs.wasNull() ? null : ph;
        double rain = rs.getDouble("rainfall_mm");
        Double rainOrNull = rs.wasNull() ? null : rain;
        return new ListingData(rs.getLong("id"), rs.getString("survey_no"), mapIdOrNull, rs.getString("parcel_label"),
                rs.getString("district"), SoilType.parse(rs.getString("soil")), rs.getDouble("area_acres"),
                rs.getDouble("asking_price"), phOrNull, rainOrNull, rs.getBoolean("title_deed"),
                rs.getBoolean("survey_sketch"), rs.getBoolean("encumbrance_cert"));
    };

    @Override
    public List<ListingData> listings() {
        return jdbc.query(LISTING_SQL + " ORDER BY survey_no", LISTING);
    }

    @Override
    public Optional<ListingData> listing(long id) {
        return jdbc.query(LISTING_SQL + " WHERE id = ?", LISTING, id).stream().findFirst();
    }

    @Override
    public List<PricePoint> history(long listingId) {
        return jdbc.query("SELECT recorded_on, total_price FROM price_history WHERE listing_id = ? "
                        + "ORDER BY recorded_on",
                (rs, i) -> new PricePoint(rs.getDate("recorded_on").toLocalDate(), rs.getDouble("total_price")),
                listingId);
    }

    // ----------------------------------------------------------------- SQL analysis (queries.sql)

    @Override
    public List<String> analyticsTitles() {
        List<String> titles = new ArrayList<>();
        for (QueryScript.Query q : queries) {
            titles.add(q.title());
        }
        return titles;
    }

    @Override
    public QueryResult runAnalytics(int index) {
        if (index < 0 || index >= queries.size()) {
            throw new IllegalArgumentException("No query number " + (index + 1));
        }
        QueryScript.Query q = queries.get(index);
        ResultSetExtractor<QueryResult> extractor = rs -> toResult(q, rs);
        QueryResult result = jdbc.query(q.sql(), extractor);
        if (result == null) {
            throw new IllegalStateException("The query returned nothing");
        }
        return result;
    }

    private static QueryResult toResult(QueryScript.Query q, ResultSet rs) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        int n = md.getColumnCount();
        List<String> columns = new ArrayList<>();
        for (int c = 1; c <= n; c++) {
            columns.add(md.getColumnLabel(c).toLowerCase());
        }
        List<List<String>> rows = new ArrayList<>();
        while (rs.next()) {
            List<String> row = new ArrayList<>();
            for (int c = 1; c <= n; c++) {
                row.add(show(rs.getObject(c)));
            }
            rows.add(row);
        }
        return new QueryResult("Q" + q.number() + ": " + q.title(), q.sql(), columns, rows);
    }

    /** Whole numbers print without ".0". */
    static String show(Object v) {
        if (v == null) {
            return "-";
        }
        if (v instanceof Double d && d == Math.rint(d) && Math.abs(d) < 1e15) {
            return String.valueOf((long) d.doubleValue());
        }
        if (v instanceof BigDecimal b) {
            return b.stripTrailingZeros().toPlainString();
        }
        return String.valueOf(v);
    }
}

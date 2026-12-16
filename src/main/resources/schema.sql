-- TerraIQ database schema (MySQL 8). Spring Boot runs this file on every start; IF NOT EXISTS keeps it safe.

-- A land map: its name, district and the size of one grid cell in metres.
CREATE TABLE IF NOT EXISTS land_map (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL UNIQUE,
    district   VARCHAR(100) NOT NULL,
    cell_size  DOUBLE       NOT NULL CHECK (cell_size > 0)
);

-- The owners that appear on a map (owner_id 0 in land_cell means unowned land).
CREATE TABLE IF NOT EXISTS land_owner (
    map_id    BIGINT       NOT NULL,
    owner_id  INT          NOT NULL,
    name      VARCHAR(100) NOT NULL,
    PRIMARY KEY (map_id, owner_id),
    FOREIGN KEY (map_id) REFERENCES land_map (id) ON DELETE CASCADE
);

-- Survey claims: a registered rectangle (rows r1..r2, columns c1..c2). Claims may overlap: that is a dispute.
CREATE TABLE IF NOT EXISTS land_claim (
    map_id      BIGINT       NOT NULL,
    survey_no   VARCHAR(30)  NOT NULL,
    owner_name  VARCHAR(100) NOT NULL,
    r1 INT NOT NULL,
    c1 INT NOT NULL,
    r2 INT NOT NULL,
    c2 INT NOT NULL,
    PRIMARY KEY (map_id, survey_no),
    FOREIGN KEY (map_id) REFERENCES land_map (id) ON DELETE CASCADE,
    CHECK (r1 <= r2 AND c1 <= c2)
);

-- One row per grid cell. road_dist = 0 means the cell is a road.
CREATE TABLE IF NOT EXISTS land_cell (
    map_id      BIGINT      NOT NULL,
    row_no      INT         NOT NULL,
    col_no      INT         NOT NULL,
    elevation   DOUBLE      NOT NULL,
    soil        VARCHAR(10) NOT NULL CHECK (soil IN ('LOAM', 'CLAY', 'SAND', 'BLACK', 'RED')),
    water_dist  DOUBLE      NOT NULL CHECK (water_dist >= 0),
    road_dist   DOUBLE      NOT NULL CHECK (road_dist >= 0),
    zone        VARCHAR(15) NOT NULL CHECK (zone IN ('AGRICULTURAL', 'RESIDENTIAL', 'COMMERCIAL', 'INDUSTRIAL')),
    owner_id    INT         NOT NULL,
    PRIMARY KEY (map_id, row_no, col_no),
    FOREIGN KEY (map_id) REFERENCES land_map (id) ON DELETE CASCADE
);

-- What each crop needs (planning ranges).
CREATE TABLE IF NOT EXISTS crop (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(100) NOT NULL UNIQUE,
    soils               VARCHAR(100) NOT NULL,   -- soil names joined with |, e.g. LOAM|CLAY
    ph_min              DOUBLE NOT NULL,
    ph_max              DOUBLE NOT NULL,
    rain_min            DOUBLE NOT NULL,
    rain_max            DOUBLE NOT NULL,
    max_water_dist      DOUBLE NOT NULL,
    max_slope           DOUBLE NOT NULL,
    yield_qtl_per_acre  DOUBLE NOT NULL,
    price_per_qtl       DOUBLE NOT NULL,
    cost_per_acre       DOUBLE NOT NULL
);

-- Land for sale. map_id and parcel_label link a listing to a parcel on a map (both optional).
CREATE TABLE IF NOT EXISTS listing (
    id                BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    survey_no         VARCHAR(30)  NOT NULL UNIQUE,
    map_id            BIGINT       NULL,
    parcel_label      VARCHAR(10)  NULL,
    district          VARCHAR(100) NOT NULL,
    soil              VARCHAR(10)  NOT NULL CHECK (soil IN ('LOAM', 'CLAY', 'SAND', 'BLACK', 'RED')),
    area_acres        DOUBLE       NOT NULL CHECK (area_acres > 0),
    asking_price      DOUBLE       NOT NULL CHECK (asking_price > 0),
    soil_ph           DOUBLE       NULL,
    rainfall_mm       DOUBLE       NULL,
    title_deed        BOOLEAN      NOT NULL,
    survey_sketch     BOOLEAN      NOT NULL,
    encumbrance_cert  BOOLEAN      NOT NULL,
    FOREIGN KEY (map_id) REFERENCES land_map (id) ON DELETE SET NULL
);

-- Past total prices of a listing.
CREATE TABLE IF NOT EXISTS price_history (
    id           BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    listing_id   BIGINT NOT NULL,
    recorded_on  DATE   NOT NULL,
    total_price  DOUBLE NOT NULL,
    UNIQUE (listing_id, recorded_on),
    FOREIGN KEY (listing_id) REFERENCES listing (id) ON DELETE CASCADE
);

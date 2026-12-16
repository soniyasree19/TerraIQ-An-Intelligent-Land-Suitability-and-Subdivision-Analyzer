-- TerraIQ analysis queries. The console runs them from menu option 14.
-- Format: a line "-- Q<number>: <title>" starts a query and the query ends at its semicolon.

-- Q1: Average price per acre by district and soil
SELECT district, soil, COUNT(*) AS listings,
       ROUND(AVG(asking_price / area_acres)) AS avg_price_per_acre
FROM listing
GROUP BY district, soil
ORDER BY district, avg_price_per_acre DESC;

-- Q2: Overpriced listings (z-score above 1.5 against similar land)
SELECT survey_no, district, soil, ROUND(price_per_acre) AS price_per_acre, ROUND(avg_ppa) AS avg_ppa,
       ROUND((price_per_acre - avg_ppa) / sd_ppa, 2) AS z_score
FROM (
    SELECT survey_no, district, soil,
           asking_price / area_acres AS price_per_acre,
           AVG(asking_price / area_acres)        OVER (PARTITION BY district, soil) AS avg_ppa,
           STDDEV_POP(asking_price / area_acres) OVER (PARTITION BY district, soil) AS sd_ppa,
           COUNT(*)                              OVER (PARTITION BY district, soil) AS n
    FROM listing
) t
WHERE n >= 3 AND sd_ppa > 0 AND (price_per_acre - avg_ppa) / sd_ppa > 1.5
ORDER BY z_score DESC;

-- Q3: Listings with missing documents
SELECT survey_no, district,
       (CASE WHEN title_deed THEN 0 ELSE 1 END)
     + (CASE WHEN survey_sketch THEN 0 ELSE 1 END)
     + (CASE WHEN encumbrance_cert THEN 0 ELSE 1 END) AS missing_documents
FROM listing
WHERE NOT (title_deed AND survey_sketch AND encumbrance_cert)
ORDER BY missing_documents DESC, survey_no;

-- Q4: Price change from first to last record (trend)
SELECT l.survey_no,
       ROUND(first_p.total_price) AS first_price,
       ROUND(last_p.total_price)  AS last_price,
       ROUND((last_p.total_price - first_p.total_price) / first_p.total_price * 100, 1) AS change_percent
FROM listing l
JOIN price_history first_p ON first_p.listing_id = l.id
     AND first_p.recorded_on = (SELECT MIN(recorded_on) FROM price_history WHERE listing_id = l.id)
JOIN price_history last_p ON last_p.listing_id = l.id
     AND last_p.recorded_on = (SELECT MAX(recorded_on) FROM price_history WHERE listing_id = l.id)
ORDER BY change_percent DESC
LIMIT 10;

-- Q5: Yearly price growth of listing N-B1 (LAG window function)
SELECT h.recorded_on, ROUND(h.total_price) AS total_price,
       ROUND((h.total_price - LAG(h.total_price) OVER (ORDER BY h.recorded_on))
             / LAG(h.total_price) OVER (ORDER BY h.recorded_on) * 100, 1) AS growth_percent
FROM price_history h
JOIN listing l ON l.id = h.listing_id
WHERE l.survey_no = 'N-B1'
ORDER BY h.recorded_on;

-- Q6: Crops ranked by yearly profit per acre
SELECT name, ROUND(yield_qtl_per_acre * price_per_qtl - cost_per_acre) AS net_income_per_acre,
       RANK() OVER (ORDER BY yield_qtl_per_acre * price_per_qtl - cost_per_acre DESC) AS profit_rank
FROM crop
ORDER BY profit_rank, name;

-- Q7: Fair value (net income / 8% cap rate, an assumption) against the asking price
SELECT l.survey_no, l.soil, ROUND(l.asking_price / l.area_acres) AS asking_per_acre,
       ROUND(best.net_income / 0.08) AS fair_per_acre,
       CASE WHEN l.asking_price / l.area_acres > best.net_income / 0.08 THEN 'ABOVE FAIR VALUE'
            ELSE 'WITHIN FAIR VALUE' END AS verdict
FROM listing l
JOIN (
    SELECT l2.id AS listing_id, MAX(c.yield_qtl_per_acre * c.price_per_qtl - c.cost_per_acre) AS net_income
    FROM listing l2
    JOIN crop c ON CONCAT('|', c.soils, '|') LIKE CONCAT('%|', l2.soil, '|%')
    GROUP BY l2.id
) best ON best.listing_id = l.id
ORDER BY l.survey_no
LIMIT 15;

-- Q8: Land owned per owner on each map (grid cells grouped by owner)
SELECT m.name AS map_name, o.name AS owner, COUNT(*) AS cells,
       ROUND(COUNT(*) * m.cell_size * m.cell_size / 4046.8564224, 2) AS acres,
       ROUND(AVG(c.elevation), 1) AS avg_elevation
FROM land_cell c
JOIN land_map m ON m.id = c.map_id
JOIN land_owner o ON o.map_id = c.map_id AND o.owner_id = c.owner_id
WHERE c.owner_id <> 0
GROUP BY m.name, o.name, m.cell_size
ORDER BY m.name, cells DESC;

-- Q9: Soil share of each map (window function over a group)
SELECT m.name AS map_name, c.soil, COUNT(*) AS cells,
       ROUND(COUNT(*) * 100.0 / SUM(COUNT(*)) OVER (PARTITION BY m.name), 1) AS percent
FROM land_cell c
JOIN land_map m ON m.id = c.map_id
GROUP BY m.name, c.soil
ORDER BY m.name, cells DESC;

-- Q10: Boundary disputes (claims whose rectangles overlap, found with a self join)
SELECT m.name AS map_name, a.survey_no AS claim_a, b.survey_no AS claim_b,
       (LEAST(a.r2, b.r2) - GREATEST(a.r1, b.r1) + 1) * (LEAST(a.c2, b.c2) - GREATEST(a.c1, b.c1) + 1) AS overlap_cells
FROM land_claim a
JOIN land_claim b ON a.map_id = b.map_id AND a.survey_no < b.survey_no
JOIN land_map m ON m.id = a.map_id
WHERE a.r1 <= b.r2 AND b.r1 <= a.r2 AND a.c1 <= b.c2 AND b.c1 <= a.c2
ORDER BY m.name, a.survey_no;

-- Q11: Flood-prone low ground: lowest 10 percent of cells by elevation on each map
SELECT map_name, COUNT(*) AS low_cells, ROUND(MIN(elevation), 1) AS lowest_m, ROUND(MAX(elevation), 1) AS up_to_m
FROM (
    SELECT m.name AS map_name, c.elevation,
           NTILE(10) OVER (PARTITION BY c.map_id ORDER BY c.elevation) AS decile
    FROM land_cell c
    JOIN land_map m ON m.id = c.map_id
) t
WHERE decile = 1
GROUP BY map_name
ORDER BY map_name;

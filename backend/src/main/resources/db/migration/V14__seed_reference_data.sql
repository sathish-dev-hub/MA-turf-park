-- Arena settings (singleton)
INSERT INTO arena_settings (id, arena_name, whatsapp_number, contact_phone_primary,
                            contact_phone_secondary, contact_email, address_line)
VALUES (1, 'MA Turf Park', '918524940394', '9514939993', '9952199993',
        'play@maturfpark.in',
        '19A, Theni Road, Aalampatti, Madurai, Tamil Nadu 625019')
ON CONFLICT (id) DO NOTHING;

-- Turfs
INSERT INTO turfs (slug, name, sport, tagline, description, highlights, capacity, size, surface,
                   rating, review_count, accent_class, hero_image_url, sort_order, active)
VALUES
('football-5s', 'Football 5s Arena', 'Football', '5-a-side high-energy pitch',
 'Our flagship 5-a-side pitch built for fast-paced, technical football. Premium shock-pad turf, professional flood lights and crisp white markings make it the perfect arena for evening matches and weekend leagues.',
 '["Shock-pad turf","LED flood lights","Match-day markings","Free water"]'::jsonb,
 '10 players', '30m x 20m', 'FIFA-grade artificial turf', 4.8, 214,
 'from-emerald-500/30 to-emerald-900/10', '/images/football-night.png', 1, TRUE),
('football-7s', 'Football 7s Arena', 'Football', '7-a-side full tactical pitch',
 'A larger 7-a-side battleground for tournament-grade matches. Extra width and length let you play a proper tactical game with full-size goals, dugouts and stadium-style flood lighting.',
 '["Full-size goals","Stadium lights","Dugout seating","Tournament ready"]'::jsonb,
 '14 players', '45m x 30m', 'Pro-roll 50mm turf', 4.9, 168,
 'from-teal-500/30 to-emerald-900/10', '/images/football-day.png', 2, TRUE),
('cricket-box', 'Cricket Box Arena', 'Cricket', 'Enclosed box cricket turf',
 'A fully netted box cricket arena designed for explosive tape-ball and leather-ball games. High boundary nets, a true-bounce matting wicket and bright lights make every over a thriller.',
 '["Box netting","True-bounce wicket","Night lights","Spectator deck"]'::jsonb,
 '12 players', '35m x 22m', 'Astro-turf with cricket matting', 4.7, 192,
 'from-lime-500/30 to-emerald-900/10', '/images/cricket-night.png', 3, TRUE);

-- Turf gallery images
INSERT INTO turf_images (turf_id, image_url, alt_text, sort_order, is_hero)
SELECT t.id, x.image_url, t.name, x.sort_order, x.is_hero
FROM turfs t
JOIN (
    VALUES
    ('football-5s', '/images/football-night.png', 0, TRUE),
    ('football-5s', '/images/football-day.png',   1, FALSE),
    ('football-5s', '/images/seating-area.png',   2, FALSE),
    ('football-5s', '/images/arena-day.png',      3, FALSE),
    ('football-7s', '/images/football-day.png',   0, TRUE),
    ('football-7s', '/images/football-night.png', 1, FALSE),
    ('football-7s', '/images/arena-day.png',      2, FALSE),
    ('football-7s', '/images/seating-area.png',   3, FALSE),
    ('cricket-box', '/images/cricket-night.png',  0, TRUE),
    ('cricket-box', '/images/cricket-ball.png',   1, FALSE),
    ('cricket-box', '/images/arena-day.png',      2, FALSE),
    ('cricket-box', '/images/seating-area.png',   3, FALSE)
) AS x(slug, image_url, sort_order, is_hero) ON x.slug = t.slug;

-- Global pricing rules (weekday 800, weekend 1000) matching the approved demo
INSERT INTO pricing_rules (turf_id, rule_type, hourly_rate, active, priority)
VALUES
(NULL, 'WEEKDAY', 800.00, TRUE, 0),
(NULL, 'WEEKEND', 1000.00, TRUE, 0);

-- Facilities
INSERT INTO facilities (name, description, icon_key, sort_order, active)
VALUES
('Flood Lights',  'High-lumen LED lights for perfect night play', 'Lightbulb',     1, TRUE),
('Ample Parking', 'Spacious parking for 2 & 4 wheelers',          'ParkingCircle', 2, TRUE),
('Drinking Water','Clean & chilled drinking water',               'Droplets',      3, TRUE),
('Washroom',      'Hygienic & well maintained',                   'Bath',          4, TRUE),
('Seating Area',  'Comfortable seating for players & visitors',   'Armchair',      5, TRUE);

CREATE TABLE arena_settings (
    id                       SMALLINT     PRIMARY KEY DEFAULT 1,
    arena_name               VARCHAR(120) NOT NULL DEFAULT 'MA Turf Park',
    whatsapp_number          VARCHAR(15)  NOT NULL DEFAULT '918524940394',
    contact_phone_primary    VARCHAR(15),
    contact_phone_secondary  VARCHAR(15),
    contact_email            VARCHAR(120),
    address_line             TEXT,
    open_slot_index          SMALLINT     NOT NULL DEFAULT 0,
    close_slot_index         SMALLINT     NOT NULL DEFAULT 15,
    max_booking_hours        SMALLINT     NOT NULL DEFAULT 4,
    booking_window_days      SMALLINT     NOT NULL DEFAULT 7,
    timezone                 VARCHAR(40)  NOT NULL DEFAULT 'Asia/Kolkata',
    currency                 VARCHAR(3)   NOT NULL DEFAULT 'INR',
    CONSTRAINT ck_arena_settings_singleton CHECK (id = 1)
);

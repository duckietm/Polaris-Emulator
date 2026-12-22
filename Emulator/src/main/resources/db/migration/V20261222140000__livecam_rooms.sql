-- The rooms the hotel livecam may show, in order. Only rooms without a password that are open to everyone
-- (or public rooms) are shown; the server checks that again every time it is a room's turn.
-- The livecam itself stays off until hotel.livecam.enabled is set.
CREATE TABLE IF NOT EXISTS `livecam_rooms` (
    `room_id` INT NOT NULL,
    `sort_order` INT NOT NULL DEFAULT 0,
    `enabled` TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (`room_id`),
    KEY `livecam_rooms_order` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.livecam.enabled', '0', 'Livecam: 1 lets the CMS show the rooms listed in livecam_rooms to its signed-in users (read-only viewers).'),
    ('hotel.livecam.rotate.seconds', '30', 'Livecam: seconds each listed room is shown (10-600).'),
    ('hotel.livecam.viewers.max', '200', 'Livecam: viewers at once over the whole hotel (1-2000).'),
    ('hotel.livecam.viewers.per_ip', '3', 'Livecam: viewers at once from one address (1-20).'),
    ('hotel.livecam.ticket.ttl.seconds', '60', 'Livecam: seconds a ticket from the livecamticket CMS command stays usable (10-300).'),
    ('hotel.livecam.watch.max_minutes', '180', 'Livecam: minutes one viewer may stay connected (1-1440).')
ON DUPLICATE KEY UPDATE `value` = `value`;

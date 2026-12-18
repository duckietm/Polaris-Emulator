-- Tables the emulator has not read or written for a long time: groups_items (badge parts, now
-- guilds_elements), pet_foods and pet_drinks (food and drink are furni interactions now) and
-- room_trax_playlist (the jukebox uses room_trax and trax_playlist). No CMS uses them. The migration
-- backup, when enabled, still holds their rows.
DROP TABLE IF EXISTS `groups_items`;
DROP TABLE IF EXISTS `pet_foods`;
DROP TABLE IF EXISTS `pet_drinks`;
DROP TABLE IF EXISTS `room_trax_playlist`;

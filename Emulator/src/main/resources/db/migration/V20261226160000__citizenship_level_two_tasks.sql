-- Level 2 of the citizenship track named one achievement id that no shipped achievement has ('445') with two
-- levels, so the level had no task a player could do and the ones after it (trading among them) stayed out of reach.
-- Two achievements every player earns by playing take its place, both with official citizenship texts: visiting
-- 20 rooms (RoomEntry, level 2) and 30 minutes online (AllTimeHotelPresence, level 1).
-- Only the row exactly as shipped is changed; a hotel's own level 2, or one whose id 445 does exist, is kept.

UPDATE `achievements_talents` SET `achievement_ids` = 'RoomEntry,AllTimeHotelPresence'
    WHERE `type` = 'citizenship' AND `level` = 2 AND `achievement_ids` = '445' AND `achievement_levels` = '2,1'
      AND NOT EXISTS (SELECT 1 FROM `achievements` WHERE `id` = 445)
      AND EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'RoomEntry' AND `level` = 2)
      AND EXISTS (SELECT 1 FROM `achievements` WHERE `name` = 'AllTimeHotelPresence' AND `level` = 1);

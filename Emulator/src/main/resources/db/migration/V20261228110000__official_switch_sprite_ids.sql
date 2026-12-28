-- The camera, Kick Wars and pet movement switches were added with sprite IDs of our own, but the official furni data
-- lists all three: 19063, 18802 and 19064. Only rows that still carry our ID change, and never onto an ID another floor furni uses.
UPDATE `items_base` b
    LEFT JOIN `items_base` taken ON taken.`sprite_id` = 19063 AND taken.`type` = 's'
    SET b.`sprite_id` = 19063
    WHERE b.`item_name` = 'conf_camera_disable' AND b.`sprite_id` = 2000029856 AND taken.`id` IS NULL;

UPDATE `items_base` b
    LEFT JOIN `items_base` taken ON taken.`sprite_id` = 19064 AND taken.`type` = 's'
    SET b.`sprite_id` = 19064
    WHERE b.`item_name` = 'conf_pet_movement_disable' AND b.`sprite_id` = 2000029858 AND taken.`id` IS NULL;

UPDATE `items_base` b
    LEFT JOIN `items_base` taken ON taken.`sprite_id` = 18802 AND taken.`type` = 's'
    SET b.`sprite_id` = 18802
    WHERE b.`item_name` = 'conf_kickwars_enable' AND b.`sprite_id` = 2000029857 AND taken.`id` IS NULL;

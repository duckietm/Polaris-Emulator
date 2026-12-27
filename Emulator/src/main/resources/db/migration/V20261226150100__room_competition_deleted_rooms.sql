-- Entries of rooms that were deleted before a deleted room left its competition: their owner could not enter another
-- room and the "random room" button could pick them. Running it again finds nothing.
DELETE v FROM `room_competition_votes` v
	INNER JOIN `room_competition_entries` e ON e.`id` = v.`entry_id`
	LEFT JOIN `rooms` r ON r.`id` = e.`room_id`
	WHERE r.`id` IS NULL;

DELETE e FROM `room_competition_entries` e
	LEFT JOIN `rooms` r ON r.`id` = e.`room_id`
	WHERE r.`id` IS NULL;

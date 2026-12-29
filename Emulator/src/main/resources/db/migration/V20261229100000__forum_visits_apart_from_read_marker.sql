-- guild_forum_views.timestamp served two things: until when a reader has read a forum, and when the forum was last
-- visited (the most viewed forums). A first visit therefore marked the whole forum as read. The visit gets a column of
-- its own; the rows that exist keep their time for both.
ALTER TABLE `guild_forum_views` ADD COLUMN IF NOT EXISTS `visited_at` INT NOT NULL DEFAULT 0;

UPDATE `guild_forum_views` SET `visited_at` = `timestamp` WHERE `visited_at` = 0;

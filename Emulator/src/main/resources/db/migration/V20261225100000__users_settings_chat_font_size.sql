-- The chat text size of a player (AIR HabboFreeFlowChat chatFontSizeMode), 0 the smallest to 4 the largest.
-- -1 until the player picks one: the client then keeps the size this browser remembers.
ALTER TABLE `users_settings` ADD COLUMN IF NOT EXISTS `chat_font_size` INT NOT NULL DEFAULT -1;

-- "Habbos with rights" (1) used to include the group's admins in a group room. That is now its own choice,
-- "group admins and Habbos with rights" (5), so existing group rooms move to it and keep who may mute, kick and ban.
UPDATE rooms SET who_can_mute = 5 WHERE guild_id > 0 AND who_can_mute = 1;
UPDATE rooms SET who_can_kick = 5 WHERE guild_id > 0 AND who_can_kick = 1;
UPDATE rooms SET who_can_ban = 5 WHERE guild_id > 0 AND who_can_ban = 1;

-- Group invitations (AIR groups overview, invite friends, "Invite to group" and wf_act_invite_group): one row per
-- pending invitation of a user to a group. The row id is the invitation id the client sees. inviter_id 0 is WIRED,
-- room_id 0 an invitation not made in a room. created_at is in unix seconds like guilds_members.member_since. An
-- accepted, rejected or cancelled invitation is deleted. At most one pending invitation per group and user.
--
-- users_settings.group_invite_mode is who may invite the player (AIR groups.settings.mode.N): 0 friends, 1 friends
-- the player gave a relationship status, 2 nobody. WIRED and an invitation to the group of the room the player is in
-- ignore it. Idempotent.

CREATE TABLE IF NOT EXISTS `group_invitations` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `guild_id` int(11) NOT NULL,
  `user_id` int(11) NOT NULL,
  `inviter_id` int(11) NOT NULL DEFAULT 0,
  `room_id` int(11) NOT NULL DEFAULT 0,
  `created_at` int(11) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `guild_user` (`guild_id`, `user_id`),
  KEY `user_id` (`user_id`, `id`),
  KEY `inviter_created` (`inviter_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `users_settings` ADD COLUMN IF NOT EXISTS `group_invite_mode` TINYINT NOT NULL DEFAULT 0;

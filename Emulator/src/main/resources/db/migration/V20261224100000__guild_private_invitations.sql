-- Whether the admins of a private group may invite too (group settings, "Invitations"); off, only the owner may.
ALTER TABLE `guilds`
    ADD COLUMN IF NOT EXISTS `allow_private_invitations` TINYINT(1) NOT NULL DEFAULT 0;

-- Every table the emulator reads that is still on MyISAM moves to InnoDB: row locks instead of table
-- locks, crash recovery, and transactions that actually roll back (items_presents, items_teleports,
-- vouchers, users_pets, room_rights and the crafting tables are written inside transactions). A table
-- that is missing or already InnoDB is left alone, so hotels that converted by hand, or never had a
-- table, migrate the same way; tables the emulator does not know are not touched. Large log tables
-- (chatlogs_room, chatlogs_private, room_enter_log, commandlogs) make the first start after this slower.

SET @polaris_innodb_achievement_resolutions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `achievement_resolutions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'achievement_resolutions'
);
SET @polaris_innodb_achievement_resolutions := COALESCE(@polaris_innodb_achievement_resolutions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_achievement_resolutions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_achievements := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `achievements` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'achievements'
);
SET @polaris_innodb_achievements := COALESCE(@polaris_innodb_achievements, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_achievements;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_achievements_talents := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `achievements_talents` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'achievements_talents'
);
SET @polaris_innodb_achievements_talents := COALESCE(@polaris_innodb_achievements_talents, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_achievements_talents;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_bans := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `bans` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'bans'
);
SET @polaris_innodb_bans := COALESCE(@polaris_innodb_bans, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_bans;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_bot_chat_responses := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `bot_chat_responses` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'bot_chat_responses'
);
SET @polaris_innodb_bot_chat_responses := COALESCE(@polaris_innodb_bot_chat_responses, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_bot_chat_responses;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_bot_serves := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `bot_serves` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'bot_serves'
);
SET @polaris_innodb_bot_serves := COALESCE(@polaris_innodb_bot_serves, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_bot_serves;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_bots := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `bots` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'bots'
);
SET @polaris_innodb_bots := COALESCE(@polaris_innodb_bots, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_bots;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_builders_club_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `builders_club_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'builders_club_items'
);
SET @polaris_innodb_builders_club_items := COALESCE(@polaris_innodb_builders_club_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_builders_club_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_calendar_campaigns := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `calendar_campaigns` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'calendar_campaigns'
);
SET @polaris_innodb_calendar_campaigns := COALESCE(@polaris_innodb_calendar_campaigns, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_calendar_campaigns;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_calendar_rewards := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `calendar_rewards` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'calendar_rewards'
);
SET @polaris_innodb_calendar_rewards := COALESCE(@polaris_innodb_calendar_rewards, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_calendar_rewards;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_calendar_rewards_claimed := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `calendar_rewards_claimed` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'calendar_rewards_claimed'
);
SET @polaris_innodb_calendar_rewards_claimed := COALESCE(@polaris_innodb_calendar_rewards_claimed, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_calendar_rewards_claimed;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_camera_competition_entries := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `camera_competition_entries` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'camera_competition_entries'
);
SET @polaris_innodb_camera_competition_entries := COALESCE(@polaris_innodb_camera_competition_entries, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_camera_competition_entries;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_camera_web := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `camera_web` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'camera_web'
);
SET @polaris_innodb_camera_web := COALESCE(@polaris_innodb_camera_web, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_camera_web;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_clothing := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_clothing` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_clothing'
);
SET @polaris_innodb_catalog_clothing := COALESCE(@polaris_innodb_catalog_clothing, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_clothing;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_club_offers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_club_offers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_club_offers'
);
SET @polaris_innodb_catalog_club_offers := COALESCE(@polaris_innodb_catalog_club_offers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_club_offers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_featured_pages := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_featured_pages` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_featured_pages'
);
SET @polaris_innodb_catalog_featured_pages := COALESCE(@polaris_innodb_catalog_featured_pages, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_featured_pages;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_id_sequences := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_id_sequences` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_id_sequences'
);
SET @polaris_innodb_catalog_id_sequences := COALESCE(@polaris_innodb_catalog_id_sequences, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_id_sequences;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_items'
);
SET @polaris_innodb_catalog_items := COALESCE(@polaris_innodb_catalog_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_items_bc := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_items_bc` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_items_bc'
);
SET @polaris_innodb_catalog_items_bc := COALESCE(@polaris_innodb_catalog_items_bc, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_items_bc;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_items_limited := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_items_limited` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_items_limited'
);
SET @polaris_innodb_catalog_items_limited := COALESCE(@polaris_innodb_catalog_items_limited, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_items_limited;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_manager_history := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_manager_history` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_manager_history'
);
SET @polaris_innodb_catalog_manager_history := COALESCE(@polaris_innodb_catalog_manager_history, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_manager_history;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_manager_state := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_manager_state` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_manager_state'
);
SET @polaris_innodb_catalog_manager_state := COALESCE(@polaris_innodb_catalog_manager_state, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_manager_state;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_pages := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_pages` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_pages'
);
SET @polaris_innodb_catalog_pages := COALESCE(@polaris_innodb_catalog_pages, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_pages;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_pages_bc := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_pages_bc` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_pages_bc'
);
SET @polaris_innodb_catalog_pages_bc := COALESCE(@polaris_innodb_catalog_pages_bc, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_pages_bc;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_catalog_target_offers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `catalog_target_offers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'catalog_target_offers'
);
SET @polaris_innodb_catalog_target_offers := COALESCE(@polaris_innodb_catalog_target_offers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_catalog_target_offers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_chat_bubbles := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `chat_bubbles` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'chat_bubbles'
);
SET @polaris_innodb_chat_bubbles := COALESCE(@polaris_innodb_chat_bubbles, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_chat_bubbles;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_chatlogs_private := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `chatlogs_private` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'chatlogs_private'
);
SET @polaris_innodb_chatlogs_private := COALESCE(@polaris_innodb_chatlogs_private, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_chatlogs_private;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_chatlogs_room := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `chatlogs_room` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'chatlogs_room'
);
SET @polaris_innodb_chatlogs_room := COALESCE(@polaris_innodb_chatlogs_room, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_chatlogs_room;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_club_gift_claims := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `club_gift_claims` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'club_gift_claims'
);
SET @polaris_innodb_club_gift_claims := COALESCE(@polaris_innodb_club_gift_claims, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_club_gift_claims;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_avatar_outfits := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_avatar_outfits` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_avatar_outfits'
);
SET @polaris_innodb_collectible_avatar_outfits := COALESCE(@polaris_innodb_collectible_avatar_outfits, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_avatar_outfits;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_claim_assets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_claim_assets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_claim_assets'
);
SET @polaris_innodb_collectible_claim_assets := COALESCE(@polaris_innodb_collectible_claim_assets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_claim_assets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_collections := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_collections` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_collections'
);
SET @polaris_innodb_collectible_collections := COALESCE(@polaris_innodb_collectible_collections, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_collections;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_level_rewards := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_level_rewards` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_level_rewards'
);
SET @polaris_innodb_collectible_level_rewards := COALESCE(@polaris_innodb_collectible_level_rewards, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_level_rewards;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_mint_token_offers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_mint_token_offers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_mint_token_offers'
);
SET @polaris_innodb_collectible_mint_token_offers := COALESCE(@polaris_innodb_collectible_mint_token_offers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_mint_token_offers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_mintables := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_mintables` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_mintables'
);
SET @polaris_innodb_collectible_mintables := COALESCE(@polaris_innodb_collectible_mintables, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_mintables;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_products := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_products` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_products'
);
SET @polaris_innodb_collectible_products := COALESCE(@polaris_innodb_collectible_products, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_products;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_collectible_reward_boxes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `collectible_reward_boxes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'collectible_reward_boxes'
);
SET @polaris_innodb_collectible_reward_boxes := COALESCE(@polaris_innodb_collectible_reward_boxes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_collectible_reward_boxes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_commandlogs := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `commandlogs` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'commandlogs'
);
SET @polaris_innodb_commandlogs := COALESCE(@polaris_innodb_commandlogs, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_commandlogs;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_community_goal_contributions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `community_goal_contributions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'community_goal_contributions'
);
SET @polaris_innodb_community_goal_contributions := COALESCE(@polaris_innodb_community_goal_contributions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_community_goal_contributions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_community_goal_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `community_goal_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'community_goal_prizes'
);
SET @polaris_innodb_community_goal_prizes := COALESCE(@polaris_innodb_community_goal_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_community_goal_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_community_goal_rewards_claimed := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `community_goal_rewards_claimed` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'community_goal_rewards_claimed'
);
SET @polaris_innodb_community_goal_rewards_claimed := COALESCE(@polaris_innodb_community_goal_rewards_claimed, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_community_goal_rewards_claimed;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_community_goal_votes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `community_goal_votes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'community_goal_votes'
);
SET @polaris_innodb_community_goal_votes := COALESCE(@polaris_innodb_community_goal_votes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_community_goal_votes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_community_goals := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `community_goals` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'community_goals'
);
SET @polaris_innodb_community_goals := COALESCE(@polaris_innodb_community_goals, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_community_goals;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_crafting_altars_recipes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `crafting_altars_recipes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'crafting_altars_recipes'
);
SET @polaris_innodb_crafting_altars_recipes := COALESCE(@polaris_innodb_crafting_altars_recipes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_crafting_altars_recipes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_crafting_recipes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `crafting_recipes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'crafting_recipes'
);
SET @polaris_innodb_crafting_recipes := COALESCE(@polaris_innodb_crafting_recipes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_crafting_recipes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_crafting_recipes_ingredients := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `crafting_recipes_ingredients` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'crafting_recipes_ingredients'
);
SET @polaris_innodb_crafting_recipes_ingredients := COALESCE(@polaris_innodb_crafting_recipes_ingredients, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_crafting_recipes_ingredients;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_custom_nick_icons_catalog := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `custom_nick_icons_catalog` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'custom_nick_icons_catalog'
);
SET @polaris_innodb_custom_nick_icons_catalog := COALESCE(@polaris_innodb_custom_nick_icons_catalog, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_custom_nick_icons_catalog;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_custom_prefix_blacklist := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `custom_prefix_blacklist` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'custom_prefix_blacklist'
);
SET @polaris_innodb_custom_prefix_blacklist := COALESCE(@polaris_innodb_custom_prefix_blacklist, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_custom_prefix_blacklist;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_custom_prefix_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `custom_prefix_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'custom_prefix_settings'
);
SET @polaris_innodb_custom_prefix_settings := COALESCE(@polaris_innodb_custom_prefix_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_custom_prefix_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_custom_prefixes_catalog := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `custom_prefixes_catalog` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'custom_prefixes_catalog'
);
SET @polaris_innodb_custom_prefixes_catalog := COALESCE(@polaris_innodb_custom_prefixes_catalog, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_custom_prefixes_catalog;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_daily_tasks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `daily_tasks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'daily_tasks'
);
SET @polaris_innodb_daily_tasks := COALESCE(@polaris_innodb_daily_tasks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_daily_tasks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_emulator_api := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `emulator_api` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'emulator_api'
);
SET @polaris_innodb_emulator_api := COALESCE(@polaris_innodb_emulator_api, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_emulator_api;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_emulator_errors := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `emulator_errors` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'emulator_errors'
);
SET @polaris_innodb_emulator_errors := COALESCE(@polaris_innodb_emulator_errors, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_emulator_errors;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_emulator_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `emulator_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'emulator_settings'
);
SET @polaris_innodb_emulator_settings := COALESCE(@polaris_innodb_emulator_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_emulator_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_emulator_texts := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `emulator_texts` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'emulator_texts'
);
SET @polaris_innodb_emulator_texts := COALESCE(@polaris_innodb_emulator_texts, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_emulator_texts;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_furnidata_edit_log := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `furnidata_edit_log` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'furnidata_edit_log'
);
SET @polaris_innodb_furnidata_edit_log := COALESCE(@polaris_innodb_furnidata_edit_log, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_furnidata_edit_log;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_gift_wrappers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `gift_wrappers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'gift_wrappers'
);
SET @polaris_innodb_gift_wrappers := COALESCE(@polaris_innodb_gift_wrappers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_gift_wrappers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_groups_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `groups_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'groups_items'
);
SET @polaris_innodb_groups_items := COALESCE(@polaris_innodb_groups_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_groups_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guide_tours := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guide_tours` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guide_tours'
);
SET @polaris_innodb_guide_tours := COALESCE(@polaris_innodb_guide_tours, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guide_tours;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guild_forum_views := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guild_forum_views` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guild_forum_views'
);
SET @polaris_innodb_guild_forum_views := COALESCE(@polaris_innodb_guild_forum_views, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guild_forum_views;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guilds := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guilds` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guilds'
);
SET @polaris_innodb_guilds := COALESCE(@polaris_innodb_guilds, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guilds;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guilds_elements := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guilds_elements` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guilds_elements'
);
SET @polaris_innodb_guilds_elements := COALESCE(@polaris_innodb_guilds_elements, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guilds_elements;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guilds_forums_comments := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guilds_forums_comments` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guilds_forums_comments'
);
SET @polaris_innodb_guilds_forums_comments := COALESCE(@polaris_innodb_guilds_forums_comments, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guilds_forums_comments;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guilds_forums_threads := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guilds_forums_threads` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guilds_forums_threads'
);
SET @polaris_innodb_guilds_forums_threads := COALESCE(@polaris_innodb_guilds_forums_threads, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guilds_forums_threads;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_guilds_members := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `guilds_members` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'guilds_members'
);
SET @polaris_innodb_guilds_members := COALESCE(@polaris_innodb_guilds_members, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_guilds_members;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_habbicon_collections := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `habbicon_collections` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'habbicon_collections'
);
SET @polaris_innodb_habbicon_collections := COALESCE(@polaris_innodb_habbicon_collections, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_habbicon_collections;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_habbicons := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `habbicons` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'habbicons'
);
SET @polaris_innodb_habbicons := COALESCE(@polaris_innodb_habbicons, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_habbicons;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_habbo_mentions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `habbo_mentions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'habbo_mentions'
);
SET @polaris_innodb_habbo_mentions := COALESCE(@polaris_innodb_habbo_mentions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_habbo_mentions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_hot_looks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `hot_looks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hot_looks'
);
SET @polaris_innodb_hot_looks := COALESCE(@polaris_innodb_hot_looks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_hot_looks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_hotelview_landing_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `hotelview_landing_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hotelview_landing_settings'
);
SET @polaris_innodb_hotelview_landing_settings := COALESCE(@polaris_innodb_hotelview_landing_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_hotelview_landing_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_hotelview_landing_slots := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `hotelview_landing_slots` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hotelview_landing_slots'
);
SET @polaris_innodb_hotelview_landing_slots := COALESCE(@polaris_innodb_hotelview_landing_slots, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_hotelview_landing_slots;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_hotelview_landing_votes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `hotelview_landing_votes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hotelview_landing_votes'
);
SET @polaris_innodb_hotelview_landing_votes := COALESCE(@polaris_innodb_hotelview_landing_votes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_hotelview_landing_votes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_hotelview_news := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `hotelview_news` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hotelview_news'
);
SET @polaris_innodb_hotelview_news := COALESCE(@polaris_innodb_hotelview_news, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_hotelview_news;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_housekeeping_log := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `housekeeping_log` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'housekeeping_log'
);
SET @polaris_innodb_housekeeping_log := COALESCE(@polaris_innodb_housekeeping_log, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_housekeeping_log;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_housekeeping_user_notes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `housekeeping_user_notes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'housekeeping_user_notes'
);
SET @polaris_innodb_housekeeping_user_notes := COALESCE(@polaris_innodb_housekeeping_user_notes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_housekeeping_user_notes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_infostand_backgrounds := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `infostand_backgrounds` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'infostand_backgrounds'
);
SET @polaris_innodb_infostand_backgrounds := COALESCE(@polaris_innodb_infostand_backgrounds, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_infostand_backgrounds;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_item_plants := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `item_plants` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'item_plants'
);
SET @polaris_innodb_item_plants := COALESCE(@polaris_innodb_item_plants, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_item_plants;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_item_plants_data := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `item_plants_data` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'item_plants_data'
);
SET @polaris_innodb_item_plants_data := COALESCE(@polaris_innodb_item_plants_data, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_item_plants_data;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items'
);
SET @polaris_innodb_items := COALESCE(@polaris_innodb_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_base := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_base` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_base'
);
SET @polaris_innodb_items_base := COALESCE(@polaris_innodb_items_base, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_base;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_crackable := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_crackable` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_crackable'
);
SET @polaris_innodb_items_crackable := COALESCE(@polaris_innodb_items_crackable, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_crackable;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_highscore_data := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_highscore_data` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_highscore_data'
);
SET @polaris_innodb_items_highscore_data := COALESCE(@polaris_innodb_items_highscore_data, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_highscore_data;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_hoppers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_hoppers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_hoppers'
);
SET @polaris_innodb_items_hoppers := COALESCE(@polaris_innodb_items_hoppers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_hoppers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_presents := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_presents` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_presents'
);
SET @polaris_innodb_items_presents := COALESCE(@polaris_innodb_items_presents, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_presents;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_items_teleports := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `items_teleports` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'items_teleports'
);
SET @polaris_innodb_items_teleports := COALESCE(@polaris_innodb_items_teleports, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_items_teleports;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_logs_economy := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `logs_economy` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'logs_economy'
);
SET @polaris_innodb_logs_economy := COALESCE(@polaris_innodb_logs_economy, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_logs_economy;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_logs_hc_payday := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `logs_hc_payday` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'logs_hc_payday'
);
SET @polaris_innodb_logs_hc_payday := COALESCE(@polaris_innodb_logs_hc_payday, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_logs_hc_payday;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_logs_shop_purchases := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `logs_shop_purchases` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'logs_shop_purchases'
);
SET @polaris_innodb_logs_shop_purchases := COALESCE(@polaris_innodb_logs_shop_purchases, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_logs_shop_purchases;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_logs_soundboard := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `logs_soundboard` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'logs_soundboard'
);
SET @polaris_innodb_logs_soundboard := COALESCE(@polaris_innodb_logs_soundboard, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_logs_soundboard;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_marketplace_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `marketplace_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'marketplace_items'
);
SET @polaris_innodb_marketplace_items := COALESCE(@polaris_innodb_marketplace_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_marketplace_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_categories := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_categories` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_categories'
);
SET @polaris_innodb_messenger_categories := COALESCE(@polaris_innodb_messenger_categories, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_categories;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_conversations := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_conversations` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_conversations'
);
SET @polaris_innodb_messenger_conversations := COALESCE(@polaris_innodb_messenger_conversations, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_conversations;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_friendrequests := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_friendrequests` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_friendrequests'
);
SET @polaris_innodb_messenger_friendrequests := COALESCE(@polaris_innodb_messenger_friendrequests, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_friendrequests;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_friendships := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_friendships` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_friendships'
);
SET @polaris_innodb_messenger_friendships := COALESCE(@polaris_innodb_messenger_friendships, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_friendships;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_members := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_members` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_members'
);
SET @polaris_innodb_messenger_members := COALESCE(@polaris_innodb_messenger_members, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_members;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_messages := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_messages` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_messages'
);
SET @polaris_innodb_messenger_messages := COALESCE(@polaris_innodb_messenger_messages, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_messages;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_messenger_offline := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `messenger_offline` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'messenger_offline'
);
SET @polaris_innodb_messenger_offline := COALESCE(@polaris_innodb_messenger_offline, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_messenger_offline;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_mystery_box_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `mystery_box_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'mystery_box_prizes'
);
SET @polaris_innodb_mystery_box_prizes := COALESCE(@polaris_innodb_mystery_box_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_mystery_box_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_namechange_log := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `namechange_log` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'namechange_log'
);
SET @polaris_innodb_namechange_log := COALESCE(@polaris_innodb_namechange_log, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_namechange_log;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_navigator_filter := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `navigator_filter` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'navigator_filter'
);
SET @polaris_innodb_navigator_filter := COALESCE(@polaris_innodb_navigator_filter, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_navigator_filter;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_navigator_flatcats := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `navigator_flatcats` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'navigator_flatcats'
);
SET @polaris_innodb_navigator_flatcats := COALESCE(@polaris_innodb_navigator_flatcats, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_navigator_flatcats;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_navigator_lifted_rooms := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `navigator_lifted_rooms` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'navigator_lifted_rooms'
);
SET @polaris_innodb_navigator_lifted_rooms := COALESCE(@polaris_innodb_navigator_lifted_rooms, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_navigator_lifted_rooms;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_navigator_publiccats := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `navigator_publiccats` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'navigator_publiccats'
);
SET @polaris_innodb_navigator_publiccats := COALESCE(@polaris_innodb_navigator_publiccats, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_navigator_publiccats;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_navigator_publics := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `navigator_publics` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'navigator_publics'
);
SET @polaris_innodb_navigator_publics := COALESCE(@polaris_innodb_navigator_publics, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_navigator_publics;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_nux_gifts := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `nux_gifts` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'nux_gifts'
);
SET @polaris_innodb_nux_gifts := COALESCE(@polaris_innodb_nux_gifts, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_nux_gifts;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_password_resets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `password_resets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'password_resets'
);
SET @polaris_innodb_password_resets := COALESCE(@polaris_innodb_password_resets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_password_resets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_permission_audit := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `permission_audit` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'permission_audit'
);
SET @polaris_innodb_permission_audit := COALESCE(@polaris_innodb_permission_audit, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_permission_audit;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_permission_definitions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `permission_definitions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'permission_definitions'
);
SET @polaris_innodb_permission_definitions := COALESCE(@polaris_innodb_permission_definitions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_permission_definitions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_permission_ranks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `permission_ranks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'permission_ranks'
);
SET @polaris_innodb_permission_ranks := COALESCE(@polaris_innodb_permission_ranks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_permission_ranks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_permissions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `permissions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'permissions'
);
SET @polaris_innodb_permissions := COALESCE(@polaris_innodb_permissions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_permissions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_actions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_actions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_actions'
);
SET @polaris_innodb_pet_actions := COALESCE(@polaris_innodb_pet_actions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_actions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_breeding := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_breeding` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_breeding'
);
SET @polaris_innodb_pet_breeding := COALESCE(@polaris_innodb_pet_breeding, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_breeding;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_breeding_races := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_breeding_races` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_breeding_races'
);
SET @polaris_innodb_pet_breeding_races := COALESCE(@polaris_innodb_pet_breeding_races, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_breeding_races;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_breeds := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_breeds` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_breeds'
);
SET @polaris_innodb_pet_breeds := COALESCE(@polaris_innodb_pet_breeds, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_breeds;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_commands := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_commands` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_commands'
);
SET @polaris_innodb_pet_commands := COALESCE(@polaris_innodb_pet_commands, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_commands;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_commands_data := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_commands_data` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_commands_data'
);
SET @polaris_innodb_pet_commands_data := COALESCE(@polaris_innodb_pet_commands_data, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_commands_data;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_drinks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_drinks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_drinks'
);
SET @polaris_innodb_pet_drinks := COALESCE(@polaris_innodb_pet_drinks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_drinks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_foods := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_foods` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_foods'
);
SET @polaris_innodb_pet_foods := COALESCE(@polaris_innodb_pet_foods, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_foods;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_items'
);
SET @polaris_innodb_pet_items := COALESCE(@polaris_innodb_pet_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_pet_vocals := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `pet_vocals` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pet_vocals'
);
SET @polaris_innodb_pet_vocals := COALESCE(@polaris_innodb_pet_vocals, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_pet_vocals;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_polls := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `polls` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'polls'
);
SET @polaris_innodb_polls := COALESCE(@polaris_innodb_polls, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_polls;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_polls_answers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `polls_answers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'polls_answers'
);
SET @polaris_innodb_polls_answers := COALESCE(@polaris_innodb_polls_answers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_polls_answers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_polls_questions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `polls_questions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'polls_questions'
);
SET @polaris_innodb_polls_questions := COALESCE(@polaris_innodb_polls_questions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_polls_questions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_quests := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `quests` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'quests'
);
SET @polaris_innodb_quests := COALESCE(@polaris_innodb_quests, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_quests;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_random_words := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `random_words` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'random_words'
);
SET @polaris_innodb_random_words := COALESCE(@polaris_innodb_random_words, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_random_words;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_recycler_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `recycler_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'recycler_prizes'
);
SET @polaris_innodb_recycler_prizes := COALESCE(@polaris_innodb_recycler_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_recycler_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_reward_track_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `reward_track_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reward_track_prizes'
);
SET @polaris_innodb_reward_track_prizes := COALESCE(@polaris_innodb_reward_track_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_reward_track_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_reward_track_task_levels := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `reward_track_task_levels` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reward_track_task_levels'
);
SET @polaris_innodb_reward_track_task_levels := COALESCE(@polaris_innodb_reward_track_task_levels, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_reward_track_task_levels;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_reward_track_tasks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `reward_track_tasks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reward_track_tasks'
);
SET @polaris_innodb_reward_track_tasks := COALESCE(@polaris_innodb_reward_track_tasks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_reward_track_tasks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_reward_track_texts := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `reward_track_texts` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reward_track_texts'
);
SET @polaris_innodb_reward_track_texts := COALESCE(@polaris_innodb_reward_track_texts, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_reward_track_texts;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_reward_tracks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `reward_tracks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reward_tracks'
);
SET @polaris_innodb_reward_tracks := COALESCE(@polaris_innodb_reward_tracks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_reward_tracks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_bans := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_bans` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_bans'
);
SET @polaris_innodb_room_bans := COALESCE(@polaris_innodb_room_bans, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_bans;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_competition_entries := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_competition_entries` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_competition_entries'
);
SET @polaris_innodb_room_competition_entries := COALESCE(@polaris_innodb_room_competition_entries, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_competition_entries;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_competition_votes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_competition_votes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_competition_votes'
);
SET @polaris_innodb_room_competition_votes := COALESCE(@polaris_innodb_room_competition_votes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_competition_votes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_competitions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_competitions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_competitions'
);
SET @polaris_innodb_room_competitions := COALESCE(@polaris_innodb_room_competitions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_competitions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_enter_log := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_enter_log` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_enter_log'
);
SET @polaris_innodb_room_enter_log := COALESCE(@polaris_innodb_room_enter_log, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_enter_log;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_furni_wired_variables := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_furni_wired_variables` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_furni_wired_variables'
);
SET @polaris_innodb_room_furni_wired_variables := COALESCE(@polaris_innodb_room_furni_wired_variables, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_furni_wired_variables;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_game_scores := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_game_scores` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_game_scores'
);
SET @polaris_innodb_room_game_scores := COALESCE(@polaris_innodb_room_game_scores, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_game_scores;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_models := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_models` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_models'
);
SET @polaris_innodb_room_models := COALESCE(@polaris_innodb_room_models, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_models;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_models_custom := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_models_custom` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_models_custom'
);
SET @polaris_innodb_room_models_custom := COALESCE(@polaris_innodb_room_models_custom, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_models_custom;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_mutes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_mutes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_mutes'
);
SET @polaris_innodb_room_mutes := COALESCE(@polaris_innodb_room_mutes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_mutes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_promotions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_promotions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_promotions'
);
SET @polaris_innodb_room_promotions := COALESCE(@polaris_innodb_room_promotions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_promotions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_raid_incidents := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_raid_incidents` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_raid_incidents'
);
SET @polaris_innodb_room_raid_incidents := COALESCE(@polaris_innodb_room_raid_incidents, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_raid_incidents;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_raid_protection := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_raid_protection` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_raid_protection'
);
SET @polaris_innodb_room_raid_protection := COALESCE(@polaris_innodb_room_raid_protection, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_raid_protection;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_rights := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_rights` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_rights'
);
SET @polaris_innodb_room_rights := COALESCE(@polaris_innodb_room_rights, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_rights;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_templates := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_templates` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_templates'
);
SET @polaris_innodb_room_templates := COALESCE(@polaris_innodb_room_templates, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_templates;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_templates_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_templates_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_templates_items'
);
SET @polaris_innodb_room_templates_items := COALESCE(@polaris_innodb_room_templates_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_templates_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_trade_log := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_trade_log` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_trade_log'
);
SET @polaris_innodb_room_trade_log := COALESCE(@polaris_innodb_room_trade_log, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_trade_log;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_trade_log_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_trade_log_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_trade_log_items'
);
SET @polaris_innodb_room_trade_log_items := COALESCE(@polaris_innodb_room_trade_log_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_trade_log_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_trax := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_trax` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_trax'
);
SET @polaris_innodb_room_trax := COALESCE(@polaris_innodb_room_trax, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_trax;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_trax_playlist := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_trax_playlist` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_trax_playlist'
);
SET @polaris_innodb_room_trax_playlist := COALESCE(@polaris_innodb_room_trax_playlist, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_trax_playlist;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_user_wired_variables := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_user_wired_variables` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_user_wired_variables'
);
SET @polaris_innodb_room_user_wired_variables := COALESCE(@polaris_innodb_room_user_wired_variables, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_user_wired_variables;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_votes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_votes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_votes'
);
SET @polaris_innodb_room_votes := COALESCE(@polaris_innodb_room_votes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_votes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_wired_array_entries := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_wired_array_entries` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_wired_array_entries'
);
SET @polaris_innodb_room_wired_array_entries := COALESCE(@polaris_innodb_room_wired_array_entries, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_wired_array_entries;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_wired_array_values := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_wired_array_values` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_wired_array_values'
);
SET @polaris_innodb_room_wired_array_values := COALESCE(@polaris_innodb_room_wired_array_values, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_wired_array_values;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_wired_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_wired_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_wired_settings'
);
SET @polaris_innodb_room_wired_settings := COALESCE(@polaris_innodb_room_wired_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_wired_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_wired_variables := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_wired_variables` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_wired_variables'
);
SET @polaris_innodb_room_wired_variables := COALESCE(@polaris_innodb_room_wired_variables, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_wired_variables;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_room_wordfilter := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `room_wordfilter` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'room_wordfilter'
);
SET @polaris_innodb_room_wordfilter := COALESCE(@polaris_innodb_room_wordfilter, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_room_wordfilter;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_rooms := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `rooms` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'rooms'
);
SET @polaris_innodb_rooms := COALESCE(@polaris_innodb_rooms, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_rooms;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_sanction_levels := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `sanction_levels` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sanction_levels'
);
SET @polaris_innodb_sanction_levels := COALESCE(@polaris_innodb_sanction_levels, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_sanction_levels;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_sanctions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `sanctions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sanctions'
);
SET @polaris_innodb_sanctions := COALESCE(@polaris_innodb_sanctions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_sanctions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_session_recovery_tickets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `session_recovery_tickets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'session_recovery_tickets'
);
SET @polaris_innodb_session_recovery_tickets := COALESCE(@polaris_innodb_session_recovery_tickets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_session_recovery_tickets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_snowwar_arenas := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `snowwar_arenas` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'snowwar_arenas'
);
SET @polaris_innodb_snowwar_arenas := COALESCE(@polaris_innodb_snowwar_arenas, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_snowwar_arenas;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_snowwar_game_tokens := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `snowwar_game_tokens` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'snowwar_game_tokens'
);
SET @polaris_innodb_snowwar_game_tokens := COALESCE(@polaris_innodb_snowwar_game_tokens, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_snowwar_game_tokens;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_snowwar_scores := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `snowwar_scores` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'snowwar_scores'
);
SET @polaris_innodb_snowwar_scores := COALESCE(@polaris_innodb_snowwar_scores, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_snowwar_scores;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_snowwar_token_offers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `snowwar_token_offers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'snowwar_token_offers'
);
SET @polaris_innodb_snowwar_token_offers := COALESCE(@polaris_innodb_snowwar_token_offers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_snowwar_token_offers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_soundboard_sounds := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `soundboard_sounds` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'soundboard_sounds'
);
SET @polaris_innodb_soundboard_sounds := COALESCE(@polaris_innodb_soundboard_sounds, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_soundboard_sounds;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_soundtracks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `soundtracks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'soundtracks'
);
SET @polaris_innodb_soundtracks := COALESCE(@polaris_innodb_soundtracks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_soundtracks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_special_enables := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `special_enables` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'special_enables'
);
SET @polaris_innodb_special_enables := COALESCE(@polaris_innodb_special_enables, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_special_enables;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_special_items_free_claim_choices := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `special_items_free_claim_choices` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'special_items_free_claim_choices'
);
SET @polaris_innodb_special_items_free_claim_choices := COALESCE(@polaris_innodb_special_items_free_claim_choices, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_special_items_free_claim_choices;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_special_items_free_claims := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `special_items_free_claims` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'special_items_free_claims'
);
SET @polaris_innodb_special_items_free_claims := COALESCE(@polaris_innodb_special_items_free_claims, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_special_items_free_claims;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_cfh_categories := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_cfh_categories` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_cfh_categories'
);
SET @polaris_innodb_support_cfh_categories := COALESCE(@polaris_innodb_support_cfh_categories, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_cfh_categories;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_cfh_topics := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_cfh_topics` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_cfh_topics'
);
SET @polaris_innodb_support_cfh_topics := COALESCE(@polaris_innodb_support_cfh_topics, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_cfh_topics;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_issue_categories := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_issue_categories` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_issue_categories'
);
SET @polaris_innodb_support_issue_categories := COALESCE(@polaris_innodb_support_issue_categories, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_issue_categories;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_issue_presets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_issue_presets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_issue_presets'
);
SET @polaris_innodb_support_issue_presets := COALESCE(@polaris_innodb_support_issue_presets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_issue_presets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_presets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_presets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_presets'
);
SET @polaris_innodb_support_presets := COALESCE(@polaris_innodb_support_presets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_presets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_support_tickets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `support_tickets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'support_tickets'
);
SET @polaris_innodb_support_tickets := COALESCE(@polaris_innodb_support_tickets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_support_tickets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_trax_playlist := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `trax_playlist` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'trax_playlist'
);
SET @polaris_innodb_trax_playlist := COALESCE(@polaris_innodb_trax_playlist, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_trax_playlist;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_treasure_hunt_finds := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `treasure_hunt_finds` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'treasure_hunt_finds'
);
SET @polaris_innodb_treasure_hunt_finds := COALESCE(@polaris_innodb_treasure_hunt_finds, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_treasure_hunt_finds;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_treasure_hunt_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `treasure_hunt_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'treasure_hunt_items'
);
SET @polaris_innodb_treasure_hunt_items := COALESCE(@polaris_innodb_treasure_hunt_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_treasure_hunt_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_treasure_hunt_progress := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `treasure_hunt_progress` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'treasure_hunt_progress'
);
SET @polaris_innodb_treasure_hunt_progress := COALESCE(@polaris_innodb_treasure_hunt_progress, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_treasure_hunt_progress;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_treasure_hunts := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `treasure_hunts` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'treasure_hunts'
);
SET @polaris_innodb_treasure_hunts := COALESCE(@polaris_innodb_treasure_hunts, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_treasure_hunts;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_ui_news := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `ui_news` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'ui_news'
);
SET @polaris_innodb_ui_news := COALESCE(@polaris_innodb_ui_news, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_ui_news;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_cautions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_cautions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_cautions'
);
SET @polaris_innodb_user_cautions := COALESCE(@polaris_innodb_user_cautions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_cautions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_custom_badge := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_custom_badge` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_custom_badge'
);
SET @polaris_innodb_user_custom_badge := COALESCE(@polaris_innodb_user_custom_badge, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_custom_badge;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_nick_icons := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_nick_icons` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_nick_icons'
);
SET @polaris_innodb_user_nick_icons := COALESCE(@polaris_innodb_user_nick_icons, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_nick_icons;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_permission_overrides := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_permission_overrides` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_permission_overrides'
);
SET @polaris_innodb_user_permission_overrides := COALESCE(@polaris_innodb_user_permission_overrides, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_permission_overrides;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_prefixes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_prefixes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_prefixes'
);
SET @polaris_innodb_user_prefixes := COALESCE(@polaris_innodb_user_prefixes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_prefixes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_temporary_ranks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_temporary_ranks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_temporary_ranks'
);
SET @polaris_innodb_user_temporary_ranks := COALESCE(@polaris_innodb_user_temporary_ranks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_temporary_ranks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_visual_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_visual_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_visual_settings'
);
SET @polaris_innodb_user_visual_settings := COALESCE(@polaris_innodb_user_visual_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_visual_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_user_window_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `user_window_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_window_settings'
);
SET @polaris_innodb_user_window_settings := COALESCE(@polaris_innodb_user_window_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_user_window_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
);
SET @polaris_innodb_users := COALESCE(@polaris_innodb_users, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_achievements := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_achievements` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_achievements'
);
SET @polaris_innodb_users_achievements := COALESCE(@polaris_innodb_users_achievements, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_achievements;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_achievements_queue := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_achievements_queue` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_achievements_queue'
);
SET @polaris_innodb_users_achievements_queue := COALESCE(@polaris_innodb_users_achievements_queue, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_achievements_queue;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_badges := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_badges` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_badges'
);
SET @polaris_innodb_users_badges := COALESCE(@polaris_innodb_users_badges, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_badges;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_blocked := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_blocked` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_blocked'
);
SET @polaris_innodb_users_blocked := COALESCE(@polaris_innodb_users_blocked, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_blocked;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_catalog_new_additions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_catalog_new_additions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_catalog_new_additions'
);
SET @polaris_innodb_users_catalog_new_additions := COALESCE(@polaris_innodb_users_catalog_new_additions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_catalog_new_additions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_chat_styles := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_chat_styles` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_chat_styles'
);
SET @polaris_innodb_users_chat_styles := COALESCE(@polaris_innodb_users_chat_styles, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_chat_styles;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_clothing := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_clothing` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_clothing'
);
SET @polaris_innodb_users_clothing := COALESCE(@polaris_innodb_users_clothing, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_clothing;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_collectible_claims := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_collectible_claims` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_collectible_claims'
);
SET @polaris_innodb_users_collectible_claims := COALESCE(@polaris_innodb_users_collectible_claims, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_collectible_claims;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_collectible_outfits := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_collectible_outfits` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_collectible_outfits'
);
SET @polaris_innodb_users_collectible_outfits := COALESCE(@polaris_innodb_users_collectible_outfits, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_collectible_outfits;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_collectibles := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_collectibles` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_collectibles'
);
SET @polaris_innodb_users_collectibles := COALESCE(@polaris_innodb_users_collectibles, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_collectibles;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_collector_stats := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_collector_stats` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_collector_stats'
);
SET @polaris_innodb_users_collector_stats := COALESCE(@polaris_innodb_users_collector_stats, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_collector_stats;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_currency := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_currency` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_currency'
);
SET @polaris_innodb_users_currency := COALESCE(@polaris_innodb_users_currency, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_currency;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_custom_badge_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_custom_badge_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_custom_badge_settings'
);
SET @polaris_innodb_users_custom_badge_settings := COALESCE(@polaris_innodb_users_custom_badge_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_custom_badge_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_daily_tasks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_daily_tasks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_daily_tasks'
);
SET @polaris_innodb_users_daily_tasks := COALESCE(@polaris_innodb_users_daily_tasks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_daily_tasks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_discord_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_discord_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_discord_settings'
);
SET @polaris_innodb_users_discord_settings := COALESCE(@polaris_innodb_users_discord_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_discord_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_earnings_claims := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_earnings_claims` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_earnings_claims'
);
SET @polaris_innodb_users_earnings_claims := COALESCE(@polaris_innodb_users_earnings_claims, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_earnings_claims;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_effects := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_effects` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_effects'
);
SET @polaris_innodb_users_effects := COALESCE(@polaris_innodb_users_effects, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_effects;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_favorite_rooms := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_favorite_rooms` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_favorite_rooms'
);
SET @polaris_innodb_users_favorite_rooms := COALESCE(@polaris_innodb_users_favorite_rooms, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_favorite_rooms;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_first_login_setup := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_first_login_setup` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_first_login_setup'
);
SET @polaris_innodb_users_first_login_setup := COALESCE(@polaris_innodb_users_first_login_setup, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_first_login_setup;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_habbicons := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_habbicons` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_habbicons'
);
SET @polaris_innodb_users_habbicons := COALESCE(@polaris_innodb_users_habbicons, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_habbicons;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_ignored := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_ignored` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_ignored'
);
SET @polaris_innodb_users_ignored := COALESCE(@polaris_innodb_users_ignored, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_ignored;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_marketplace_tokens := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_marketplace_tokens` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_marketplace_tokens'
);
SET @polaris_innodb_users_marketplace_tokens := COALESCE(@polaris_innodb_users_marketplace_tokens, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_marketplace_tokens;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_navigator_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_navigator_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_navigator_settings'
);
SET @polaris_innodb_users_navigator_settings := COALESCE(@polaris_innodb_users_navigator_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_navigator_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_pets := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_pets` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_pets'
);
SET @polaris_innodb_users_pets := COALESCE(@polaris_innodb_users_pets, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_pets;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_profile_images := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_profile_images` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_profile_images'
);
SET @polaris_innodb_users_profile_images := COALESCE(@polaris_innodb_users_profile_images, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_profile_images;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_quests := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_quests` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_quests'
);
SET @polaris_innodb_users_quests := COALESCE(@polaris_innodb_users_quests, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_quests;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_recipes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_recipes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_recipes'
);
SET @polaris_innodb_users_recipes := COALESCE(@polaris_innodb_users_recipes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_recipes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_remember_families := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_remember_families` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_remember_families'
);
SET @polaris_innodb_users_remember_families := COALESCE(@polaris_innodb_users_remember_families, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_remember_families;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_reward_track_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_reward_track_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_reward_track_prizes'
);
SET @polaris_innodb_users_reward_track_prizes := COALESCE(@polaris_innodb_users_reward_track_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_reward_track_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_reward_track_tasks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_reward_track_tasks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_reward_track_tasks'
);
SET @polaris_innodb_users_reward_track_tasks := COALESCE(@polaris_innodb_users_reward_track_tasks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_reward_track_tasks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_reward_tracks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_reward_tracks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_reward_tracks'
);
SET @polaris_innodb_users_reward_tracks := COALESCE(@polaris_innodb_users_reward_tracks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_reward_tracks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_saved_searches := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_saved_searches` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_saved_searches'
);
SET @polaris_innodb_users_saved_searches := COALESCE(@polaris_innodb_users_saved_searches, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_saved_searches;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_settings'
);
SET @polaris_innodb_users_settings := COALESCE(@polaris_innodb_users_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_soundtracks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_soundtracks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_soundtracks'
);
SET @polaris_innodb_users_soundtracks := COALESCE(@polaris_innodb_users_soundtracks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_soundtracks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_special_item_claims := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_special_item_claims` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_special_item_claims'
);
SET @polaris_innodb_users_special_item_claims := COALESCE(@polaris_innodb_users_special_item_claims, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_special_item_claims;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_subscriptions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_subscriptions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_subscriptions'
);
SET @polaris_innodb_users_subscriptions := COALESCE(@polaris_innodb_users_subscriptions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_subscriptions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_target_offer_purchases := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_target_offer_purchases` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_target_offer_purchases'
);
SET @polaris_innodb_users_target_offer_purchases := COALESCE(@polaris_innodb_users_target_offer_purchases, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_target_offer_purchases;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_wardrobe := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_wardrobe` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_wardrobe'
);
SET @polaris_innodb_users_wardrobe := COALESCE(@polaris_innodb_users_wardrobe, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_wardrobe;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_wired_earnings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_wired_earnings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_wired_earnings'
);
SET @polaris_innodb_users_wired_earnings := COALESCE(@polaris_innodb_users_wired_earnings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_wired_earnings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_users_wordfilter := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `users_wordfilter` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users_wordfilter'
);
SET @polaris_innodb_users_wordfilter := COALESCE(@polaris_innodb_users_wordfilter, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_users_wordfilter;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_voucher_history := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `voucher_history` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'voucher_history'
);
SET @polaris_innodb_voucher_history := COALESCE(@polaris_innodb_voucher_history, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_voucher_history;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_vouchers := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `vouchers` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'vouchers'
);
SET @polaris_innodb_vouchers := COALESCE(@polaris_innodb_vouchers, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_vouchers;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wheel_prizes := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wheel_prizes` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wheel_prizes'
);
SET @polaris_innodb_wheel_prizes := COALESCE(@polaris_innodb_wheel_prizes, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wheel_prizes;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wheel_recent_wins := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wheel_recent_wins` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wheel_recent_wins'
);
SET @polaris_innodb_wheel_recent_wins := COALESCE(@polaris_innodb_wheel_recent_wins, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wheel_recent_wins;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wheel_user_state := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wheel_user_state` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wheel_user_state'
);
SET @polaris_innodb_wheel_user_state := COALESCE(@polaris_innodb_wheel_user_state, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wheel_user_state;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_chest_items := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_chest_items` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_chest_items'
);
SET @polaris_innodb_wired_chest_items := COALESCE(@polaris_innodb_wired_chest_items, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_chest_items;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_chest_transactions := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_chest_transactions` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_chest_transactions'
);
SET @polaris_innodb_wired_chest_transactions := COALESCE(@polaris_innodb_wired_chest_transactions, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_chest_transactions;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_chests := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_chests` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_chests'
);
SET @polaris_innodb_wired_chests := COALESCE(@polaris_innodb_wired_chests, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_chests;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_emulator_settings := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_emulator_settings` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_emulator_settings'
);
SET @polaris_innodb_wired_emulator_settings := COALESCE(@polaris_innodb_wired_emulator_settings, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_emulator_settings;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_link_endpoints := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_link_endpoints` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_link_endpoints'
);
SET @polaris_innodb_wired_link_endpoints := COALESCE(@polaris_innodb_wired_link_endpoints, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_link_endpoints;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_link_networks := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_link_networks` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_link_networks'
);
SET @polaris_innodb_wired_link_networks := COALESCE(@polaris_innodb_wired_link_networks, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_link_networks;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wired_rewards_given := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wired_rewards_given` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wired_rewards_given'
);
SET @polaris_innodb_wired_rewards_given := COALESCE(@polaris_innodb_wired_rewards_given, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wired_rewards_given;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_wordfilter := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `wordfilter` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'wordfilter'
);
SET @polaris_innodb_wordfilter := COALESCE(@polaris_innodb_wordfilter, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_wordfilter;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

SET @polaris_innodb_youtube_playlists := (
    SELECT IF(ENGINE = 'MyISAM', 'ALTER TABLE `youtube_playlists` ENGINE=InnoDB ROW_FORMAT=DYNAMIC', 'DO 0')
    FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'youtube_playlists'
);
SET @polaris_innodb_youtube_playlists := COALESCE(@polaris_innodb_youtube_playlists, 'DO 0');
PREPARE polaris_innodb_stmt FROM @polaris_innodb_youtube_playlists;
EXECUTE polaris_innodb_stmt;
DEALLOCATE PREPARE polaris_innodb_stmt;

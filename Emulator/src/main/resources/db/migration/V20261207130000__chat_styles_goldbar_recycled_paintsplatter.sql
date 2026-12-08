-- Chat styles 1028 (gold bar), 10000 (recycled) and 10001 (paint splatter) arrive ready to buy, so a hotel has
-- nothing to run by hand:
--   * a `chat_bubbles` row for each, which the server needs before it relays a style id above 1000;
--   * one offer per style (catalog_name chat_style_<id>, no furni) on the "chat_styles" catalogue page, which is
--     created when the hotel does not have it yet;
--   * `chat_bubbles.catalog_item_id` pointing at that offer, which is what sells and grants the style.
--
-- A hotel that already ran Database/Optional/chat_styles_catalog.sql keeps its page, offers and prices: the page and
-- the offers are found again by caption_save and catalog_name. A `chat_bubbles` row the hotel made itself keeps its
-- name and flags, and an offer it already points at.
--
-- No other style is touched: the styles a hotel gives away stay free.

DROP TEMPORARY TABLE IF EXISTS `tmp_new_chat_style_offers`;
CREATE TEMPORARY TABLE `tmp_new_chat_style_offers` (
    `style_id` INT NOT NULL PRIMARY KEY,
    `name` VARCHAR(64) NOT NULL
);

INSERT INTO `tmp_new_chat_style_offers` (`style_id`, `name`) VALUES
    (1028, 'NFT_GOLDBAR'),
    (10000, 'RECYCLED'),
    (10001, 'PAINTSPLATTER');

INSERT INTO `catalog_pages` (`parent_id`, `caption_save`, `caption`, `page_layout`, `icon_image`, `min_rank`, `order_num`, `visible`, `enabled`, `page_headline`, `page_teaser`, `page_text1`, `page_text2`)
SELECT -1, 'chat_styles', 'Chat styles', 'default_3x3', 1, 1, 99, '1', '1', '', '',
       'Give your messages a look of their own with a new chat bubble.', 'Pick the bubbles you bought in the chat bar.'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `catalog_pages` WHERE `caption_save` = 'chat_styles');

SET @chat_styles_page_id := (SELECT MIN(`id`) FROM `catalog_pages` WHERE `caption_save` = 'chat_styles');

INSERT INTO `catalog_items` (`item_ids`, `page_id`, `catalog_name`, `cost_credits`, `cost_points`, `points_type`, `amount`, `order_number`, `offer_id`, `extradata`, `have_offer`, `club_only`)
SELECT '', @chat_styles_page_id, CONCAT('chat_style_', s.`style_id`), 5, 0, 0, 1,
       s.`style_id`, -1, '', '1', '0'
FROM `tmp_new_chat_style_offers` s
WHERE NOT EXISTS (
    SELECT 1 FROM `catalog_items` c
    WHERE c.`page_id` = @chat_styles_page_id
      AND CONVERT(c.`catalog_name` USING utf8mb4) COLLATE utf8mb4_general_ci
          = CONVERT(CONCAT('chat_style_', s.`style_id`) USING utf8mb4) COLLATE utf8mb4_general_ci
);

INSERT INTO `chat_bubbles` (`type`, `name`, `permission`, `overridable`, `triggers_talking_furniture`, `catalog_item_id`)
SELECT s.`style_id`, s.`name`, '', 1, 1, c.`id`
FROM `tmp_new_chat_style_offers` s
JOIN `catalog_items` c
  ON c.`page_id` = @chat_styles_page_id
 AND CONVERT(c.`catalog_name` USING utf8mb4) COLLATE utf8mb4_general_ci
          = CONVERT(CONCAT('chat_style_', s.`style_id`) USING utf8mb4) COLLATE utf8mb4_general_ci
ON DUPLICATE KEY UPDATE
    `catalog_item_id` = IF(`chat_bubbles`.`catalog_item_id` > 0, `chat_bubbles`.`catalog_item_id`, VALUES(`catalog_item_id`));

DROP TEMPORARY TABLE IF EXISTS `tmp_new_chat_style_offers`;

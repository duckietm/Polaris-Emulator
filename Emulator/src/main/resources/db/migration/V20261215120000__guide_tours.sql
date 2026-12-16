-- Guide tours: one row per finished help session of the guide tool, with the helper, the newcomer,
-- the question, how long it took, how many chat messages were sent and whether the newcomer would
-- recommend the helper ('unknown' when the newcomer gave no answer). Rows are only added. Idempotent.

CREATE TABLE IF NOT EXISTS `guide_tours` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `helper_id` int(11) NOT NULL DEFAULT 0,
  `noob_id` int(11) NOT NULL,
  `help_request` varchar(255) NOT NULL DEFAULT '',
  `recommended` enum('unknown','yes','no') NOT NULL DEFAULT 'unknown',
  `started_at` int(11) NOT NULL DEFAULT 0,
  `ended_at` int(11) NOT NULL DEFAULT 0,
  `messages` int(11) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `helper` (`helper_id`, `id`),
  KEY `noob` (`noob_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

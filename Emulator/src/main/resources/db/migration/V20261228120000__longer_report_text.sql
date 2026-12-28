-- A report may hold 1000 characters, and an unlawful-activity report adds the reporter's name and e-mail (255 each), but
-- the column kept 500: the end was cut off, or the ticket was not saved. The index over the whole text no longer fits.
ALTER TABLE `support_tickets` DROP INDEX IF EXISTS `issue`;
ALTER TABLE `support_tickets` MODIFY `issue` VARCHAR(2000) NOT NULL DEFAULT '';
ALTER TABLE `support_tickets` ADD INDEX IF NOT EXISTS `issue` (`issue`(191));

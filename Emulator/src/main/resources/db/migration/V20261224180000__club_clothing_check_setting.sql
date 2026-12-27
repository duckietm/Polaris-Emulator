-- Switch for refusing Habbo Club clothing, club colours and wardrobe saves of players without the club. Off keeps
-- what the emulator did; a value an operator already set is kept.
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('hotel.users.clothingvalidation.clubsets', '0', 'Users: Habbo Club clothing, club colours and saving wardrobe slots need an active club (reads the figuredata, items.figuredata.path).')
ON DUPLICATE KEY UPDATE `value` = `value`;

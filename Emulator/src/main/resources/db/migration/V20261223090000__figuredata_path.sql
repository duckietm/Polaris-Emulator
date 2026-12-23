-- Where the server finds the client's FigureData.json: a set with sellable off there is free to wear, also when a
-- clothing furni unlocks it. Empty looks beside the furnidata (items.furnidata.path).
INSERT INTO `emulator_settings` (`key`, `value`, `comment`) VALUES
    ('items.figuredata.path', '', 'Clothing: file or http(s) URL of the client''s FigureData.json, whose sellable flags say which sets have to be owned. Empty: beside the furnidata.')
ON DUPLICATE KEY UPDATE `value` = `value`;

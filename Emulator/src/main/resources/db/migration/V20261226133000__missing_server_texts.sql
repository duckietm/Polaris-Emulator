-- Texts the emulator asks for that no migration defined: the player got an empty message, or a sentence with a gap in
-- it. A text the hotel already has keeps its own wording. Idempotent.
--
-- The currency names follow `seasonal.name.<type>`: diamonds (5) had none, and the emeralds' (1001) was only added to
-- `emulator_settings`, where the commands do not look.

INSERT INTO `emulator_texts` (`key`, `value`)
VALUES
    ('commands.error.cmd_badge.unknown_user', 'Target Habbo does not exist.'),
    ('commands.error.cmd_dance.invalid_dance', 'Please use a valid number!'),
    ('commands.error.cmd_dance.outside_bounds', 'Please use a number between 0 and 4'),
    ('commands.error.cmd_dance.usage', 'Please specify a dance from 0 to 4!'),
    ('commands.error.cmd_empty', 'Target Habbo does not exist or is not online.'),
    ('commands.error.cmd_empty_bots', 'Target Habbo does not exist or is not online.'),
    ('commands.error.cmd_empty_pets', 'Target Habbo does not exist or is not online.'),
    ('commands.keys.cmd_roomfx', 'roomfx'),
    ('commands.error.cmd_roomfx.unknown', 'Effects: rotate, shake, zoom, disco.'),
    ('commands.succes.cmd_diagonal.enabled', 'You can now walk diagonally!'),
    ('generic.pet.id', 'ID'),
    ('seasonal.name.5', 'Diamonds'),
    ('seasonal.name.1001', 'Emeralds'),
    ('scripter.warning.catalog.amount', '%username% tried to buy several of %itemname% at once from page %pagename%, which is not sold in quantity!'),
    ('scripter.warning.marketplace.negative', '%username% tried to sell an %itemname% for %credits% credits on the marketplace!'),
    ('nux.step.1', 'This is the hotel view. Come back here to see the news.'),
    ('nux.step.2', 'Find rooms to visit in the navigator.'),
    ('nux.step.3', 'Type here to talk to the people in the room.'),
    ('nux.step.4', 'Missed something? The chat history keeps what was said.'),
    ('nux.step.5', 'Change your look whenever you like.'),
    ('nux.step.6', 'The shop has furni to build your own room with.'),
    ('nux.step.7', 'These are your credits.'),
    ('nux.step.8', 'These are your duckets.'),
    ('nux.step.9', 'These are your diamonds.'),
    ('nux.step.10', 'Your friends are here. Add the people you meet.'),
    ('nux.step.11', 'That was the tour. Open the navigator and pick a room!')
ON DUPLICATE KEY UPDATE `value` = `value`;

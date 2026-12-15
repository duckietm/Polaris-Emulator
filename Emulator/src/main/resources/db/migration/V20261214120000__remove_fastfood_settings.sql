-- FastFood (BaseJump) is played from the CMS games overlay; the emulator no longer offers it in the game center
-- and nothing reads these settings any more.

DELETE FROM `emulator_settings` WHERE `key` IN (
	'basejump.url',
	'basejump.assets.url',
	'images.gamecenter.basejump',
	'gamecenter.fastfood.apiKey',
	'gamecenter.fastfood.assets',
	'gamecenter.fastfood.background.color',
	'gamecenter.fastfood.enabled',
	'gamecenter.fastfood.text.color',
	'gamecenter.fastfood.theme'
);

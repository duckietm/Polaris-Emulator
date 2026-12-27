-- The report topics of a fresh hotel had numbers of their own, while every client names a topic by the official number
-- (help.cfh.topic.<id>): "Violence" was shown as "Deliberately disrupting", and its automatic ignore closed the wrong
-- reports. This gives the numbers their official meaning. A hotel that changed anything in these two tables is left
-- alone: every statement asks @polaris_cfh_untouched, which is 1 only for the shipped rows.
SET @polaris_cfh_untouched := (
    SELECT IF(
        (SELECT COUNT(*) FROM `support_cfh_topics`) = 32
        AND (SELECT COUNT(*) FROM `support_cfh_categories`) = 6
        AND (SELECT COUNT(*) FROM `support_cfh_categories`
             WHERE CONCAT(`id`, ':', `name_internal`) IN
                   ('1:cyber', '2:scamming', '3:badwords', '4:badbehavior', '5:account', '6:hacking')) = 6
        AND (SELECT COUNT(*) FROM `support_cfh_topics`
             WHERE `default_sanction` = 0 AND `ignore_target` = '0' AND `action` <> 'mods') = 16
        AND (SELECT SUM(CHAR_LENGTH(`auto_reply`)) FROM `support_cfh_topics`) = 3682
        AND (SELECT SUM(CRC32(CONCAT(`id`, ':', `category_id`, ':', `name_internal`, ':', `action`)))
             FROM `support_cfh_topics`) = 73159222700,
        1, 0)
);

CREATE TEMPORARY TABLE `polaris_cfh_replies` AS
SELECT `id`, `auto_reply` FROM `support_cfh_topics` WHERE @polaris_cfh_untouched = 1;

DELETE FROM `support_cfh_topics` WHERE @polaris_cfh_untouched = 1;
DELETE FROM `support_cfh_categories` WHERE @polaris_cfh_untouched = 1;

INSERT INTO `support_cfh_categories` (`id`, `name_internal`, `name_external`)
SELECT `id`, `name_internal`, `name_external` FROM (
    SELECT 1 AS `id`, 'sexual_content' AS `name_internal`, 'Sexual content' AS `name_external`
    UNION ALL SELECT 2, 'pii_meeting_irl', 'Personal information or meeting in real life'
    UNION ALL SELECT 3, 'scamming', 'Scamming'
    UNION ALL SELECT 4, 'trolling_bad_behavior', 'Trolling and bad behaviour'
    UNION ALL SELECT 5, 'violent_behavior', 'Violent behaviour'
    UNION ALL SELECT 6, 'game_interruption', 'Interrupting the game'
    UNION ALL SELECT 7, 'unlawful_activity', 'Unlawful activity'
) AS `official`
WHERE @polaris_cfh_untouched = 1;

-- `reply` is the shipped topic whose automatic reply the topic keeps: the texts are the hotel's own.
INSERT INTO `support_cfh_topics`
    (`id`, `category_id`, `name_internal`, `name_external`, `action`, `ignore_target`, `auto_reply`, `default_sanction`)
SELECT `official`.`id`, `category_id`, `name_internal`, `name_external`, `action`, '0', `replies`.`auto_reply`, 0
FROM (
    SELECT 1 AS `id`, 1 AS `category_id`, 'sexual.talk' AS `name_internal`, 'Sexual talk' AS `name_external`,
           'auto_ignore' AS `action`, 1 AS `reply`
    UNION ALL SELECT 2, 1, 'sexual.cybersex', 'Asking for or offering cybersex', 'auto_ignore', 2
    UNION ALL SELECT 3, 1, 'sexual.webcam', 'Asking for or offering webcam sex or sexual images', 'mods', 0
    UNION ALL SELECT 6, 2, 'pii.meeting', 'Meeting in real life', 'mods', 0
    UNION ALL SELECT 8, 2, 'pii.sharing', 'Asking for or sharing personal information', 'mods', 0
    UNION ALL SELECT 9, 3, 'scamming.sites', 'Scam sites or retro links', 'mods', 0
    UNION ALL SELECT 10, 3, 'scamming.trading', 'Buying or selling furni, credits or accounts', 'mods', 0
    UNION ALL SELECT 11, 3, 'scamming.stealing', 'Stealing furni, credits or accounts', 'mods', 0
    UNION ALL SELECT 12, 4, 'behavior.bullying', 'Insulting or bullying', 'mods', 0
    UNION ALL SELECT 13, 4, 'behavior.name', 'Inappropriate name', 'mods', 0
    UNION ALL SELECT 14, 4, 'behavior.language', 'Bad language', 'auto_ignore', 20
    UNION ALL SELECT 15, 7, 'unlawful.drugs', 'Drug promotion', 'mods', 0
    UNION ALL SELECT 16, 3, 'scamming.gambling', 'Gambling', 'auto_reply', 9
    UNION ALL SELECT 17, 4, 'behavior.staff', 'Pretending to be staff', 'mods', 0
    UNION ALL SELECT 18, 4, 'behavior.young', 'Too young for the hotel', 'mods', 0
    UNION ALL SELECT 19, 5, 'violent.hate', 'Hate speech', 'mods', 0
    UNION ALL SELECT 20, 5, 'violent.behavior', 'Violent behaviour', 'mods', 0
    UNION ALL SELECT 21, 5, 'violent.selfharm', 'Self-harm', 'mods', 0
    UNION ALL SELECT 22, 6, 'game.disrupting', 'Deliberately disrupting', 'auto_reply', 15
    UNION ALL SELECT 23, 6, 'game.blocking', 'Blocking', 'auto_reply', 16
    UNION ALL SELECT 24, 4, 'behavior.room', 'Inappropriate room', 'mods', 0
    UNION ALL SELECT 29, 6, 'game.clones', 'Clone attacks', 'mods', 0
    UNION ALL SELECT 30, 1, 'sexual.links', 'Sex links', 'mods', 0
    UNION ALL SELECT 31, 1, 'sexual.behavior', 'Inappropriate sexual behaviour', 'mods', 0
    UNION ALL SELECT 32, 3, 'scamming.tricks', 'Hack or scam tricks', 'mods', 0
    UNION ALL SELECT 33, 3, 'scamming.fraud', 'Suspected fraud', 'mods', 0
    UNION ALL SELECT 34, 4, 'behavior.grouporevent', 'Inappropriate room, group or event', 'mods', 0
    UNION ALL SELECT 35, 6, 'game.scripting', 'Scripting', 'mods', 0
    UNION ALL SELECT 39, 7, 'unlawful.childabuse', 'Sexual abuse or exploitation of children', 'mods', 0
    UNION ALL SELECT 40, 7, 'unlawful.other', 'Unlawful activity', 'mods', 0
) AS `official`
LEFT JOIN `polaris_cfh_replies` AS `replies` ON `replies`.`id` = `official`.`reply`
WHERE @polaris_cfh_untouched = 1;

DROP TEMPORARY TABLE `polaris_cfh_replies`;

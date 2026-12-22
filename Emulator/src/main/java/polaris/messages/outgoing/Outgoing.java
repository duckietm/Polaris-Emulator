package polaris.messages.outgoing;

public class Outgoing {
    public static final int PetStatusUpdateComposer = 1907; // error 404

    public static final int CfhTopicsMessageComposer = 325;
    // Player-facing wired chest (Scrigno)
    public static final int ChestDataComposer = 9312;
    public static final int ChestLogComposer = 9319;
    public static final int ChestFurniChunkComposer = 9322;
    public static final int ChestFurniDeltaComposer = 9323;
    public static final int ChestOpenComposer = 9327;
    public static final int WiredChestRoomLogsComposer = 9328;
    public static final int WiredChestLockStateComposer = 9329;
    public static final int WiredChestTransactionDetailsComposer = 9330;
    public static final int WiredTradeOpenComposer = 9331;
    public static final int WiredTradeItemsComposer = 9332;
    public static final int WiredTradeCancelledComposer = 9333;
    public static final int WiredTradeCompletedComposer = 9334;
    public static final int ChestUpgradeResultComposer = 9335;
    public static final int ChestNotificationComposer = 9336;
    // AIR wired chest model (WIN63-202610131318); ids from our custom range, never the rotated table.
    public static final int ChestCoinsComposer = 9337;
    public static final int ChestSettingsUpdatedComposer = 9338;
    public static final int WiredTransactionSuccessComposer = 9339;
    public static final int WiredTransactionFailComposer = 9346;
    public static final int WiredTradeErrorComposer = 9347;
    // Official contract editor (AIR WiredContractController).
    public static final int WiredContractOpenComposer = 9348;
    public static final int WiredContractContentsComposer = 9349;
    public static final int WiredContractUpdateResultComposer = 9352;
    public static final int FavoriteRoomsCountComposer = 151;
    public static final int UserCurrencyComposer = 2018;
    public static final int RedeemVoucherOKComposer = 3336;
    public static final int RoomUserShoutComposer = 1036;
    public static final int RoomUserStatusComposer = 1640;
    public static final int RoomUserDataComposer = 3920;
    public static final int RoomAddRightsListComposer = 2088;
    public static final int RoomRemoveRightsListComposer = 1327;
    public static final int RoomRightsListComposer = 1284;
    public static final int RoomUserHandItemComposer = 1474;
    public static final int RoomUsersComposer = 374;
    public static final int FriendRequestComposer = 2219;
    public static final int GuildBoughtComposer = 2808;
    public static final int AddUserBadgeComposer = 2493;
    public static final int RecyclerCompleteComposer = 468;
    public static final int GuildBuyRoomsComposer = 2159;
    public static final int FriendsComposer = 3130;
    public static final int StalkErrorComposer = 3048;
    public static final int TradeCloseWindowComposer = 1001;
    public static final int RemoveFloorItemComposer = 2703;
    public static final int InventoryPetsComposer = 3522;
    public static final int UserCreditsComposer = 3475;
    public static final int WiredTriggerDataComposer = 383;
    // Official AIR wired addon, selector and variable definitions (build WIN63-202610131318).
    public static final int WiredAddonDataComposer = 2168;
    public static final int WiredSelectorDataComposer = 2509;
    public static final int WiredVariableDataComposer = 2955;
    public static final int TradeStoppedComposer = 1373;
    public static final int ModToolUserChatlogComposer = 3377;
    public static final int GuildInfoComposer = 1702;
    public static final int UserPermissionsComposer = 411;
    public static final int PetNameErrorComposer = 1503;
    public static final int TradeStartFailComposer = 217;
    public static final int AddUserItemComposer = 2103;
    public static final int InventoryBotsComposer = 3086;
    public static final int CanCreateRoomComposer = 378;
    public static final int MarketplaceBuyErrorComposer = 2032;
    public static final int BonusRareComposer = 1533;
    public static final int HotelViewComposer = 122;
    public static final int UpdateFriendComposer = 2800;
    public static final int FloorItemUpdateComposer = 3776;
    public static final int WiredMovementsComposer = 3999;
    public static final int RoomAccessDeniedComposer = 878;
    public static final int GuildFurniWidgetComposer = 3293;
    public static final int GiftConfigurationComposer = 2234;
    // AIR 15 special items display: has-claimed response (official id)
    public static final int HasClaimedProductComposer = 266;
    // Official claim result (claimId, result), read by the cursed dragon adoption window
    public static final int ClaimProductResultComposer = 43;
    public static final int FirstLoginSetupComposer = 9496; // CUSTOM (first-login setup of a CMS account)
    public static final int UserClubComposer = 954;
    public static final int InventoryBadgesComposer = 717;
    public static final int BadgeInfoComposer = 3228;
    public static final int RoomUserTypingComposer = 1717;
    public static final int GuildJoinErrorComposer = 762;
    public static final int RoomCategoriesComposer = 1562;
    public static final int InventoryAchievementsComposer = 2501;
    public static final int MarketplaceItemInfoComposer = 725;
    public static final int RoomRelativeMapComposer = 2753;
    public static final int ModToolComposerTwo = 2335;
    public static final int IssueDeletedComposer = 3192;
    public static final int RoomRightsComposer = 780;
    public static final int ObjectOnRollerComposer = 3207;
    public static final int PollStartComposer = 3785;
    public static final int GuildRefreshMembersListComposer = 2445;
    public static final int UserPerksComposer = 2586;
    public static final int UserCitizinShipComposer = 1203;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int PublicRoomsComposer = UnsupportedOutgoing.PublicRoomsComposer;

    public static final int MarketplaceOffersComposer = 680;
    public static final int ModToolComposer = 2696;
    public static final int UserBadgesComposer = 1087;
    public static final int GuildManageComposer = 3965;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int RemoveFriendComposer = UnsupportedOutgoing.RemoveFriendComposer;

    public static final int InitDiffieHandshakeComposer = 1347;
    public static final int CompleteDiffieHandshakeComposer = 3885;
    public static final int UserDataComposer = 2725;
    public static final int UserSearchResultComposer = 973;
    public static final int ModToolUserRoomVisitsComposer = 1752;
    public static final int RoomUserRespectComposer = 2815;
    public static final int RoomChatSettingsComposer = 1191;
    public static final int RemoveUserItemComposer = 159;
    public static final int RoomUserRemoveComposer = 2661;
    public static final int RoomHeightMapComposer = 1301;
    public static final int RoomPetHorseFigureComposer = 1924;
    public static final int PetErrorComposer = 2913;
    public static final int TradeUpdateComposer = 2024;
    public static final int PrivateRoomsComposer = 52;
    public static final int RoomModelComposer = 2031;
    public static final int RoomScoreComposer = 482;
    public static final int DoorbellAddUserComposer = 2309;
    public static final int SecureLoginOKComposer = 2491;
    public static final int AvailabilityStatusMessageComposer = 2033;
    public static final int GuildMemberUpdateComposer = 265;
    public static final int RoomFloorItemsComposer = 1778;
    public static final int InventoryItemsComposer = 994;
    public static final int RoomUserTalkComposer = 1446;
    public static final int TradeStartComposer = 2505;
    public static final int InventoryItemUpdateComposer = 104;
    public static final int ModToolIssuePickFailedComposer = 3150;

    /**
     * @deprecated 3150 is the header the client reads as "these tickets could not be picked", not as
     *     a serialized issue. {@link polaris.messages.outgoing.modtool.ModToolIssuePickFailedComposer}
     *     writes the shape the client parses. Kept for plugins that reference it.
     */
    @Deprecated
    public static final int ModToolIssueUpdateComposer = ModToolIssuePickFailedComposer;

    public static final int MeMenuSettingsComposer = 513;
    public static final int ModToolRoomInfoComposer = 1333;
    public static final int GuildListComposer = 420;
    public static final int RecyclerLogicComposer = 3164;
    public static final int UserHomeRoomComposer = 2875;
    public static final int RoomUserDanceComposer = 2233;
    public static final int RoomSettingsUpdatedComposer = 3297;
    public static final int AlertPurchaseFailedComposer = 1404;
    public static final int RoomDataComposer = 687;
    public static final int TagsComposer = 2012;
    public static final int InventoryRefreshComposer = 3151; // PRODUCTION-201611291003-338511768
    public static final int RemovePetComposer = 3253; // PRODUCTION-201611291003-338511768
    public static final int RemoveWallItemComposer = 3208; // PRODUCTION-201611291003-338511768
    public static final int TradeCompleteComposer = 2369; // PRODUCTION-201611291003-338511768
    public static final int NewsWidgetsComposer = 286; // PRODUCTION-201611291003-338511768
    public static final int WiredEffectDataComposer = 1434; // PRODUCTION-201611291003-338511768
    public static final int BubbleAlertComposer = 1992; // PRODUCTION-201611291003-338511768
    public static final int ReloadRecyclerComposer = 3433; // PRODUCTION-201611291003-338511768
    public static final int MoodLightDataComposer = 2710; // PRODUCTION-201611291003-338511768
    public static final int WiredRewardAlertComposer = 178; // PRODUCTION-201611291003-338511768
    public static final int CatalogPageComposer = 804; // PRODUCTION-201611291003-338511768
    public static final int CatalogModeComposer = 3828; // PRODUCTION-201611291003-338511768
    public static final int ChangeNameUpdateComposer = 118; // PRODUCTION-201611291003-338511768
    public static final int AddFloorItemComposer = 1534; // PRODUCTION-201611291003-338511768
    public static final int EnableNotificationsComposer = 3284; // PRODUCTION-201611291003-338511768
    public static final int HallOfFameComposer = 3005; // PRODUCTION-201611291003-338511768
    public static final int WiredSavedComposer = 1155; // PRODUCTION-201611291003-338511768
    public static final int WiredMonitorDataComposer = 5101; // CUSTOM
    public static final int WiredRoomStatsComposer = 1891; // AIR (wired menu monitor room stats)
    public static final int WiredErrorLogsComposer = 15; // AIR (wired menu monitor error logs)
    public static final int WiredRoomSettingsDataComposer = 5102; // CUSTOM
    public static final int WiredUserVariablesDataComposer = 5103; // CUSTOM
    public static final int WiredArrayInspectionDataComposer = 5111; // CUSTOM
    // AIR 13 wired leftovers. 420 (WiredClickUserResponse) and 2901 (WiredUserVariablesPage) are
    // already GuildListComposer / PetInformationComposer, so those two use the custom range.
    public static final int WiredEnvironmentComposer = 347;
    public static final int WiredClickSettingsComposer = 2288;
    public static final int WiredRoomLogPageComposer = 918;
    public static final int WiredAllVariablesHashComposer = 1646;
    public static final int WiredAllVariablesDiffComposer = 2498;
    // Official WiredObjectInspectionData reply, header of our AIR build.
    public static final int WiredVariablesForObjectComposer = 238;
    public static final int WiredClickUserResponseComposer = 9460; // CUSTOM
    public static final int WiredVariableHoldersPageComposer = 9461; // CUSTOM
    public static final int WiredUserPermanentVariablesListComposer = 2933;
    public static final int WiredPermanentVariableResultComposer = 2425;
    public static final int WiredVariableHoldersComposer = 9462; // CUSTOM
    public static final int WiredWebApiKeyResultComposer = 59;
    // Wired variable fx: the room tells each player what to draw over avatars and furni.
    public static final int WiredVariableFxConfigsComposer = 9473; // CUSTOM
    public static final int WiredVariableFxConfigsRemovedComposer = 9474; // CUSTOM
    public static final int WiredVariableFxStatusComposer = 9475; // CUSTOM
    public static final int WiredVariableFxStatusRemovedComposer = 9476; // CUSTOM
    public static final int WiredLeaderboardSnapshotComposer = 1494; // AIR (variable leaderboard)
    public static final int WiredLeaderboardChunkComposer = 3979; // AIR (variable leaderboard)
    public static final int WiredLinkOpenComposer = 9493; // CUSTOM (WIRED Link; AIR 1715 is BaseJumpUnloadGameComposer)
    public static final int WiredLinkConfigurationComposer = 3405; // AIR (WIRED Link)
    public static final int WiredLinkOperationResultComposer = 3961; // AIR (WIRED Link)
    public static final int WiredLinkConnectionsComposer = 3962; // AIR (WIRED Link)
    public static final int WiredLinkNetworkInvalidatedComposer = 999; // AIR (WIRED Link)
    public static final int WiredUIOpenConfigurationComposer = 2991; // AIR (Wired UI)
    public static final int WiredUIConfigurationComposer = 9486; // CUSTOM (Wired UI; AIR 56 is taken here)
    public static final int WiredUIUpdateResultComposer = 3596; // AIR (Wired UI)
    public static final int WiredUIShowComposer = 1271; // AIR (Wired UI)
    public static final int WiredUICloseComposer = 1873; // AIR (Wired UI)
    public static final int WiredUIInputResultComposer = 3271; // AIR (Wired UI)
    public static final int WiredSamplePlayComposer = 2303; // AIR (wf_act_play_trax_sound)
    public static final int CinematicOperationsComposer = 848; // AIR (wired cinematic camera operations)
    public static final int WiredGroupsComposer = 9488; // CUSTOM (AIR 973 is the messenger search here)
    public static final int WiredFurniContextMenuComposer = 3571; // AIR (wired context menu of a furni)
    public static final int GroupListResultComposer =
            9501; // CUSTOM (groups overview list; AIR 3388 is the catalog search)
    public static final int GroupInvitationActionResultComposer = 2354; // AIR (group invitation action result)
    public static final int GroupInvitationChangedComposer = 1022; // AIR (group invitation added / removed)
    public static final int GroupInvitationCountComposer = 1937; // AIR (pending group invitations)
    public static final int GroupInvitationSettingsComposer = 3946; // AIR (group invitation setting)
    public static final int GroupInvitationSentComposer = 2326; // AIR (invite friend / room user result)
    public static final int WiredLabelsComposer = 2237; // AIR (furniture labels and regions)
    public static final int WiredLabelsUpdateComposer = 796; // AIR (furniture labels and regions update)
    public static final int RecolorFurniUpdateComposer = 181; // AIR (recolourable furni colour update)
    public static final int ConfInvisStateComposer = 5104; // CUSTOM
    public static final int TranslationLanguagesComposer = 5106; // CUSTOM
    public static final int TranslationResultComposer = 5107; // CUSTOM
    public static final int AreaHideComposer = 6001; // CUSTOM
    public static final int RoomPaintComposer = 2454; // PRODUCTION-201611291003-338511768
    public static final int MarketplaceConfigComposer = 1823; // PRODUCTION-201611291003-338511768
    public static final int AddBotComposer = 1352; // PRODUCTION-201611291003-338511768
    public static final int FriendRequestErrorComposer = 892; // PRODUCTION-201611291003-338511768
    public static final int GuildMembersComposer = 1200; // PRODUCTION-201611291003-338511768
    public static final int RoomOpenComposer = 758; // PRODUCTION-201611291003-338511768
    public static final int ModToolRoomChatlogComposer = 3434; // PRODUCTION-201611291003-338511768
    public static final int DiscountComposer = 2347; // PRODUCTION-201611291003-338511768
    public static final int MarketplaceCancelSaleComposer = 3264; // PRODUCTION-201611291003-338511768
    public static final int RoomPetRespectComposer = 2788; // PRODUCTION-201611291003-338511768
    public static final int RoomSettingsComposer = 1498; // PRODUCTION-201611291003-338511768
    public static final int TalentTrackComposer = 3406; // PRODUCTION-201611291003-338511768
    public static final int CatalogPagesListComposer = 1032; // PRODUCTION-201611291003-338511768
    public static final int AlertLimitedSoldOutComposer = 377; // PRODUCTION-201611291003-338511768
    public static final int CatalogUpdatedComposer = 1866; // PRODUCTION-201611291003-338511768
    public static final int PurchaseOKComposer = 869; // PRODUCTION-201611291003-338511768
    public static final int WallItemUpdateComposer = 2009; // PRODUCTION-201611291003-338511768
    public static final int TradeAcceptedComposer = 2568; // PRODUCTION-201611291003-338511768
    public static final int AddWallItemComposer = 2187; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int RoomEntryInfoComposer = UnsupportedOutgoing.RoomEntryInfoComposer;

    public static final int HotelViewDataComposer = 1745; // PRODUCTION-201611291003-338511768
    public static final int PresentItemOpenedComposer = 56; // PRODUCTION-201611291003-338511768
    public static final int RoomUserRemoveRightsComposer = 84; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int UserBCLimitsComposer = UnsupportedOutgoing.UserBCLimitsComposer;

    public static final int PetTrainingPanelComposer = 1164; // PRODUCTION-201611291003-338511768
    public static final int RoomPaneComposer = 749; // PRODUCTION-201611291003-338511768
    public static final int RedeemVoucherErrorComposer = 714; // PRODUCTION-201611291003-338511768
    public static final int RoomCreatedComposer = 1304; // PRODUCTION-201611291003-338511768
    public static final int GenericAlertComposer = 3801; // PRODUCTION-201611291003-338511768
    public static final int GroupPartsComposer = 2238; // PRODUCTION-201611291003-338511768
    public static final int ModToolIssueInfoComposer = 3609; // PRODUCTION-201611291003-338511768
    public static final int RoomUserWhisperComposer = 2704; // PRODUCTION-201611291003-338511768
    public static final int BotErrorComposer = 639; // PRODUCTION-201611291003-338511768
    public static final int FreezeLivesComposer = 2324; // PRODUCTION-201611291003-338511768
    public static final int LoadFriendRequestsComposer = 280; // PRODUCTION-201611291003-338511768
    public static final int MarketplaceSellItemComposer = 54; // PRODUCTION-201611291003-338511768
    public static final int ClubDataComposer = 2405; // PRODUCTION-201611291003-338511768
    public static final int ProfileFriendsComposer = 2016; // PRODUCTION-201611291003-338511768
    public static final int MarketplaceOwnItemsComposer = 3884; // PRODUCTION-201611291003-338511768
    public static final int RoomOwnerComposer = 339; // PRODUCTION-201611291003-338511768
    public static final int WiredConditionDataComposer = 1108; // PRODUCTION-201611291003-338511768
    public static final int ModToolUserInfoComposer = 2866; // PRODUCTION-201611291003-338511768
    public static final int ModToolUserRecordsComposer = 9482; // CUSTOM (records behind the user info counts)
    public static final int UserWardrobeComposer = 3315; // PRODUCTION-201611291003-338511768
    public static final int RoomPetExperienceComposer = 2156; // PRODUCTION-201611291003-338511768
    public static final int FriendChatMessageComposer = 1587; // PRODUCTION-201611291003-338511768
    public static final int PetInformationComposer = 2901; // PRODUCTION-201611291003-338511768
    public static final int RoomThicknessComposer = 3547; // PRODUCTION-201611291003-338511768
    public static final int AddPetComposer = 2101; // PRODUCTION-201611291003-338511768
    public static final int UpdateStackHeightComposer = 558; // PRODUCTION-201611291003-338511768
    public static final int RemoveBotComposer = 233; // PRODUCTION-201611291003-338511768
    public static final int RoomEnterErrorComposer = 899; // PRODUCTION-201611291003-338511768
    public static final int PollQuestionsComposer = 2997; // PRODUCTION-201611291003-338511768
    public static final int GenericErrorMessages = 1600; // PRODUCTION-201611291003-338511768
    public static final int RoomWallItemsComposer = 1369; // PRODUCTION-201611291003-338511768
    public static final int RoomUserEffectComposer = 1167; // PRODUCTION-201611291003-338511768
    public static final int PetBreedsComposer = 3331; // PRODUCTION-201611291003-338511768
    public static final int ModToolIssueChatlogComposer = 607; // PRODUCTION-201611291003-338511768
    public static final int RoomUserActionComposer = 1631; // PRODUCTION-201611291003-338511768
    public static final int BotSettingsComposer = 1618; // PRODUCTION-201611291003-338511768
    public static final int UserProfileComposer = 3898; // PRODUCTION-201611291003-338511768
    public static final int MinimailCountComposer = 2803; // PRODUCTION-201611291003-338511768
    public static final int UserAchievementScoreComposer = 1968; // PRODUCTION-201611291003-338511768
    public static final int PetLevelUpComposer = 859; // PRODUCTION-201611291003-338511768
    public static final int UserPointsComposer = 2275; // PRODUCTION-201611291003-338511768
    public static final int ReportRoomFormComposer = 1121; // PRODUCTION-201611291003-338511768
    public static final int ModToolIssueHandledComposer = 934; // PRODUCTION-201611291003-338511768
    public static final int FloodCounterComposer = 566; // PRODUCTION-201611291003-338511768
    public static final int UpdateFailedComposer = 156; // PRODUCTION-201611291003-338511768
    public static final int FloorPlanEditorDoorSettingsComposer = 1664; // PRODUCTION-201611291003-338511768
    public static final int FloorPlanEditorBlockedTilesComposer = 3990; // PRODUCTION-201611291003-338511768
    public static final int BuildersClubExpiredComposer = 1452; // PRODUCTION-201611291003-338511768
    // AIR 13 BuildersClubPlacementWarning: free on our outgoing table.
    public static final int BuildersClubPlacementWarningComposer = 2075;
    public static final int RoomSettingsSavedComposer = 948; // PRODUCTION-201611291003-338511768
    public static final int MessengerInitComposer = 1605; // PRODUCTION-201611291003-338511768
    public static final int UserClothesComposer = 1450; // PRODUCTION-201611291003-338511768
    public static final int UserEffectsListComposer = 340; // PRODUCTION-201611291003-338511768
    public static final int NewUserIdentityComposer = 3738; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorEventCategoriesComposer = 3244; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorCollapsedCategoriesComposer = 1543; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorLiftedRoomsComposer = 3104; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorSavedSearchesComposer = 3984; // PRODUCTION-201611291003-338511768
    public static final int PostItDataComposer = 2202; // PRODUCTION-201611291003-338511768
    public static final int ModToolReportReceivedAlertComposer = 3635; // PRODUCTION-201611291003-338511768
    public static final int ModToolIssueResponseAlertComposer = 3796; // PRODUCTION-201611291003-338511768
    public static final int AchievementListComposer = 305; // PRODUCTION-201611291003-338511768
    public static final int AchievementProgressComposer = 2107; // PRODUCTION-201611291003-338511768
    public static final int AchievementUnlockedComposer = 806; // PRODUCTION-201611291003-338511768
    public static final int ClubGiftsComposer = 619; // PRODUCTION-201611291003-338511768
    public static final int MachineIDComposer = 1488; // PRODUCTION-201611291003-338511768
    public static final int PongComposer = 10; // PRODUCTION-201611291003-338511768
    public static final int ModToolIssueHandlerDimensionsComposer = 1576; // PRODUCTION-201611291003-338511768

    // Uknown but work
    public static final int IsFirstLoginOfDayComposer = 793; // PRODUCTION-201611291003-338511768 //Quest Engine
    public static final int MysteryBoxKeysComposer = 2833; // PRODUCTION-201611291003-338511768 //Mysterbox
    public static final int IgnoredUsersComposer = 126; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorMetaDataComposer = 3052; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorSearchResultsComposer = 2690; // PRODUCTION-201611291003-338511768
    public static final int MysticBoxStartOpenComposer = 3201; // PRODUCTION-201611291003-338511768
    public static final int MysticBoxCloseComposer = 596; // PRODUCTION-201611291003-338511768
    public static final int MysticBoxPrizeComposer = 3712; // PRODUCTION-201611291003-338511768
    public static final int RentableSpaceInfoComposer = 3559; // PRODUCTION-201611291003-338511768
    public static final int RentableSpaceRentOkComposer = 2046; // PRODUCTION-201611291003-338511768
    public static final int RentableSpaceRentFailedComposer = 1868; // PRODUCTION-201611291003-338511768

    /** @deprecated plugin ABI alias of {@link #RentableSpaceRentOkComposer}. */
    @Deprecated
    public static final int RentableSpaceUnknownComposer = RentableSpaceRentOkComposer;

    /** @deprecated plugin ABI alias of {@link #RentableSpaceRentFailedComposer}. */
    @Deprecated
    public static final int RentableSpaceUnknown2Composer = RentableSpaceRentFailedComposer;

    public static final int GuildConfirmRemoveMemberComposer = 1876; // PRODUCTION-201611291003-338511768

    public static final int HotelViewBadgeButtonConfigComposer = 2998; // PRODUCTION-201611291003-338511768
    public static final int EpicPopupComposer = 3945; // PRODUCTION-201611291003-338511768
    public static final int BaseJumpLoadGameURLComposer = 2624; // PRODUCTION-201611291003-338511768
    public static final int RoomUserTagsComposer = 1255; // PRODUCTION-201611291003-338511768
    public static final int RoomInviteErrorComposer = 462; // PRODUCTION-201611291003-338511768
    public static final int PostItStickyPoleOpenComposer = 2366; // PRODUCTION-201611291003-338511768
    public static final int NewYearResolutionProgressComposer = 3370; // PRODUCTION-201611291003-338511768
    public static final int ClubGiftReceivedComposer = 659; // PRODUCTION-201611291003-338511768
    public static final int ItemStateComposer = 2376; // PRODUCTION-201611291003-338511768
    public static final int ItemExtraDataComposer = 2547; // PRODUCTION-201611291003-338511768
    public static final int PostUpdateMessageComposer = 324; // PRODUCTION-201611291003-338511768
    // NotSure Needs Testing
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int QuestionInfoComposer = UnsupportedOutgoing.QuestionInfoComposer;

    public static final int EmailStatusComposer = 612; // PRODUCTION-201611291003-338511768
    public static final int ChangeEmailResultComposer = 1815; // PRODUCTION-201611291003-338511768
    public static final int AvatarEffectSelectedComposer = 3473;

    /**
     * @deprecated 3473 tells a client which effect is on. Use {@link
     *     polaris.messages.outgoing.inventory.AvatarEffectSelectedComposer}.
     */
    @Deprecated
    public static final int UnknownAvatarEditorComposer =
            AvatarEffectSelectedComposer; // PRODUCTION-201611291003-338511768

    public static final int GuildMembershipRequestedComposer = 1180; // PRODUCTION-201611291003-338511768

    public static final int GuildForumsUnreadMessagesCountComposer = 2379; // PRODUCTION-201611291003-338511768
    public static final int GuildForumThreadMessagesComposer = 1862; // PRODUCTION-201611291003-338511768
    public static final int GuildForumAddCommentComposer = 2049; // PRODUCTION-201611291003-338511768
    public static final int GuildForumDataComposer = 3011; // PRODUCTION-201611291003-338511768
    public static final int GuildForumCommentsComposer = 509; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int UnknownGuildForumComposer6 = UnsupportedOutgoing.UnknownGuildForumComposer6;

    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int UnknownGuildForumComposer7 = UnsupportedOutgoing.UnknownGuildForumComposer7;

    public static final int GuildForumThreadsComposer = 1073; // PRODUCTION-201611291003-338511768
    public static final int GuildForumListComposer = 3001; // PRODUCTION-201611291003-338511768
    public static final int ThreadUpdateMessageComposer = 2528;
    public static final int GuideSessionAttachedComposer = 1591; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionDetachedComposer = 138; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionStartedComposer = 3209; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionEndedComposer = 1456; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionErrorComposer = 673; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionMessageComposer = 841; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionRequesterRoomComposer = 1847; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionInvitedToGuideRoomComposer = 219; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionPartnerIsTypingComposer = 1016; // PRODUCTION-201611291003-338511768

    public static final int GuideToolsComposer = 1548; // PRODUCTION-201611291003-338511768
    public static final int GuardianNewReportReceivedComposer = 735; // PRODUCTION-201611291003-338511768
    public static final int GuardianVotingRequestedComposer = 143; // PRODUCTION-201611291003-338511768
    public static final int GuardianVotingVotesComposer = 1829; // PRODUCTION-201611291003-338511768
    public static final int GuardianVotingResultComposer = 3276; // PRODUCTION-201611291003-338511768
    public static final int GuardianVotingTimeEnded = 30; // PRODUCTION-201611291003-338511768

    public static final int RoomMutedComposer = 2533; // PRODUCTION-201611291003-338511768

    public static final int HideDoorbellComposer = 3783; // PRODUCTION-201611291003-338511768
    public static final int RoomQueueStatusMessage = 2208; // PRODUCTION-201611291003-338511768
    public static final int YouAreSpectatorComposer = 1033; // PRODUCTION-201611291003-338511768

    public static final int EffectsListRemoveComposer = 2228; // PRODUCTION-201611291003-338511768

    public static final int OldPublicRoomsComposer = 2726; // PRODUCTION-201611291003-338511768
    public static final int ItemStateComposer2 = 3431; // PRODUCTION-201611291003-338511768

    public static final int HotelWillCloseInMinutesComposer = 1050; // PRODUCTION-201611291003-338511768
    public static final int HotelWillCloseInMinutesAndBackInComposer = 1350; // PRODUCTION-201611291003-338511768
    public static final int HotelClosesAndWillOpenAtComposer = 2771; // PRODUCTION-201611291003-338511768
    public static final int HotelClosedAndOpensComposer = 3728; // PRODUCTION-201611291003-338511768
    public static final int UserBannedComposer = 1683; // PRODUCTION-201611291003-338511768
    public static final int StaffAlertWithLinkComposer = 2030; // PRODUCTION-201611291003-338511768
    public static final int ModerationCautionComposer = 1890; // PRODUCTION-201611291003-338511768

    public static final int RoomMessageNotificationComposer = 1634; // PRODUCTION-201611291003-338511768
    public static final int CantScratchPetNotOldEnoughComposer = 1130; // PRODUCTION-201611291003-338511768
    public static final int PetBoughtNotificationComposer = 1111; // PRODUCTION-201611291003-338511768
    public static final int MessagesForYouComposer = 2035; // PRODUCTION-201611291003-338511768
    public static final int AccountSafetyLockStatusChangeComposer = 1243; // PRODUCTION-201611291003-338511768
    public static final int RestoreClientComposer = 426; // PRODUCTION-201611291003-338511768
    public static final int PickMonthlyClubGiftNotificationComposer = 2188; // PRODUCTION-201611291003-338511768
    public static final int RemoveGuildFromRoomComposer = 3129; // PRODUCTION-201611291003-338511768
    public static final int RoomBannedUsersComposer = 1869; // PRODUCTION-201611291003-338511768
    public static final int OpenRoomCreationWindowComposer = 2064; // PRODUCTION-201611291003-338511768
    public static final int ItemsDataUpdateComposer = 1453; // PRODUCTION-201611291003-338511768
    public static final int WelcomeGiftStatusComposer = 2707; // PRODUCTION-201611291003-338511768
    public static final int SimplePollStartComposer = 2665; // PRODUCTION-201611291003-338511768
    public static final int RoomNoRightsComposer = 2392; // PRODUCTION-201611291003-338511768
    public static final int GuildEditFailComposer = 3988; // PRODUCTION-201611291003-338511768
    public static final int MiniMailNewComposer = 1911; // PRODUCTION-201611291003-338511768
    public static final int RoomFilterWordsComposer = 2937; // PRODUCTION-201611291003-338511768
    // Personal word filter (AIR 13 CustomFilterResult / ModifyCustomFilterResult)
    public static final int CustomWordFilterWordsComposer = 3883;
    public static final int CustomWordFilterModifyResultComposer = 3333;
    public static final int NewUserExperienceNotCompleteComposer = 3639;

    /**
     * @deprecated the name is a misreading: 3639 tells the client the new user experience is not
     *     finished. Use {@link
     *     polaris.messages.outgoing.hotelway.nux.NewUserExperienceNotCompleteComposer}.
     */
    @Deprecated
    public static final int VerifyMobileNumberComposer =
            NewUserExperienceNotCompleteComposer; // PRODUCTION-201611291003-338511768

    public static final int NewUserGiftComposer = 3575; // PRODUCTION-201611291003-338511768
    public static final int UpdateUserLookComposer = 2429; // PRODUCTION-201611291003-338511768
    public static final int RoomUserIgnoredComposer = 207; // PRODUCTION-201611291003-338511768
    public static final int PetBreedingFailedComposer = 1625; // PRODUCTION-201611291003-338511768
    public static final int RoomUserNameChangedComposer = 2182; // PRODUCTION-201611291003-338511768
    public static final int LoveLockFurniStartComposer = 3753; // PRODUCTION-201611291003-338511768
    public static final int LoveLockFurniFriendConfirmedComposer = 382; // PRODUCTION-201611291003-338511768
    public static final int LoveLockFurniFinishedComposer = 770; // PRODUCTION-201611291003-338511768
    public static final int PetPackageNameValidationComposer = 546; // PRODUCTION-201611291003-338511768
    public static final int GameCenterFeaturedPlayersComposer = 3097; // PRODUCTION-201611291003-338511768
    public static final int TargetedOfferNotFoundComposer = 1237; // PRODUCTION-201611291003-338511768
    public static final int TargetedOfferComposer = 119; // PRODUCTION-201611291003-338511768
    public static final int LeprechaunStarterBundleComposer = 2380; // PRODUCTION-201611291003-338511768
    public static final int VerifyMobilePhoneWindowComposer = 2890; // PRODUCTION-201611291003-338511768
    public static final int VerifyMobilePhoneCodeWindowComposer = 800; // PRODUCTION-201611291003-338511768
    public static final int VerifyMobilePhoneDoneComposer = 91; // PRODUCTION-201611291003-338511768
    public static final int RoomUserReceivedHandItemComposer = 354; // PRODUCTION-201611291003-338511768
    public static final int HanditemBlockStateComposer = 5105;
    public static final int MutedWhisperComposer = 826; // PRODUCTION-201611291003-338511768
    public static final int ElementPointerComposer = 1787; // PRODUCTION-201611291003-338511768
    public static final int BullyReportClosedComposer = 2674; // PRODUCTION-201611291003-338511768
    public static final int PromoteOwnRoomsListComposer = 2468; // PRODUCTION-201611291003-338511768
    public static final int NotEnoughPointsTypeComposer = 3914; // PRODUCTION-201611291003-338511768
    public static final int OfferRewardDeliveredComposer = 2125; // PRODUCTION-201611291003-338511768
    public static final int NewYearResolutionComposer = 66; // PRODUCTION-201611291003-338511768
    public static final int WelcomeGiftChangeEmailResultComposer = 2293; // PRODUCTION-201611291003-338511768
    public static final int FurniRentOrBuyoutOfferComposer = 35; // PRODUCTION-201611291003-338511768
    public static final int VipTutorialsStartComposer = 2278; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorCategoryUserCountComposer = 1455; // PRODUCTION-201611291003-338511768
    public static final int CameraRoomThumbnailSavedComposer = 3595; // PRODUCTION-201611291003-338511768
    public static final int RoomEditSettingsErrorComposer = 1555; // PRODUCTION-201611291003-338511768
    // AIR raid protection (navigator/raidprotection), official ids free in both repos.
    public static final int RaidProtectionCapabilityComposer = 2671;
    public static final int RaidProtectionSettingsComposer = 3877;
    public static final int RaidProtectionSaveResultComposer = 958;
    public static final int GuildAcceptMemberErrorComposer = 818; // PRODUCTION-201611291003-338511768
    public static final int PollErrorComposer = 662; // PRODUCTION-201611291003-338511768
    public static final int AchievementsConfigurationComposer = 1689; // PRODUCTION-201611291003-338511768
    public static final int PetBreedingResultComposer = 634; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int RoomUserQuestionAnsweredComposer = UnsupportedOutgoing.RoomUserQuestionAnsweredComposer;

    public static final int PetBreedingStartComposer = 1746; // PRODUCTION-201611291003-338511768
    public static final int CustomNotificationComposer = 909; // PRODUCTION-201611291003-338511768
    public static final int UpdateStackHeightTileHeightComposer = 2816; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int HotelViewCustomTimerComposer = UnsupportedOutgoing.HotelViewCustomTimerComposer;

    public static final int MarketplaceItemPostedComposer = 1359; // PRODUCTION-201611291003-338511768
    public static final int QuizDataComposer = 2927; // PRODUCTION-201611291003-338511768
    public static final int GuildFavoriteRoomUserUpdateComposer = 3403; // PRODUCTION-201611291003-338511768
    public static final int RoomAdErrorComposer = 1759; // PRODUCTION-201611291003-338511768
    public static final int NewNavigatorSettingsComposer = 518; // PRODUCTION-201611291003-338511768
    public static final int CameraPublishWaitMessageComposer = 2057; // PRODUCTION-201611291003-338511768
    public static final int RoomInviteComposer = 3870; // PRODUCTION-201611291003-338511768
    public static final int BullyReportRequestComposer = 3463; // PRODUCTION-201611291003-338511768
    public static final int CallForHelpPendingCallsDeletedComposer = 77; // PRODUCTION-201611291003-338511768
    public static final int HelperRequestDisabledComposer = 1651; // PRODUCTION-201611291003-338511768
    public static final int RoomUnitIdleComposer = 1797; // PRODUCTION-201611291003-338511768
    public static final int QuestCompletedComposer = 949; // PRODUCTION-201611291003-338511768
    public static final int FurnitureAliasesComposer = 1723; // PRODUCTION-201611291003-338511768
    public static final int ForwardToRoomComposer = 160; // PRODUCTION-201611291003-338511768
    public static final int EffectsListEffectEnableComposer = 1959; // PRODUCTION-201611291003-338511768
    public static final int CompetitionEntrySubmitResultComposer = 1177; // PRODUCTION-201611291003-338511768
    public static final int ClubExtendOfferComposer = 3964; // PRODUCTION-201611291003-338511768
    public static final int HotelViewConcurrentUsersComposer = 2737; // PRODUCTION-201611291003-338511768
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int InventoryAddEffectComposer = UnsupportedOutgoing.InventoryAddEffectComposer;

    public static final int TalentLevelUpdateComposer = 638; // PRODUCTION-201611291003-338511768
    public static final int BullyReportedMessageComposer = 3285; // PRODUCTION-201611291003-338511768
    public static final int SeasonalQuestsComposer = 1122; // PRODUCTION-201611291003-338511768

    /** @deprecated plugin ABI alias of {@link #SeasonalQuestsComposer}. */
    @Deprecated
    public static final int UnknownQuestComposer3 = SeasonalQuestsComposer;

    public static final int FriendToolbarNotificationComposer = 3082; // PRODUCTION-201611291003-338511768
    public static final int SimpleAlertComposer = 5100; // PRODUCTION-201611291003-338511768
    public static final int AcceptFriendResultComposer = 896; // PRODUCTION-201611291003-338511768
    public static final int CameraPriceComposer = 3878; // PRODUCTION-201611291003-338511768
    public static final int PetBreedingCompleted = 2527;
    public static final int NestBreedingSuccessComposer = 1901; // PRODUCTION-201611291003-338511768
    public static final int RoomUserUnbannedComposer = 3429; // PRODUCTION-201611291003-338511768
    public static final int HotelViewCommunityGoalComposer = 2525; // PRODUCTION-201611291003-338511768
    public static final int UserClassificationComposer = 966; // PRODUCTION-201611291003-338511768
    public static final int CanCreateEventComposer = 2599; // PRODUCTION-201611291003-338511768
    public static final int GroupDetailsChangedComposer = 1459; // PRODUCTION-201611291003-338511768
    public static final int YoutubeDisplayListComposer = 1112; // PRODUCTION-201611291003-338511768
    public static final int YoutubeMessageComposer2 = 1411; // PRODUCTION-201611291003-338511768
    public static final int YoutubeMessageComposer3 = 1554; // PRODUCTION-201611291003-338511768
    public static final int ShowEnforceRoomCategoryDialogComposer = 3896; // PRODUCTION-201611291003-338511768
    public static final int QuestsComposer = 3625; // PRODUCTION-201611291003-338511768
    public static final int GiftReceiverNotFoundComposer = 1517; // PRODUCTION-201611291003-338511768
    public static final int ConvertedRoomIdComposer = 1331; // PRODUCTION-201611291003-338511768
    public static final int FavoriteRoomChangedComposer = 2524; // PRODUCTION-201611291003-338511768
    public static final int AlertPurchaseUnavailableComposer = 3770; // PRODUCTION-201611291003-338511768
    public static final int PetBreedingStartFailedComposer = 2621; // PRODUCTION-201611291003-338511768
    public static final int DailyQuestComposer = 1878; // PRODUCTION-201611291003-338511768
    public static final int HotelViewHideCommunityVoteButtonComposer = 1435; // PRODUCTION-201611291003-338511768
    public static final int CatalogSearchResultComposer = 3388; // PRODUCTION-201611291003-338511768
    public static final int FriendFindingRoomComposer = 1210; // PRODUCTION-201611291003-338511768
    public static final int QuestComposer = 230; // PRODUCTION-201611291003-338511768
    public static final int CfhSanctionComposer = 2782; // PRODUCTION-201611291003-338511768
    public static final int RoomEventMessageComposer = 1840;

    public static final int JukeBoxMySongsComposer = 2602; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxNowPlayingMessageComposer = 469; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxPlaylistFullComposer = 105; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxPlayListUpdatedComposer = 1748; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxPlayListAddSongComposer = 1140; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxPlayListComposer = 34; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxTrackDataComposer = 3365; // PRODUCTION-201611291003-338511768
    public static final int JukeBoxTrackCodeComposer = 1381; // PRODUCTION-201611291003-338511768

    public static final int CraftableProductsComposer = 1000; // PRODUCTION-201611291003-338511768
    public static final int CraftingRecipeComposer = 2774; // PRODUCTION-201611291003-338511768
    public static final int CraftingResultComposer = 618; // PRODUCTION-201611291003-338511768
    public static final int CraftingComposerFour = 2124; // PRODUCTION-201611291003-338511768

    public static final int MonsterplantBreedingResultComposer = 1553;

    /**
     * @deprecated 1553 is the result of breeding two monsterplants. Use {@link
     *     polaris.messages.outgoing.rooms.pets.breeding.MonsterplantBreedingResultComposer}.
     */
    @Deprecated
    public static final int UnknownComposer_100 =
            MonsterplantBreedingResultComposer; // PRODUCTION-201611291003-338511768 //PetBReedingResult

    public static final int ConnectionErrorComposer = 1004; // PRODUCTION-201611291003-338511768
    public static final int BotForceOpenContextMenuComposer = 296; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1111 = 1551; // PRODUCTION-201611291003-338511768
    public static final int Game2WeeklyLeaderboardComposer = 2196; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1165 = 904; // PRODUCTION-201611291003-338511768
    public static final int EffectsListAddComposer = 2867; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1188 = 1437; // PRODUCTION-201611291003-338511768
    public static final int SubmitCompetitionRoomComposer = 3841; // PRODUCTION-201611291003-338511768
    public static final int GameAchievementsListComposer = 2265; // PRODUCTION-201611291003-338511768
    public static final int OtherTradingDisabledComposer = 1254; // PRODUCTION-201611291003-338511768
    public static final int BaseJumpUnloadGameComposer = 1715; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_137 = 2897; // PRODUCTION-201611291003-338511768
    public static final int GameCenterAccountInfoComposer = 2893; // PRODUCTION-201611291003-338511768
    public static final int Game2WeeklySmallLeaderboardComposer = 2270; // PRODUCTION-201611291003-338511768
    public static final int BaseJumpLoadGameComposer = 3654; // PRODUCTION-201611291003-338511768
    public static final int CommunityGoalEarnedPrizesComposer = 3319; // PRODUCTION-201611291003-338511768
    /** @deprecated kept for the plugin ABI; use {@link #CommunityGoalEarnedPrizesComposer}. */
    @Deprecated
    public static final int UnknowComposer_1427 = CommunityGoalEarnedPrizesComposer;

    public static final int AdventCalendarDataComposer = 2531; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_152 = 3954; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1577 = 2641; // PRODUCTION-201611291003-338511768
    public static final int NewYearResolutionCompletedComposer = 740; // PRODUCTION-201611291003-338511768
    // The game hub's directory status; the name is kept because plugins compile against it.
    public static final int UnknownComposer_1741 = 2246; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1744 = 2873; // PRODUCTION-201611291003-338511768
    public static final int AdventCalendarProductComposer = 2551; // PRODUCTION-201611291003-338511768
    public static final int ModToolSanctionInfoComposer = 2221; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_1965 = 3292; // PRODUCTION-201611291003-338511768
    public static final int GuideSessionPartnerIsPlayingComposer = 448; // PRODUCTION-201611291003-338511768
    public static final int BaseJumpLeaveQueueComposer = 1477; // PRODUCTION-201611291003-338511768
    public static final int UnknowComposer_1390 = 3512; // PRODUCTION-201611291003-338511768
    public static final int WeeklyCompetitiveFriendsLeaderboardComposer = 3560; // PRODUCTION-201611291003-338511768
    public static final int GameCenterGameListComposer = 222; // PRODUCTION-201611291003-338511768
    public static final int RoomUsersGuildBadgesComposer = 2402; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_2563 = 1774; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_2601 = 1663; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_2621 = 1927; // PRODUCTION-201611291003-338511768
    public static final int UnknownComposer_2698 = 563; // PRODUCTION-201611291003-338511768
    //    2699;
    //    2748;
    //    2773;
    //    2964;
    //    3020;
    //    3024;
    //    3046;
    //    3124;
    //    3179;
    //    3189;
    //    328;
    //    3291;
    //    3334;
    public static final int HotelWayQuizComposer = 3379;
    //    3391;
    //    3427;
    //    347;
    //    3509;
    //    3519;
    //    3581;
    //    3684;
    public static final int YouTradingDisabledComposer = 3058; // PRODUCTION-201611291003-338511768
    //    3707;
    //    3745;
    //    3759;
    //    3782;
    public static final int RoomFloorThicknessUpdatedComposer = 3786;
    //    3822;
    public static final int CameraPurchaseSuccesfullComposer = 2783; // PRODUCTION-201611291003-338511768
    public static final int CameraCompetitionStatusComposer = 133; // PRODUCTION-201611291003-338511768
    //    3986;
    //    467;
    //    549;
    public static final int CameraURLComposer = 3696; // PRODUCTION-201611291003-338511768
    //    608;
    //    624;
    //    675;
    public static final int HotelViewCatalogPageExpiringComposer = 690;
    //    749;
    //    812;
    //    843;
    //    947;
    //    982;

    public static final int SimplePollAnswerComposer = 2589;

    public static final int PingComposer = 3928;
    public static final int TradingWaitingConfirmComposer = 2720;
    public static final int BaseJumpJoinQueueComposer = 2260;
    public static final int ClubCenterDataComposer = 3277;

    public static final int SimplePollAnswersComposer = 1066;
    public static final int FurniturePostItPlacedComposer = 1501;
    public static final int InterstitialComposer = 1808;
    public static final int WiredOpenComposer = 1830;
    public static final int SeasonalCalendarDailyOfferComposer = 1889;
    public static final int NuxAlertComposer = 2023;
    public static int InClientLinkComposer = NuxAlertComposer;
    public static final int HotelViewExpiringCatalogPageCommposer = 2515;
    public static final int QuizResultsComposer = 2772;
    public static final int PetLevelUpdatedComposer = 2824;
    public static final int QuestExpiredComposer = 3027;
    public static final int TradingNotOpenComposer = 3128;
    public static final int InstantMessageErrorComposer = 3359;
    public static final int PetSupplementedNotificationComposer = 3441;

    /**
     * @deprecated kept for the plugin ABI; use {@link #PetSupplementedNotificationComposer}.
     */
    @Deprecated
    public static final int UnknownComposer8 = PetSupplementedNotificationComposer;

    public static final int RoomEventCancelComposer = 3479;
    public static final int CompetitionVotingInfoComposer = 3506;
    public static final int IdentityAccountsComposer = 3523;
    public static final int ErrorLoginComposer = 4000;
    public static final int HotelViewNextLTDAvailableComposer = 44;
    public static final int HotelViewSecondsUntilComposer = 3926;
    public static final int BotSkillListUpdateComposer = 69;
    public static final int ExtendedProfileChangedComposer = 876;

    /**
     * @deprecated the name is a misreading: 876 tells a client that the profile of this user changed.
     *     Use {@link polaris.messages.outgoing.users.ExtendedProfileChangedComposer}.
     */
    @Deprecated
    public static final int UnknownGuildComposer3 = ExtendedProfileChangedComposer;

    public static final int GameCenterGameComposer = 3805;

    public static final int SnowStormGameStartedComposer = 5000;
    public static final int SnowStormQuePositionComposer = 5001;
    public static final int SnowStormStartBlockTickerComposer = 5002;
    public static final int SnowStormStartLobbyCounterComposer = 5003;
    public static final int SnowStormUnusedAlertGenericComposer = 5004;
    public static final int SnowStormLongDataComposer = 5005;
    public static final int SnowStormGameEndedComposer = 5006;
    public static final int SnowStormLobbyTeamsComposer = 5007;
    public static final int SnowStormQuePlayerAddedComposer = 5008;
    public static final int SnowStormPlayAgainComposer = 5009;
    public static final int SnowStormGamesLeftComposer = 5010;
    public static final int SnowStormQuePlayerRemovedComposer = 5011;
    public static final int SnowStormGamesInformationComposer = 5012;
    public static final int SnowStormLongData2Composer = 5013;
    public static final int UNUSED_SNOWSTORM_5014 = 5014;
    public static final int SnowStormGameStatusComposer = 5015;
    public static final int SnowStormFullGameStatusComposer = 5016;
    public static final int SnowStormOnStageStartComposer = 5017;
    public static final int SnowStormIntializeGameArenaViewComposer = 5018;
    public static final int SnowStormRejoinPreviousRoomComposer = 5019;
    public static final int UNKNOWN_SNOWSTORM_5020 = 5020;
    public static final int SnowStormLevelDataComposer = 5021;
    public static final int SnowStormOnGameEndingComposer = 5022;
    public static final int SnowStormUserChatMessageComposer = 5023;
    public static final int SnowStormOnStageRunningComposer = 5024;
    public static final int SnowStormOnStageEndingComposer = 5025;
    public static final int SnowStormIntializedPlayersComposer = 5026;
    public static final int SnowStormOnPlayerExitedArenaComposer = 5027;
    public static final int SnowStormGenericErrorComposer = 5028;
    public static final int SnowStormUserRematchedComposer = 5029;

    // AIR 13 game hub: all-time / group leaderboards, game notifications and
    // the "get more games" token offers.
    public static final int Game2FriendsLeaderboardComposer = 47;
    public static final int Game2TotalLeaderboardComposer = 2594;
    public static final int Game2TotalGroupLeaderboardComposer = 1769;
    public static final int Game2WeeklyGroupLeaderboardComposer = 2956;
    public static final int Game2GameNotFoundComposer = 444;
    public static final int Game2GameCancelledComposer = 3493;
    public static final int Game2UserBlockedComposer = 3508;
    public static final int Game2InArenaQueueComposer = 872;
    public static final int SnowWarGameTokensComposer = 3419;

    // Furni Editor
    public static final int FurniEditorSearchComposer = 10040;
    public static final int FurniEditorDetailComposer = 10041;
    public static final int FurniEditorInteractionsComposer = 10043;
    public static final int FurniEditorResultComposer = 10044;
    public static final int FurnitureDataReloadComposer = 10047; // CUSTOM
    public static final int FurniEditorImportTextResultComposer = 10049; // CUSTOM

    // Catalog Admin
    public static final int CatalogAdminResultComposer = 10059;
    public static final int CatalogAdminOfferDetailsComposer = 10062;
    public static final int CatalogAdminPageDetailsComposer = 10063;
    public static final int CatalogStudioSessionComposer = 10067;
    public static final int WiredSetupExportComposer = 10096; // CUSTOM wired setup share code
    public static final int WiredSetupImportResultComposer = 10097; // CUSTOM wired setup import report
    public static final int WiredMenuErrorComposer = 289; // AIR (wired menu: an action was refused)
    public static final int CitizenshipVipOfferPromoEnabledComposer = 2764; // AIR (free club from citizenship)
    public static final int CatalogStudioHistoryComposer = 10071;
    public static final int CatalogStudioUndoComposer = 10072;
    public static final int CatalogStudioValidationComposer = 10073;
    public static final int CatalogStudioDocumentResultComposer = 10078;
    public static final int CatalogProductMetadataComposer = 10081;
    public static final int CatalogRuntimeConfigurationComposer = 10082;

    // Custom Prefixes
    public static final int UserPrefixesComposer = 7001;
    public static final int PrefixReceivedComposer = 7002;
    public static final int ActivePrefixUpdatedComposer = 7003;
    public static final int UserNickIconsComposer = 7004;
    public static final int CustomPrefixPurchaseFailedComposer = 7005;
    public static final int AvailableCommandsComposer = 4050;

    // YouTube Room Broadcast
    public static final int YouTubeRoomBroadcastComposer = 8001;
    public static final int YouTubeRoomWatchersComposer = 8002;
    public static final int YouTubeRoomSettingsComposer = 8003;

    // Housekeeping (in-client admin panel) — IDs 9200..9299 reserved
    public static final int HousekeepingUserDetailComposer = 9200;
    public static final int HousekeepingActionResultComposer = 9201;
    public static final int HousekeepingRoomDetailComposer = 9202;
    public static final int HousekeepingRoomListComposer = 9203;
    public static final int HousekeepingDashboardComposer = 9204;
    public static final int HousekeepingActionLogComposer = 9205;
    public static final int HousekeepingListComposer = 9206;
    public static final int HousekeepingMaintenanceStatusComposer = 9207;

    // Custom features — IDs 9400+ reserved
    public static final int RareValuesComposer = 9400;
    public static final int HotLooksComposer = 9360; // AIR 13 avatar editor hot looks tab
    public static final int BuildHeightAvailableComposer = 9350; // Build height widget availability
    public static final int WheelDataComposer = 9401;
    public static final int WheelResultComposer = 9402;
    public static final int WheelRecentWinsComposer = 9403;
    public static final int WheelAdminPrizesComposer = 9404;
    public static final int SoundboardSettingsComposer = 9405;
    public static final int SoundboardPlayComposer = 9406;
    public static final int EarningsCenterComposer = 9407;
    public static final int EarningsClaimResultComposer = 9408;
    public static final int HotelViewLandingComposer = 9409;
    public static final int RoomUseHabbiconComposer = 9410;
    public static final int TraxEditorSongsComposer = 9430;
    public static final int TraxEditorErrorComposer = 9431;
    public static final int SoundboardPlayDeniedComposer = 9440;
    public static final int SoundboardCatalogComposer = 9441;
    public static final int SoundboardCatalogResultComposer = 9442;
    public static final int HotelSettingsComposer = 9477;
    public static final int MentionReceivedComposer = 4801;
    public static final int MentionsListComposer = 4802;
    public static final int MentionsPageComposer = 4803;
    public static final int MessengerConversationsComposer = 4900;
    public static final int MessengerHistoryComposer = 4901;
    public static final int MessengerMessageAckComposer = 4902;
    public static final int MessengerMessageFailedComposer = 4903;
    public static final int MessengerMessageComposer = 4904;
    public static final int MessengerReadCursorComposer = 4905;
    public static final int ConsoleReadReceiptComposer = 4086;
    public static final int FriendIsTypingComposer = 4088;
    // Quest engine (AIR 13 daily tasks and reward track; 9450-9452 replace the colliding official 2392/596/2142)
    public static final int ActiveDailyTasksComposer = 2900;
    public static final int DailyTasksAddedComposer = 670;
    public static final int DailyTaskUpdatedComposer = 9450;
    public static final int RewardTracksComposer = 2327;
    public static final int RewardTrackClaimResultComposer = 9451;
    public static final int RewardTrackProgressComposer = 9452;
    public static final int RewardTrackPremiumPurchaseResultComposer = 2248;
    // Reward track staff editor (Octane, 10100-10199).
    public static final int RewardTrackAdminDataComposer = 10100;
    public static final int RewardTrackAdminResultComposer = 10105;
    public static final int RewardTrackFurniSearchResultComposer = 10107;
    public static final int RewardTrackTextsComposer = 10109;
    public static final int UserHabbiconsComposer = 9465; // Octane USER_HABBICONS
    public static final int UserHabbiconStatusChangedComposer = 9466; // Octane USER_HABBICON_STATUS_CHANGED
    public static final int HabbiconShopDataComposer = 9467; // Octane HABBICON_SHOP_DATA
    public static final int HabbiconInfoComposer = 9463;
    // AIR 13 official rooms view, room flags and batched removals (official ids, free in both repos)
    public static final int OfficialRoomsComposer = 438;
    public static final int ConfigurationItemStatesComposer = 1508;
    public static final int ObjectRemoveMultipleComposer = 1451;
    public static final int SpecialSystemChatComposer = 1971;
    public static final int SpecialRoomEventComposer = 2163;
    public static final int ItemRemoveMultipleComposer = 2204;
    public static final int FurniListRemoveMultipleComposer = 2813;
    public static final int YouAreNotSpectatorComposer = 3242;
    public static final int ObjectRemoveConfirmComposer = 3488;
    public static final int ItemsStateUpdateComposer = 3697;
    // AIR 13 marketplace batch results, LTD raffle, purchasable chat styles and the
    // my-reports list (official ids, free in both repos)
    public static final int MarketplaceCancelAllOffersComposer = 1949;
    public static final int MarketplaceClearOwnHistoryComposer = 175;
    // AIR's Collectibles marketplace (nft_* furni for emeralds): the official ids, free here.
    public static final int NftMarketplaceBuyResultComposer = 1583;
    public static final int NftMarketplaceItemStatsComposer = 2492;
    public static final int NftMarketplaceMakeOfferResultComposer = 3524;
    public static final int LtdRaffleEnteredComposer = 933;
    public static final int LtdRaffleResultComposer = 2316;
    public static final int PurchasableChatStylesComposer = 946;
    public static final int ChatStyleNotificationComposer = 2580;
    public static final int MyReportsStatusComposer = 2981;
    // AIR 13 session block list (official ids 2649 / 366, free in both repos)
    public static final int BlockListComposer = 2649;
    public static final int BlockResultComposer = 366;
    // AIR 13 PetRespectFailed (official 2703 is taken by RemoveFloorItemComposer),
    // BanInfo (official 2524 is taken by FavoriteRoomChangedComposer) and Discord preferences
    // (official 1600 is taken by GenericErrorMessages): 9470-9472 of the custom range.
    public static final int PetRespectFailedComposer = 9470;
    public static final int BanInfoComposer = 9471;
    public static final int DiscordPreferencesComposer = 9472;
    // AIR 13 IncomeRewardNotification: the official id is free on our outgoing table.
    public static final int IncomeRewardNotificationComposer = 1753;
    // AIR 13 treasure hunt. TreasureHuntFirstWinner's official id 1631 is taken by
    // RoomUserActionComposer, so it uses 9485 of the custom range; the other two are official.
    public static final int TreasureHuntFirstWinnerComposer = 9485;
    public static final int TreasureHuntFailComposer = 2383;
    public static final int TreasureHuntUpdateComposer = 3368;
    // AIR 13 self donation tool result: the official id is free on our outgoing table.
    public static final int SelfDonationResultComposer = 2920;
    // AIR 15 collectibles (docs/collectibles.md). Official ids where free; the collections list (3560),
    // mint result (954), stamp balance (1155), relic list (340) and emerald convert result (3207) are taken
    // here and use 9420-9424 of the custom range.
    public static final int CollectibleWalletsComposer = 400;
    public static final int CollectibleEmeraldBalanceComposer = 652;
    public static final int CollectibleSilverBalanceComposer = 2458;
    public static final int CollectorScoreComposer = 1789;
    public static final int CollectibleCollectionsComposer = 9420;
    public static final int CollectionBonusClaimResultComposer = 1048;
    public static final int CollectionRewardClaimResultComposer = 501;
    public static final int CollectibleShopOffersComposer = 3495;
    public static final int CollectiblePurchaseResultComposer = 169;
    public static final int CollectiblesInventoryComposer = 2539;
    public static final int CollectiblesInventoryUpdateComposer = 1475;
    public static final int CollectibleTransferFeeComposer = 3909;
    public static final int CollectibleTransferResultComposer = 2595;
    public static final int CollectibleRewardClaimsComposer = 3865;
    public static final int CollectibleClaimAllResultComposer = 3720;
    public static final int CollectibleRewardBoxOpenedComposer = 3374;
    public static final int CollectibleRewardBoxResultComposer = 2692;
    public static final int CollectibleMintResultComposer = 9421;
    public static final int CollectibleMintTokensComposer = 9422;
    public static final int CollectibleMintablesComposer = 9423;
    public static final int CollectibleMintingEnabledComposer = 3059;
    public static final int CollectibleMintTokenOffersComposer = 745;
    public static final int NftEmeraldConvertResultComposer = 9424;
    // AIR avatar collectibles (avatar editor NFT tab, docs/collectibles.md): official ids, free here.
    public static final int UserNftWardrobeComposer = 2236;
    public static final int SelectedNftWardrobeOutfitComposer = 350;
    // CUSTOM generic plugin channel, 10200-10209 (docs/plugin-author-guide.md).
    public static final int PluginChannelMessageComposer = 10200;
    // CUSTOM bot dialogues in the bot menu, 10210-10219 (docs/plugin-author-guide.md).
    public static final int BotDialogueComposer = 10210;

    // Polaris (Habbo build 116 features, headers of our own: 10300-10399).
    public static final int PetRenameResultComposer = 10301;
    public static final int TeleportRelinkResultComposer = 10303;
    public static final int WornCollectiblesComposer = 10305;
    public static final int PetLocationsComposer = 10307;
    public static final int PetRetirementPriceComposer = 10309;
    public static final int PetRetirementResultComposer = 10311;
    public static final int FurniRoomsComposer = 10313;
    public static final int FurniRoomPickedUpComposer = 10315;
    public static final int NameChangeOfferComposer = 10317;
    public static final int NameChangeBoughtComposer = 10319;
    public static final int PrivateMarketplaceOfferResultComposer = 10321;
    public static final int PrivateMarketplaceOffersComposer = 10323;
    public static final int LivecamStatusComposer = 10325; // CUSTOM (hotel livecam)
}

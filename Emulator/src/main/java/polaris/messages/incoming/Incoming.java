package polaris.messages.incoming;

public class Incoming {
    public static final int PongEvent = 2596;
    // Player-facing wired chest (Scrigno)
    public static final int ChestDepositEvent = 9313;
    public static final int ChestWithdrawEvent = 9314;
    public static final int ChestSaveSettingsEvent = 9315;
    public static final int ChestSaveNotificationsEvent = 9316;
    public static final int ChestUpgradeCapacityEvent = 9317;
    public static final int ChestRequestLogEvent = 9318;
    public static final int ChestWithdrawFurniEvent = 9320;
    public static final int ChestDepositFurniEvent = 9321; // Player-facing wired furni chest deposit (from inventory)
    public static final int ChestStartDepositEvent = 9324; // Enter furni deposit mode (official Kigike)
    public static final int ChestDepositInventoryItemEvent = 9325; // Deposit one inventory row into active chest
    public static final int ChestWithdrawAllFurniEvent = 9326; // Withdraw all furni (official Vefehonuj shape)
    public static final int ChestOpenEvent = 9327; // Open wired chest (official Nod)
    public static final int WiredChestRoomLogsEvent = 9328; // Room-wide chest transaction log page
    public static final int WiredChestLockEvent = 9329; // Lock / unlock the room's chests
    // 9330-9333 are the Trax editor; the chests tab continues at 9334.
    public static final int WiredChestTransactionDetailsEvent = 9334; // One transaction with its furni
    public static final int WiredTradeOfferItemsEvent = 9335; // Put items on / take them off the table
    public static final int WiredTradeAcceptEvent = 9336; // Accept, then confirm
    public static final int WiredTradeCancelEvent = 9337; // Walk away from the negotiation
    public static final int ChestSaveOptionsEvent = 9338; // Lock / auto-lock / capacity, from the chest window
    public static final int ChestCloseEvent = 9339; // The chest window was closed
    public static final int ChestEnableWiredEvent = 9345; // One-way: make this chest answer wired
    public static final int GetWiredContractContentsEvent = 9346; // Official contract editor: fetch a contract
    public static final int UpdateWiredContractEvent = 9347; // Official contract editor: save a contract
    public static final int ChangeNameCheckUsernameEvent = 3950;
    public static final int ConfirmChangeNameEvent = 2977;
    public static final int ActivateEffectEvent = 2959;
    public static final int EnableEffectEvent = 1752;
    public static final int UserActivityEvent = 3457;
    public static final int NavigatorCategoryListModeEvent = 1202;
    public static final int NavigatorCollapseCategoryEvent = 1834;
    public static final int NavigatorUncollapseCategoryEvent = 637;
    public static final int PickNewUserGiftEvent = 1822;
    public static final int FootballGateSaveLookEvent = 924;
    public static final int MannequinSaveLookEvent = 2209;
    public static final int RequestCatalogPageEvent = 412;
    public static final int RequestWearingBadgesEvent = 2091;
    public static final int BotPickupEvent = 3323;
    public static final int HorseRideEvent = 1036;
    public static final int RequestCreateRoomEvent = 2752;
    public static final int SaveMottoEvent = 2228;
    public static final int ModToolAlertEvent = 1840;
    public static final int RoomUsersClassificationEvent = 2285;
    public static final int PeerUsersClassificationEvent = 1160;
    public static final int TradeAcceptEvent = 3863;
    public static final int RequestCatalogModeEvent = 1195;
    public static final int MarkCatalogNewAdditionsPageOpenedEvent = 2150;
    public static final int RequestUserCreditsEvent = 273;
    public static final int FriendPrivateMessageEvent = 3567;
    public static final int CloseDiceEvent = 1533;
    public static final int RoomUserRemoveRightsEvent = 2064;
    public static final int RoomRemoveRightsEvent = 3182;
    public static final int GuildDeclineMembershipEvent = 1894;
    public static final int AnswerPollEvent = 3505;
    public static final int UserWearBadgeEvent = 644;
    public static final int RoomVoteEvent = 3582;
    public static final int RoomUserSignEvent = 1975;
    public static final int RequestUserDataEvent = 357;
    public static final int RoomUserShoutEvent = 2085;
    public static final int ScratchPetEvent = 3202;
    public static final int RoomUserWalkEvent = 3320;
    public static final int RequestTagsEvent = 826;
    public static final int GetMarketplaceConfigEvent = 2597;
    public static final int RequestHeightmapEvent = 3898;
    public static final int TradeCloseEvent = 2551;
    public static final int CatalogBuyItemEvent = 3492;
    public static final int CatalogSelectClubGiftEvent = 2276;
    public static final int CatalogRequestClubDiscountEvent = 2462;
    public static final int CatalogBuyClubDiscountEvent = 3407;
    public static final int RequestGuildMembersEvent = 312;
    public static final int RequestPetInformationEvent = 2934;
    public static final int RoomUserWhisperEvent = 1543;
    public static final int ModToolRequestUserInfoEvent = 3295;
    public static final int RotateMoveItemEvent = 248;
    public static final int CancelPollEvent = 1773;
    public static final int RequestRoomLoadEvent = 2312;
    public static final int RequestGuildPartsEvent = 813;
    public static final int RoomPlacePaintEvent = 711;
    public static final int RequestPopularRoomsEvent = 2758;
    public static final int ModToolRequestRoomInfoEvent = 707;
    public static final int FriendRequestEvent = 3157;
    public static final int RecycleEvent = 2771;
    public static final int RequestRoomCategoriesEvent = 3027; // 1371;
    public static final int ToggleWallItemEvent = 210;
    public static final int RoomUserTalkEvent = 1314;
    public static final int HotelViewDataEvent = 2912;
    public static final int RoomUserDanceEvent = 2080;
    public static final int RequestUserProfileEvent = 3265;
    public static final int RequestUserProfileByNameEvent = 2249;
    public static final int SearchRoomsFriendsNowEvent = 1786;
    public static final int SetStackHelperHeightEvent = 3839;
    public static final int SetStackHelperAdjacentHeightEvent = 2687;
    public static final int GetBadgeInfoEvent = 2895;
    public static final int PetSupplementEvent = 749;
    public static final int PetSupplementOfficialEvent = 2868;
    public static final int RedeemVoucherEvent = 339;
    public static final int PetUseItemEvent = 1328;
    public static final int HorseRemoveSaddleEvent = 186;
    public static final int BuyItemEvent = 1603;
    public static final int AdvertisingSaveEvent = 3608;
    public static final int RequestPetTrainingPanelEvent = 2161;
    public static final int RoomBackgroundEvent = 2880;
    public static final int RequestNewsListEvent = 1827;
    public static final int GetUnreadForumsCountEvent = 2908;

    /**
     * @deprecated 2908 is the header the client uses to ask for the unread forums count; the promoted
     *     rooms already travel inside the official rooms packet. Kept for plugins that reference it.
     */
    @Deprecated
    public static final int RequestPromotedRoomsEvent = GetUnreadForumsCountEvent;

    public static final int GuildSetAdminEvent = 2894;
    public static final int GetClubDataEvent = 3285;
    public static final int RequestClubCenterEvent = 869;
    public static final int RequestMeMenuSettingsEvent = 2388;
    public static final int MannequinSaveNameEvent = 2850;
    public static final int SellItemEvent = 3447;
    public static final int GuildAcceptMembershipEvent = 3386;
    public static final int RequestRecylerLogicEvent = 398;
    public static final int RequestGuildJoinEvent = 998;
    public static final int BuildersClubQueryFurniCountEvent = 2529;
    /** @deprecated Compatibility alias; use {@link #BuildersClubQueryFurniCountEvent}. */
    @Deprecated
    public static int RequestCatalogIndexEvent = BuildersClubQueryFurniCountEvent;

    public static final int BuildersClubPlaceRoomItemEvent = 1051;
    public static final int BuildersClubPlaceWallItemEvent = 462;
    // Builders Club recolor window (custom id): itemId, colour index, scope.
    // Official recolour of recolourable Builders Club furni (replaces the custom 9480 variant swap).
    public static final int RecolorFurniEvent = 2852;
    public static final int RequestInventoryPetsEvent = 3095;
    public static final int ModToolRequestRoomVisitsEvent = 3526;
    public static final int ModToolRequestUserRecordsEvent = 9481; // CUSTOM (records behind the user info counts)
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int ModToolWarnEvent = UnsupportedIncoming.ModToolWarnEvent;

    public static final int RequestItemInfoEvent = 3288;
    public static final int ModToolRequestRoomChatlogEvent = 2587;
    public static final int UserSaveLookEvent = 2730;
    public static final int ToggleFloorItemEvent = 99;
    public static final int TradeUnAcceptEvent = 1444;
    public static final int WiredTriggerSaveDataEvent = 1520;
    public static final int RoomRemoveAllRightsEvent = 2683;
    public static final int TakeBackItemEvent = 434;
    public static final int OpenRecycleBoxEvent = 3558;
    public static final int GuildChangeNameDescEvent = 3137;
    public static final int RequestSellItemEvent = 848;
    // AIR 15 buy marketplace tokens (no fields), the buy button of the buy_marketplace_tokens window.
    public static final int BuyMarketplaceTokensEvent = 1866;
    public static final int ModToolChangeRoomSettingsEvent = 3260;
    public static final int ModToolRequestUserChatlogEvent = 1391; // 203
    public static final int GuildChangeSettingsEvent = 3435;
    public static final int RoomUserDropHandItemEvent = 2814;
    public static final int RequestProfileFriendsEvent = 2138;
    public static final int TradeCancelOfferItemEvent = 3845;
    public static final int TriggerDiceEvent = 1990;
    public static final int GetPollDataEvent = 109;
    public static final int MachineIDEvent = 2490;
    public static final int RequestDiscountEvent = 223;
    public static final int RequestFriendRequestEvent = 2448;
    public static final int RoomSettingsSaveEvent = 1969;
    public static final int UpdateRoomCategoryAndTradeSettingsEvent = 1265;
    public static final int GetQuizQuestionsEvent = 1296;
    public static final int PostQuizAnswersEvent = 3720;
    public static final int AcceptFriendRequest = 137;
    public static final int DeclineFriendRequest = 2890;
    public static final int ReleaseVersionEvent = 4000; // 4000
    public static final int InitDiffieHandshake = 3110;
    public static final int CompleteDiffieHandshake = 773;
    public static final int SearchRoomsMyFavoriteEvent = 2578;
    public static final int TradeStartEvent = 1481;
    public static final int RequestTargetOfferEvent = 2487;
    public static final int ChangeRelationEvent = 3768;
    public static final int RoomUserSitEvent = 2235;
    public static final int RequestCanCreateRoomEvent = 2128;
    public static final int ModToolKickEvent = 2582;
    public static final int MoveWallItemEvent = 168;
    public static final int SearchRoomsEvent = 3943;
    public static final int RequestHighestScoreRoomsEvent = 2939;
    public static final int CatalogBuyItemAsGiftEvent = 1411;
    public static final int RoomUserGiveRespectEvent = 2694;
    public static final int RemoveFriendEvent = 1689;
    public static final int SearchRoomsFriendsOwnEvent = 2266;
    public static final int GuildSetFavoriteEvent = 3549;
    public static final int PetPlaceEvent = 2647;
    public static final int BotSettingsEvent = 1986;
    public static final int StalkFriendEvent = 3997;
    public static final int RoomPickupItemEvent = 3456;
    public static final int RoomPickupChooserEvent = 10017;
    public static final int RedeemItemEvent = 3115;
    public static final int RequestFriendsEvent = 1523;
    public static final int RequestAchievementsEvent = 219;
    public static final int GuildChangeColorsEvent = 1764;
    public static final int RequestInventoryBadgesEvent = 2769;
    public static final int RequestInventoryItemsDelete = 10018;
    public static final int HotelViewInventoryEvent = 3500;
    public static final int RequestPetBreedsEvent = 1756;
    public static final int GuildChangeBadgeEvent = 1991;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int ModToolBanEvent = UnsupportedIncoming.ModToolBanEvent;

    public static final int SaveWardrobeEvent = 800;
    public static final int HotelViewEvent = 105;
    public static final int ModToolPickTicketEvent = 15;
    public static final int ModToolReleaseTicketEvent = 1572;
    public static final int ModToolCloseTicketEvent = 2067;
    public static final int TriggerColorWheelEvent = 2144;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int SearchRoomsByTagEvent = UnsupportedIncoming.SearchRoomsByTagEvent;

    public static final int RequestPublicRoomsEvent = 1229;
    public static final int ConvertGlobalRoomIdEvent = 314;
    public static final int RequestResolutionEvent = 359;
    public static final int ResetResolutionAchievementEvent = 3144;
    public static final int RequestInventoryItemsEvent = 3150;
    public static final int ModToolRoomAlertEvent = 3842;
    public static final int WiredEffectSaveDataEvent = 2281;
    // Official AIR wired addon, selector and variable saves (build WIN63-202610131318).
    public static final int WiredAddonSaveDataEvent = 1883;
    public static final int WiredSelectorSaveDataEvent = 3883;
    public static final int WiredVariableSaveDataEvent = 2310;
    public static final int WiredApplySetConditionsEvent = 3373;
    public static final int CheckPetNameEvent = 2109;
    public static final int SecureLoginEvent = 2419;
    public static final int BotSaveSettingsEvent = 2624;
    public static final int RequestGuildBuyEvent = 230;
    public static final int SearchUserEvent = 1210;
    public static final int GuildConfirmRemoveMemberEvent = 3593;
    public static final int GuildRemoveMemberEvent = 593;
    public static final int GuildUnblockMemberEvent = 2864;
    public static final int WiredConditionSaveDataEvent = 3203;
    public static final int RoomUserLookAtPoint = 3301;
    public static final int MoodLightTurnOnEvent = 2296;
    public static final int MoodLightSettingsEvent = 2813;
    public static final int RequestMyRoomsEvent = 2277;
    public static final int RequestCreditsEvent = 2650;
    public static final int SearchRoomsInGroupEvent = 39;
    public static final int HorseRideSettingsEvent = 1472;
    public static final int HandleDoorbellEvent = 1644;
    public static final int RoomUserKickEvent = 1320;
    public static final int RoomPlaceItemEvent = 1258;
    public static final int RequestInventoryBotsEvent = 3848;
    public static final int RequestUserWardrobeEvent = 2742;
    public static final int RequestRoomRightsEvent = 3385;
    public static final int RequestGuildBuyRoomsEvent = 798;
    public static final int BotPlaceEvent = 1592;
    public static final int SearchRoomsWithRightsEvent = 272;
    public static final int HotelViewRequestBonusRareEvent = 957;
    public static final int GuildRemoveAdminEvent = 722;
    public static final int RequestRoomSettingsEvent = 3129;
    public static final int RequestOffersEvent = 2407;
    public static final int RequestUserCitizinShipEvent = 2127;
    public static final int RoomUserStopTypingEvent = 1474;
    public static final int RoomUserStartTypingEvent = 1597;
    public static final int RequestGuildManageEvent = 1004;
    public static final int RequestUserClubEvent = 3166;
    public static final int PetPickupEvent = 1581;
    public static final int RequestOwnGuildsEvent = 367;
    public static final int SearchRoomsVisitedEvent = 2264;
    public static final int TradeOfferItemEvent = 3107;
    public static final int TradeOfferMultipleItemsEvent = 1263;
    public static final int TradeConfirmEvent = 2760;
    public static final int RoomUserGiveRightsEvent = 808;
    public static final int RequestGuildInfoEvent = 2991;
    public static final int ReloadRecyclerEvent = 1342;
    public static final int RoomUserActionEvent = 2456;
    public static final int RequestGiftConfigurationEvent = 418;
    // AIR 15 special items display free claim: has-claimed request and claim (official ids)
    public static final int RequestHasClaimedProductEvent = 395;
    public static final int ClaimFreeProductEvent = 3935;
    public static final int FirstLoginSetupChooseEvent = 9497; // CUSTOM (first-login setup of a CMS account)
    public static final int MoveBotEvent = 9498; // CUSTOM (move or turn a rentable bot like furni)
    public static final int RequestRoomDataEvent = 2230;
    public static final int RequestRoomHeightmapEvent = 2300;
    public static final int RequestGuildFurniWidgetEvent = 2651;
    public static final int ClickFurniEvent = 6002;
    public static final int RequestOwnItemsEvent = 2105;
    // The help window's pending calls: 3267 asks for them, 3605 discards them
    public static final int RequestReportRoomEvent = 3267;
    public static final int DeletePendingCallsForHelpEvent = 3605;
    public static final int ReportEvent = 1691;
    public static final int TriggerOneWayGateEvent = 2765;
    public static final int FloorPlanEditorSaveEvent = 875;
    public static final int FloorPlanEditorRequestDoorSettingsEvent = 3559;
    public static final int FloorPlanEditorRequestBlockedTilesEvent = 1687;
    public static final int UnknownEvent1 = 1371;
    public static final int RequestTalenTrackEvent = 196;
    public static final int RequestNewNavigatorDataEvent = 2110;
    public static final int GetCategoriesWithUserCountEvent = 3782;
    public static final int RequestNewNavigatorRoomsEvent = 249;
    public static final int RedeemClothingEvent = 3374;
    public static final int NewNavigatorActionEvent = 1703;
    public static final int PostItPlaceEvent = 2248;
    public static final int PostItRequestDataEvent = 3964;
    public static final int PostItSaveDataEvent = 3666;
    public static final int PostItDeleteEvent = 3336;
    public static final int UseRandomStateItemEvent = 3617;

    public static final int MySanctionStatusEvent = 2746;

    public static final int MoodLightSaveSettingsEvent = 1648;
    public static final int ModToolRequestIssueChatlogEvent = 211;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int ModToolRequestRoomUserChatlogEvent = UnsupportedIncoming.ModToolRequestRoomUserChatlogEvent;

    public static final int GetIgnoredUsersEvent = 3878;
    public static final int RequestClubGiftsEvent = 487;
    public static final int RentSpaceEvent = 2946;
    public static final int RentSpaceCancelEvent = 1667;
    public static final int GetRentableSpaceStatusEvent = 872;
    public static final int GetRentOrBuyoutOfferEvent = 2518;
    public static final int ExtendRentOrBuyoutFurniEvent = 1071;
    public static final int ExtendRentOrBuyoutStripItemEvent = 2115;
    public static final int RequestInitFriendsEvent = 2781;
    public static final int RequestCameraConfigurationEvent = 796;
    public static final int PingEvent = 295;
    public static final int FindNewFriendsEvent = 516;
    public static final int InviteFriendsEvent = 1276;
    public static final int GuildRemoveFavoriteEvent = 1820;
    public static final int GuildDeleteEvent = 1134;
    public static final int SetHomeRoomEvent = 1740;
    public static final int RoomUserGiveHandItemEvent = 2941;
    public static final int RoomUserGiveHandItemPetEvent = 2768;
    public static final int AmbassadorVisitCommandEvent =
            9400; // CUSTOM: official 2970 is now the furniture label settings save
    public static final int AmbassadorAlertCommandEvent = 2996;
    public static final int SaveUserVolumesEvent = 1367;
    public static final int SavePreferOldChatEvent = 1262;
    public static final int SaveIgnoreRoomInvitesEvent = 1086;
    public static final int SaveBlockCameraFollowEvent = 1461;
    public static final int RoomMuteEvent = 3637;
    public static final int RequestRoomWordFilterEvent = 1911;
    public static final int RoomWordFilterModifyEvent = 3001;
    // Personal word filter (AIR 13 GetCustomFilter / AddCustomFilterWord / RemoveCustomFilterWord)
    public static final int RequestCustomWordFilterEvent = 145;
    public static final int AddCustomWordFilterWordEvent = 68;
    public static final int RemoveCustomWordFilterWordEvent = 1996;
    public static final int RequestRoomUserTagsEvent = 17;
    public static final int CatalogSearchedItemEvent = 2594;
    public static final int JukeBoxRequestTrackCodeEvent = 3189;
    public static final int JukeBoxRequestTrackDataEvent = 3082;
    public static final int RoomStaffPickEvent = 1918;
    public static final int RoomRequestBannedUsersEvent = 2267;
    public static final int JukeBoxRequestPlayListEvent = 1325;
    public static final int JukeBoxEventOne = 2304;
    public static final int JukeBoxEventTwo = 1435;
    public static final int RoomUserMuteEvent = 3485;
    // public static final int JukeBoxEventThree = 3846;
    public static final int RequestDeleteRoomEvent = 532;
    public static final int RequestPromotionRoomsEvent = 1075;
    public static final int BuyRoomPromotionEvent = 777;
    public static final int EditRoomPromotionMessageEvent = 3991;
    public static final int CancelRoomPromotionEvent = 2725;
    // AIR raid protection (navigator/raidprotection), official ids free in both repos.
    public static final int GetRaidProtectionSettingsEvent = 2394;
    public static final int SaveRaidProtectionSettingsEvent = 2170;
    public static final int RequestGuideToolEvent = 1922;
    public static final int RequestGuideAssistanceEvent = 3338;
    public static final int GuideUserTypingEvent = 519;
    public static final int GuideReportHelperEvent = 3969;
    public static final int GuideRecommendHelperEvent = 477;
    public static final int GuideUserMessageEvent = 3899;
    public static final int GuideCancelHelpRequestEvent = 291;
    public static final int GuideHandleHelpRequestEvent = 1424;
    public static final int GuideVisitUserEvent = 1052;
    public static final int GuideInviteUserEvent = 234;
    public static final int GuideCloseHelpRequestEvent = 887;
    public static final int GuardianNoUpdatesWantedEvent = 2501;
    public static final int GuardianVoteEvent = 3961;
    public static final int GuardianAcceptRequestEvent = 3365;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int RequestAchievementConfigurationEvent =
            UnsupportedIncoming.RequestAchievementConfigurationEvent;

    public static final int RequestReportUserBullyingEvent = 3786;
    public static final int ReportBullyEvent = 3060;
    public static final int CameraRoomPictureEvent = 3226;
    public static final int CameraRoomThumbnailEvent = 1982;
    public static final int SavePostItStickyPoleEvent = 3283;
    public static final int HotelViewClaimBadgeEvent = 3077;
    public static final int GetIsBadgeRequestFulfilledEvent = 1364;
    public static final int HotelViewRequestCommunityGoalEvent = 1145;
    public static final int HotelViewRequestConcurrentUsersEvent = 1343;
    public static final int HotelViewConcurrentUsersButtonEvent = 3872;
    public static final int GetCommunityGoalHallOfFameEvent = 2167;
    public static final int GetCommunityGoalEarnedPrizesEvent = 2688;
    public static final int RedeemCommunityGoalPrizeEvent = 90;
    public static final int IgnoreRoomUserEvent = 1117;
    public static final int IgnoreUserIdEvent = 3314;
    public static final int UnIgnoreRoomUserEvent = 2061;
    public static final int UnbanRoomUserEvent = 992;
    public static final int RoomUserBanEvent = 1477;
    public static final int RequestNavigatorSettingsEvent = 1782;
    public static final int AddSavedSearchEvent = 2226;
    public static final int DeleteSavedSearchEvent = 1954;
    public static final int SaveWindowSettingsEvent = 3159;
    public static final int GetUserGuildBadgesMessageEvent = 21;
    public static final int UpdateUIFlagsEvent = 2313;
    public static final int ReportThreadEvent = 534;
    public static final int ReportCommentEvent = 1412;
    public static final int ReportPhotoEvent = 2492;

    public static final int RequestCraftingRecipesEvent = 1173;
    public static final int RequestCraftingRecipesAvailableEvent = 3086;
    public static final int CraftingAddRecipeEvent = 633;
    public static final int CraftingCraftItemEvent = 3591;
    public static final int CraftingCraftSecretEvent = 1251;

    public static final int AdventCalendarOpenDayEvent = 2257;
    public static final int AdventCalendarForceOpenEvent = 3889;
    public static final int CameraPurchaseEvent = 2408;
    public static final int RoomFavoriteEvent = 3817;
    public static final int RoomUnFavoriteEvent = 309;

    public static final int YoutubeRequestPlaylists = 336;
    public static final int YoutubeRequestStateChange = 3005;
    public static final int YoutubeRequestPlaylistChange = 2069;

    public static final int HotelViewRequestBadgeRewardEvent = 2318;
    /** @deprecated Unsupported wire header retained for plugin ABI compatibility. */
    @Deprecated
    public static final int HotelViewClaimBadgeRewardEvent = UnsupportedIncoming.HotelViewClaimBadgeRewardEvent;

    public static final int JukeBoxAddSoundTrackEvent = 753;
    public static final int JukeBoxRemoveSoundTrackEvent = 3050;
    public static final int ToggleMonsterplantBreedableEvent = 3379;
    public static final int CompostMonsterplantEvent = 3835;
    public static final int BreedMonsterplantsEvent = 1638;
    public static final int MovePetEvent = 3449;
    public static final int PetPackageNameEvent = 3698;

    public static final int GameCenterRequestGamesEvent = 741;
    public static final int GameCenterRequestAccountStatusEvent = 3171;
    public static final int GameCenterRequestGameStatusEvent = 11;
    public static final int CameraPublishToWebEvent = 2068;
    public static final int PhotoCompetitionEvent = 3959;

    public static final int GameCenterJoinGameEvent = 1458;
    public static final int GameCenterLoadGameEvent = 1054;
    public static final int GameCenterEvent = 2914;
    public static final int GameCenterLeaveGameEvent = 3207;
    public static final int GameCenterCheckDirectoryStatusEvent = 3259;

    public static final int ModToolSanctionAlertEvent = 229;
    public static final int ModToolSanctionMuteEvent = 1945;
    public static final int ModToolSanctionBanEvent = 2766;
    public static final int ModToolSanctionTradeLockEvent = 3742;
    public static final int UserNuxEvent = 1299;

    public static final int ReportFriendPrivateChatEvent = 2950;
    public static final int ModToolIssueChangeTopicEvent = 1392;
    public static final int ModToolIssueDefaultSanctionEvent = 2717;

    public static final int TradeCancelEvent = 2341;
    public static final int ChangeChatBubbleEvent = 1030;
    public static final int ChangeInfostandBgEvent = 1031;
    public static final int LoveLockStartConfirmEvent = 3775;

    public static final int HotelViewRequestLTDAvailabilityEvent = 410;
    public static final int HotelViewRequestSecondsUntilEvent = 271;

    public static final int PurchaseTargetOfferEvent = 1826;
    public static final int TargetOfferStateEvent = 2041;
    public static final int StopBreedingEvent = 2713;
    public static final int ConfirmPetBreedingEvent = 3382;

    public static final int GuildForumListEvent = 873;
    public static final int GuildForumThreadsEvent = 436;
    public static final int GuildForumDataEvent = 3149;
    public static final int GuildForumPostThreadEvent = 3529;
    public static final int GuildForumUpdateSettingsEvent = 2214;
    public static final int GuildForumThreadsMessagesEvent = 232;
    public static final int GuildForumModerateMessageEvent = 286;
    public static final int GuildForumModerateThreadEvent = 1397;
    public static final int GuildForumThreadUpdateEvent = 3045;
    public static final int GuildForumMarkAsReadEvent = 1855;
    public static final int GuildForumGetThreadEvent = 3900;

    public static final int UNKNOWN_SNOWSTORM_6000 = 6000;
    public static final int UNKNOWN_SNOWSTORM_6001 = 6001;
    // public static final int UNKNOWN_SNOWSTORM_6002 = 6002;
    public static final int UNKNOWN_SNOWSTORM_6003 = 6003;
    public static final int UNKNOWN_SNOWSTORM_6004 = 6004;
    public static final int UNKNOWN_SNOWSTORM_6005 = 6005;
    public static final int UNKNOWN_SNOWSTORM_6006 = 6006;
    public static final int UNKNOWN_SNOWSTORM_6007 = 6007;
    public static final int UNKNOWN_SNOWSTORM_6008 = 6008;
    public static final int UNKNOWN_SNOWSTORM_6009 = 6009;
    public static final int UNKNOWN_SNOWSTORM_6010 = 6010;
    public static final int UNKNOWN_SNOWSTORM_6011 = 6011;
    public static final int SnowStormJoinQueueEvent = 6012;
    public static final int UNKNOWN_SNOWSTORM_6013 = 6013;
    public static final int UNKNOWN_SNOWSTORM_6014 = 6014;
    public static final int UNKNOWN_SNOWSTORM_6015 = 6015;
    public static final int UNKNOWN_SNOWSTORM_6016 = 6016;
    public static final int UNKNOWN_SNOWSTORM_6017 = 6017;
    public static final int UNKNOWN_SNOWSTORM_6018 = 6018;
    public static final int UNKNOWN_SNOWSTORM_6019 = 6019;
    public static final int UNKNOWN_SNOWSTORM_6020 = 6020;
    public static final int UNKNOWN_SNOWSTORM_6021 = 6021;
    public static final int UNKNOWN_SNOWSTORM_6022 = 6022;
    public static final int UNKNOWN_SNOWSTORM_6023 = 6023;
    public static final int UNKNOWN_SNOWSTORM_6024 = 6024;
    public static final int UNKNOWN_SNOWSTORM_6025 = 6025;
    public static final int SnowStormUserPickSnowballEvent = 6026;
    public static final int SnowStormGetAllTimeLeaderboardEvent = 6027;
    public static final int SnowStormGetAllTimeFriendsLeaderboardEvent = 6028;
    public static final int SnowStormGetWeeklyLeaderboardEvent = 6029;
    public static final int SnowStormGetWeeklyFriendsLeaderboardEvent = 6030;
    public static final int SnowStormGetTotalGroupLeaderboardEvent = 1776;
    public static final int SnowStormGetWeeklyGroupLeaderboardEvent = 2691;
    public static final int GetSnowWarGameTokensOfferEvent = 980;
    public static final int PurchaseSnowWarGameTokensOfferEvent = 391;

    // CUSTOM
    public static final int UpdateFurniturePositionEvent = 10019;
    public static final int ClickUserEvent = 10020;
    public static final int WiredMonitorRequestEvent = 10021;
    public static final int WiredRoomSettingsRequestEvent = 10022;
    public static final int WiredRoomSettingsSaveEvent = 10023;
    public static final int WiredUserVariablesRequestEvent = 10024;
    public static final int WiredUserVariableUpdateEvent = 10025;
    public static final int WiredUserVariableManageEvent = 10026;
    public static final int WiredUserInspectMoveEvent = 10027;
    public static final int WiredFurniRuntimeStateRequestEvent = 10028;
    public static final int WiredFeatureCapabilitiesEvent = 10029;
    public static final int WiredArrayInspectionRequestEvent = 10034;
    public static final int WiredArrayInspectionUpdateEvent = 10035;
    public static final int WiredSetupExportEvent = 10096; // CUSTOM wired setup share
    public static final int WiredSetupImportEvent = 10097; // CUSTOM wired setup import (preview / apply)

    public static final int WiredOpenEvent = 768;
    // AIR 13 wired leftovers, all on their official ids.
    public static final int WiredUserSelectedEvent = 3122;
    public static final int WiredMenuPermissionsSaveEvent = 1936;
    public static final int WiredRoomStateActionEvent = 3761;
    public static final int WiredRoomLogsPageEvent = 3882;
    public static final int WiredRoomStatsRequestEvent = 1957; // AIR (wired menu monitor room stats)
    public static final int WiredErrorLogsRequestEvent = 1132; // AIR (wired menu monitor error logs)
    public static final int WiredErrorLogsClearEvent = 1632; // AIR (wired menu monitor clear all)
    public static final int WiredVariableHoldersPageEvent = 975;
    public static final int WiredPermanentVariablesRequestEvent = 2035;
    public static final int WiredPermanentVariableSetEvent = 627;
    public static final int WiredVariableDeleteAllHoldersEvent = 2480;
    public static final int WiredLeaderboardSubscribeEvent = 2833; // AIR (variable leaderboard)
    public static final int WiredUIGetConfigurationEvent = 9487; // CUSTOM (Wired UI; AIR 3257 is taken here)
    public static final int WiredUIUpdateConfigurationEvent = 2196; // AIR (Wired UI)
    public static final int WiredUIInputEvent = 1372; // AIR (Wired UI)
    public static final int WiredUICloseEvent = 727; // AIR (Wired UI)
    public static final int GetWiredGroupsEvent = 1942; // AIR (wf_trg_group_membership editor)
    public static final int CinematicSpeechCompletedEvent = 1992; // AIR (wired cinematic speech bubble ended)
    public static final int SkipCameraControlEvent = 628; // AIR (skip the wired camera control)
    public static final int WiredContextMenuClickEvent = 1390; // AIR (wired context menu row click)
    public static final int GetGroupListEvent = 2562; // AIR (groups overview list)
    public static final int RespondGroupInvitationEvent = 187; // AIR (accept / reject a group invitation)
    public static final int CancelGroupInvitationEvent = 2411; // AIR (a manager cancels a group invitation)
    public static final int RejectAllGroupInvitationsEvent = 757; // AIR (reject every group invitation)
    public static final int GetGroupInvitationSettingsEvent =
            9500; // CUSTOM (group invitation setting; AIR 2755 is the selfie call for help)
    public static final int SaveGroupInvitationSettingsEvent =
            9499; // CUSTOM (group invitation setting; AIR 2041 is TargetOfferStateEvent)
    public static final int InviteFriendToGroupEvent = 2711; // AIR (invite friends window)
    public static final int InviteRoomUserToGroupEvent = 1451; // AIR (avatar menu "Invite to group")
    public static final int WiredLinkRequestConfigEvent = 3208; // AIR (WIRED Link)
    public static final int WiredLinkSaveSelectionEvent = 385; // AIR (WIRED Link)
    public static final int WiredLinkCreateNetworkEvent = 2192; // AIR (WIRED Link)
    public static final int WiredLinkRenameNetworkEvent = 2794; // AIR (WIRED Link)
    public static final int WiredLinkDeleteNetworkEvent = 2731; // AIR (WIRED Link)
    public static final int WiredLinkGetConnectionsEvent =
            9494; // CUSTOM (WIRED Link; AIR 2300 is RequestRoomHeightmapEvent)
    public static final int WiredAddonShareSynchronizeEvent =
            9495; // CUSTOM (variable add-on share; AIR 2144 is TriggerColorWheelEvent)
    public static final int WiredLabelSaveTextEvent = 2638; // AIR (furniture label text)
    public static final int WiredLabelSaveSettingsEvent = 2970; // AIR (furniture label settings)
    public static final int WiredVariableHoldersRequestEvent = 2973;
    public static final int WiredVariableHashesEvent = 1497;
    public static final int WiredGenerateWebApiKeyEvent = 2819;
    public static final int WiredAllVariablesRequestEvent = 1735;
    // Official inspection tab read of one object (wiredmenu ?_-t1r?), header of our AIR build.
    public static final int WiredGetVariablesForObjectEvent = 3661;
    public static final int TranslationLanguagesRequestEvent = 10032;
    public static final int TranslationTextRequestEvent = 10033;
    public static final int RequestInventoryPetDelete = 10030;
    public static final int RequestInventoryBadgeDelete = 10031;

    // Furni Editor
    public static final int FurniEditorSearchEvent = 10040;
    public static final int FurniEditorDetailEvent = 10041;
    public static final int FurniEditorBySpriteEvent = 10042;
    public static final int FurniEditorInteractionsEvent = 10043;
    public static final int FurniEditorUpdateEvent = 10044;
    public static final int FurniEditorDeleteEvent = 10045;
    public static final int FurniEditorUpdateFurnidataEvent = 10046;
    public static final int FurniEditorRevertFurnidataEvent = 10048;
    public static final int FurniEditorImportTextEvent = 10049;

    // Catalog Admin
    public static final int CatalogAdminSavePageEvent = 10050;
    public static final int CatalogAdminCreatePageEvent = 10051;
    public static final int CatalogAdminDeletePageEvent = 10052;
    public static final int CatalogAdminSaveOfferEvent = 10053;
    public static final int CatalogAdminCreateOfferEvent = 10054;
    public static final int CatalogAdminDeleteOfferEvent = 10055;
    public static final int CatalogAdminMoveOfferEvent = 10056;
    public static final int CatalogAdminMovePageEvent = 10057;
    public static final int CatalogAdminPublishEvent = 10058;
    public static final int CatalogAdminSavePageImagesEvent = 10060;
    public static final int CatalogAdminSavePageIconEvent = 10061;
    public static final int CatalogAdminLoadOfferEvent = 10062;
    public static final int CatalogAdminLoadPageEvent = 10063;
    public static final int CatalogAdminSetPageEnabledEvent = 10064;
    public static final int CatalogAdminSetPageVisibleEvent = 10065;
    public static final int CatalogAdminReorderOffersEvent = 10066;
    public static final int CatalogStudioOpenSessionEvent = 10067;
    public static final int CatalogStudioAcquireLockEvent = 10068;
    public static final int CatalogStudioRenewLockEvent = 10069;
    public static final int CatalogStudioReleaseLockEvent = 10070;
    public static final int CatalogStudioLoadHistoryEvent = 10071;
    public static final int CatalogStudioUndoEvent = 10072;
    public static final int CatalogStudioValidateEvent = 10073;
    public static final int CatalogStudioPublishEvent = 10074;
    public static final int CatalogStudioDiscardEvent = 10075;
    public static final int CatalogStudioRestoreEvent = 10076;
    public static final int CatalogStudioPreviewEvent = 10077;
    public static final int CatalogStudioExportEvent = 10078;
    public static final int CatalogStudioDocumentDryRunEvent = 10079;
    public static final int CatalogStudioDocumentApplyEvent = 10080;
    public static final int CatalogProductMetadataEvent = 10081;
    public static final int CatalogRuntimeConfigurationEvent = 10082;

    // Custom Prefixes
    public static final int RequestUserPrefixesEvent = 7011;
    public static final int SetActivePrefixEvent = 7012;
    public static final int DeletePrefixEvent = 7013;
    public static final int PurchasePrefixEvent = 7014;
    public static final int RequestUserNickIconsEvent = 7015;
    public static final int PurchaseNickIconEvent = 7016;
    public static final int SetActiveNickIconEvent = 7017;
    public static final int PurchaseCatalogPrefixEvent = 7018;
    public static final int SetDisplayOrderEvent = 7019;
    public static final int RoomRemoveBackgroundEvent = 7020;
    public static final int RoomRemovePaintEvent = 7021;
    public static final int SetBuildUnderpassEvent = 7022;
    public static final int SetBuildHeightEvent = 9351;
    public static final int OpenMysteryTrophyEvent = 3074;
    public static final int MysteryBoxWaitingCanceledEvent = 2012;
    // Room competitions (AIR 13 RoomCompetitionController)
    public static final int VoteForRoomEvent = 143;
    public static final int CompetitionRoomsSearchEvent = 433;
    public static final int ForwardToACompetitionRoomEvent = 172;
    public static final int ForwardToRandomCompetitionRoomEvent = 865;
    public static final int RoomCompetitionInitEvent = 1334;
    public static final int ForwardToASubmittableRoomEvent = 1450;
    public static final int GetIsUserPartOfCompetitionEvent = 2077;
    public static final int SubmitRoomToCompetitionEvent = 2595;

    // YouTube Room Broadcast
    public static final int YouTubeRoomPlayEvent = 8001;
    public static final int YouTubeRoomWatchingEvent = 8002;
    public static final int YouTubeRoomSettingsEvent = 8003;

    // Housekeeping (in-client admin panel) — IDs 9100..9199 reserved
    public static final int HousekeepingFindUserByNameEvent = 9100;
    public static final int HousekeepingFindUserByIdEvent = 9101;
    public static final int HousekeepingBanUserEvent = 9102;
    public static final int HousekeepingUnbanUserEvent = 9103;
    public static final int HousekeepingMuteUserEvent = 9104;
    public static final int HousekeepingKickUserEvent = 9105;
    public static final int HousekeepingForceDisconnectUserEvent = 9106;
    public static final int HousekeepingSetUserRankEvent = 9107;
    public static final int HousekeepingTradeLockUserEvent = 9108;
    public static final int HousekeepingResetUserPasswordEvent = 9109;
    public static final int HousekeepingFindRoomByIdEvent = 9110;
    public static final int HousekeepingSearchRoomsEvent = 9111;
    public static final int HousekeepingRoomStateEvent = 9112;
    public static final int HousekeepingMuteRoomEvent = 9113;
    public static final int HousekeepingKickAllFromRoomEvent = 9114;
    public static final int HousekeepingTransferRoomOwnershipEvent = 9115;
    public static final int HousekeepingDeleteRoomEvent = 9116;
    public static final int HousekeepingGiveCreditsEvent = 9117;
    public static final int HousekeepingGiveCurrencyEvent = 9118;
    public static final int HousekeepingGrantItemEvent = 9119;
    public static final int HousekeepingSetHcSubscriptionEvent = 9120;
    public static final int HousekeepingSendHotelAlertEvent = 9121;
    public static final int HousekeepingGetDashboardEvent = 9122;
    public static final int HousekeepingListActionLogEvent = 9123;
    public static final int HousekeepingSaveRoomSettingsEvent = 9124;
    public static final int HousekeepingRequestListEvent = 9125;
    public static final int HousekeepingReloadEvent = 9126;
    public static final int HousekeepingRevokeBanEvent = 9127;
    public static final int HousekeepingMaintenanceEvent = 9128;
    public static final int HousekeepingWordFilterEvent = 9129;
    public static final int HousekeepingSetPermissionEvent = 9130;
    public static final int HousekeepingUserNoteEvent = 9131;
    public static final int HousekeepingLockdownEvent = 9132;
    public static final int HousekeepingRemoveProfileImageEvent = 9133;

    // Custom features — IDs 9300+ reserved
    public static final int RequestRareValuesEvent = 9300;
    public static final int GetHotLooksEvent = 9360; // AIR 13 avatar editor hot looks tab
    public static final int WheelOpenEvent = 9301;
    public static final int WheelSpinEvent = 9302;
    public static final int WheelBuySpinEvent = 9303;
    public static final int WheelAdminGetPrizesEvent = 9304;
    public static final int WheelAdminSavePrizesEvent = 9305;
    public static final int SoundboardPlayEvent = 9306;
    public static final int SoundboardSetEnabledEvent = 9307;
    public static final int RequestEarningsCenterEvent = 9308;
    public static final int ClaimEarningsRewardEvent = 9309;
    public static final int ClaimAllEarningsRewardsEvent = 9310;
    public static final int PressKeybindEvent = 9311;
    public static final int TraxEditorRequestSongsEvent = 9330;
    public static final int TraxEditorBuySongEvent = 9331;
    public static final int TraxEditorSaveSongEvent = 9332;
    public static final int TraxEditorDeleteSongEvent = 9333;
    public static final int SoundboardRequestSettingsEvent = 9340;
    public static final int SoundboardSaveVolumeEvent = 9341;
    public static final int SoundboardCatalogRequestEvent = 9342;
    public static final int SoundboardCatalogUpsertEvent = 9343;
    public static final int SoundboardCatalogReorderEvent = 9344;
    public static final int HotelViewLandingRequestEvent = 9410;
    public static final int HotelViewLandingSaveEvent = 9411;
    public static final int HotelViewLandingSaveSceneEvent = 9412;
    public static final int HotelViewLandingVoteEvent = 9413;
    public static final int HotelViewLandingResetVotesEvent = 9414;
    public static final int SaveGamePrivacySettingsEvent = 9415;
    public static final int RequestOfflineMessagesEvent = 9416;
    // Official AIR 13 ids: SetChatPreferences, SetOnlineIndicatorPreference, wired menu preferences
    public static final int SaveChatPreferencesEvent = 2506;
    public static final int SaveOnlineIndicatorPreferenceEvent = 818;
    public static final int SaveWiredMenuSettingsEvent = 1226;
    // 6010 (used by the original PR) is reserved by UNKNOWN_SNOWSTORM_6010, so habbicon uses 9417
    public static final int TriggerHabbiconEvent = 9417;
    public static final int DisconnectEvent = 2445;
    public static final int RequestMentionsEvent = 4803;
    public static final int MarkMentionsReadEvent = 4804;
    public static final int DeleteMentionEvent = 4805;
    public static final int RequestMentionsPageEvent = 4806;
    public static final int RequestMessengerConversationsEvent = 4900;
    public static final int RequestMessengerHistoryEvent = 4901;
    public static final int SendMessengerMessageEvent = 4902;
    public static final int MarkMessengerReadEvent = 4903;
    public static final int AddFriendCategoryEvent = 4081;
    public static final int RenameFriendCategoryEvent = 4082;
    public static final int RemoveFriendCategoryEvent = 4083;
    public static final int MoveFriendToCategoryEvent = 4084;
    // Console: mark read by peer id, typing indicator, and the periodic friend list refresh
    public static final int MarkConsoleReadEvent = 4085;
    public static final int ConsoleTypingEvent = 4087;
    public static final int RefreshFriendListEvent = 1419;
    // Quest engine (AIR 13 quests, daily tasks and reward track; the client-side ids of the renderer)
    public static final int GetQuestsEvent = 3333;
    public static final int GetSeasonalQuestsOnlyEvent = 1190;
    public static final int GetSeasonalCalendarDailyOfferEvent = 3257;
    public static final int AcceptQuestEvent = 3604;
    public static final int ActivateQuestEvent = 793;
    public static final int RejectQuestEvent = 2397;
    public static final int CancelDailyQuestEvent = 3133;
    public static final int GetDailyQuestEvent = 2486;
    public static final int OpenQuestTrackerEvent = 2750;
    public static final int StartCampaignEvent = 1697;
    public static final int GetDailyTasksEvent = 4100;
    public static final int ClaimDailyTaskEvent = 4101;
    public static final int ClaimRewardTrackPrizeEvent = 1111;
    public static final int PurchaseRewardTrackPremiumEvent = 3022;
    public static final int GetRewardTracksEvent = 9450;
    // Reward track staff editor (Octane, 10100-10199).
    public static final int GetRewardTrackAdminDataEvent = 10100;
    public static final int SaveRewardTrackEvent = 10101;
    public static final int SaveRewardTrackTaskEvent = 10102;
    public static final int SaveRewardTrackPrizeEvent = 10103;
    public static final int DeleteRewardTrackEntityEvent = 10104;
    public static final int SearchRewardTrackFurniEvent = 10106;
    public static final int SaveRewardTrackTextsEvent = 10108;
    public static final int GetHabbiconShopDataEvent = 9460;
    public static final int GetHabbiconInfoEvent = 9461;
    public static final int BuyHabbiconEvent = 9462;
    public static final int BuyHabbiconCollectionEvent = 9463;
    public static final int ClaimHabbiconEvent = 9464;
    public static final int FavoriteHabbiconEvent = 9465;
    public static final int UnfavoriteHabbiconEvent = 9466;
    // AIR 13 room queue and room hopper network (ids of the renderer composers)
    public static final int ChangeQueueEvent = 3093;
    public static final int RoomNetworkOpenConnectionEvent = 3736;
    // AIR 13 marketplace batch actions and the multi-item offer (official ids, free in both repos)
    public static final int CancelAllOwnItemsEvent = 1228;
    public static final int ClearOwnHistoryEvent = 2058;
    public static final int SellMultipleItemsEvent = 1551;
    // AIR's Collectibles marketplace. Make offer and stats use the official ids; the buy's official id (121) is
    // the emerald furni redeem here, so it takes one of the custom range.
    public static final int MakeNftMarketplaceOfferEvent = 2346;
    public static final int RequestNftMarketplaceItemStatsEvent = 2706;
    public static final int BuyNftMarketplaceOfferEvent = 9425;
    // AIR 13 club extend confirmation (ClubDiscountPromoExtension)
    public static final int RequestClubExtendConfirmEvent = 352;
    // AIR 13 my-reports window: ask for the list, appeal one report
    public static final int GetMyReportsStatusEvent = 2935;
    public static final int AppealReportEvent = 3063;
    // AIR 13 session block list, replenish respect, notification feed activation and ambassador
    // unmute (official ids, free in both repos)
    public static final int GetBlockedUsersEvent = 485;
    public static final int BlockUserEvent = 697;
    public static final int UnblockUserEvent = 1886;
    public static final int ReplenishRespectEvent = 3728;
    public static final int ActivateNotificationsEvent = 3235;
    public static final int UnmuteUserEvent = 3302;
    // AIR 13 Discord Rich Presence preferences (official ids, free in both repos)
    public static final int GetDiscordPreferencesEvent = 1055;
    public static final int UpdateDiscordPreferencesEvent = 2774;
    // AIR 13 packets the renderer already composed but the emulator never handled
    public static final int ModToolPreferencesEvent = 31;
    public static final int GuildAcceptAllMembershipsEvent = 882;
    public static final int ModToolDefaultSanctionEvent = 1681;
    public static final int UnseenResetItemsEvent = 2343;
    public static final int GetEmailStatusEvent = 2557;
    public static final int UnseenResetCategoryEvent = 3493;
    public static final int ChangeEmailEvent = 3965;
    // AIR 13 self donation tool (official id 2499) and community goal vote (official id 3536)
    public static final int SelfDonationEvent = 2499;
    public static final int CommunityGoalVoteEvent = 3536;
    // AIR 15 collectibles (docs/collectibles.md). Official ids where free; the completion reward claim (2209)
    // and the transfer fee request (875) are taken here and use 9420-9421 of the custom range.
    public static final int GetCollectibleWalletsEvent = 3702;
    public static final int SelectCollectibleWalletEvent = 3361;
    public static final int GetCollectibleCollectionsEvent = 1656;
    public static final int ClaimCollectionBonusEvent = 149;
    public static final int ClaimCollectionRewardEvent = 9420;
    public static final int GetCollectibleShopEvent = 1762;
    public static final int PurchaseCollectibleEvent = 1542;
    public static final int GetCollectibleTransferFeeEvent = 9421;
    public static final int TransferCollectiblesEvent = 1857;
    public static final int GetCollectibleRewardClaimsEvent = 2902;
    public static final int ClaimCollectibleRewardsEvent = 3836;
    public static final int OpenCollectibleRewardBoxEvent = 1489;
    public static final int GetCollectiblesInventoryEvent = 1119;
    public static final int GetMintableItemsEvent = 1606;
    public static final int GetMintingEnabledEvent = 2371;
    public static final int GetMintTokenOffersEvent = 1133;
    public static final int GetMintTokensEvent = 2610;
    public static final int PurchaseMintTokensEvent = 189;
    public static final int MintCollectibleEvent = 3779;
    public static final int RedeemEmeraldFurniEvent = 121;
    // AIR avatar collectibles (avatar editor NFT tab, docs/collectibles.md): official ids, free here.
    public static final int GetUserNftWardrobeEvent = 3206;
    public static final int SaveUserNftWardrobeEvent = 133;
    public static final int GetSelectedNftWardrobeOutfitEvent = 3810;
    // CUSTOM generic plugin channel, 10200-10209 (docs/plugin-author-guide.md).
    public static final int PluginChannelActionEvent = 10201;
    // CUSTOM bot dialogues in the bot menu, 10210-10219 (docs/plugin-author-guide.md).
    public static final int BotDialogueOpenEvent = 10211;
    public static final int BotDialogueChooseEvent = 10212;

    // Polaris (Habbo build 116 features, headers of our own: 10300-10399).
    public static final int RenamePetEvent = 10300;
    public static final int RelinkTeleportEvent = 10302;
    public static final int GetWornCollectiblesEvent = 10304;
    public static final int GetPetLocationsEvent = 10306;
    public static final int GetPetRetirementPriceEvent = 10308;
    public static final int RetirePetEvent = 10310;
    public static final int GetFurniRoomsEvent = 10312;
    public static final int PickUpFurniFromRoomEvent = 10314;
    public static final int GetNameChangeOfferEvent = 10316;
    public static final int BuyNameChangeEvent = 10318;
    public static final int MakePrivateMarketplaceOfferEvent = 10320;
    public static final int GetPrivateMarketplaceOffersEvent = 10322;
}

# v0.1.0
- First Version

# v0.1.1
- Fixed subscription calculations in the piggy bank: accumulated pulls from past subscriptions no longer reset upon expiration and are now retained in the piggy bank permanently.
- Accurate statistics tracking: the subscription calendar and statistics now calculate missed and claimed rewards strictly within the active period.

# v0.1.2
- Pull History Deletion: Added the ability to delete entries in edit mode with automatic pity recalculation.
- Text Wrapping: Long pull names now properly adapt to screen width.
- Bulk Addition: Fixed date assignment when adding 10-pulls at once.
- Minor UI fixes and improvements.

# v0.1.3
- UI settings: added options to select the app language and theme
- Accessibility: vibration feedback can now be disabled
- Optimization
- Minor UI fixes and improvements.

# v0.1.4
- Database import and export: you can now export data and restore progress from a file (.db).
- Silent mode compliance: when silent mode is enabled, sound effects will not be played.
- Minor fixes and UI improvements.

# v0.2.0
- Modular Home Screen: customizable widgets (Quick Actions, Piggy Bank, Statistics, Pity Counter) with toggleable visibility and flexible ordering.
- Comprehensive Statistics Screen: in-depth analytics on all pulls, 50/50 win rates, average pity, subscription history, and branded summary card export for sharing.
- Calendar & Daily Tasks Tracker: added daily quest tracking and a multi-selection mode for bulk date marking in the calendar.
- Upgraded Piggy Bank: automated progress tracking for dailies and subscription rewards, quick targets (+1, +2, +6 pity goals), and unified Room database storage.
- Feedback & Community Hub: refreshed support screen with direct community links (Telegram, GitHub Issues) and a built-in issue submission form with device diagnostics.
- Material 3 Design & Architecture: updated app styling, enhanced banner and game selection components, and improved database migration (v1 → v2).
- Performance & Stability: eliminated fragment view memory leaks during navigation, fixed notification tap action to open the app, and optimized background workers.


# v0.2.1
- Smart Carousel & Game Visibility: customize which games appear via Settings or the quick-edit button at the end of the pills carousel.
- Mono-Mode (Single Game): when only one game is active, the pills carousel is completely hidden across all screens (Home, Journal, Piggy Bank, Statistics, Tracker), freeing up space for widgets.
- Default Startup Game: choose your favorite game to load immediately on app launch without manual switching.
- Smooth Fluid Animations: seamless container transitions for carousel expand/collapse, animated pill insertion/removal glide (DiffUtil), and zero-flicker selection.
- Android 8.0+ Notification Channels: separate system channels for "Subscription Reminders", "Daily Tasks", and "Important Events" with independent sound and vibration preferences.
- "Smart Silence": intelligent notification dispatching checks today's progress — if your dailies and subscription are already claimed, you won't be disturbed. Disabled games are silenced automatically.
- Pull Reordering in Journal: drag-and-drop pull reordering with smooth slide-in animations and instant pity recalculation.
- Precise Piggy Bank Currency Input: track exact currency amounts (Primogems, Stellar Jades, Polychromes) alongside pulls, featuring a quick-input dialog.
- Stability & Compatibility: fixed storage permissions on Android 8–9 (API ≤ 28), added local diagnostic file logger, and optimized database sync lifecycles.
- Piggy Bank Hotfix: cascading deduction of pulls and gems across all sources (including subscriptions and dailies), plus an option in the menu to clear auto-savings.

# v0.2.2
- In-App Help & FAQ: comprehensive visual guide explaining key GachaPoint features (Piggy Bank mechanics, Wish Journal, pity rules, database backups) located in the More menu.
- Interactive Empty States: informative illustrated placeholders in Journal, Piggy Bank, and Statistics offering quick-action buttons for seamless onboarding.
- Project Support: added a direct DonationAlerts link to the "About App" screen for anyone wishing to support future development.
- Future Date Guard: confirmation prompt prevents accidental marking of subscriptions or daily tasks on future calendar dates.
- Carousel & Navigation Stability: fixed carousel scroll conflicts when switching tabs and eliminated pill disappearance during fast navigation.
- Compact Screen Adaptability: polished layout margins, text wrapping, and dialog sizing for small-screen and high-density devices.
- Architecture & Database Optimization: streamlined Room initialization lifecycles, decoupled background WorkManager workers, and cleaned up unused dependencies.

# v0.3.0
- Promo Codes Aggregator: built-in hub for up-to-date codes sourced from an open repository, categorized into active, limited stream drops, and permanent codes. Features 1-tap copying, direct links to official redemption pages, and redeemed status tracking.
- Banner Schedule & Rerun Archive: comprehensive banner timeline across phases and patches, countdown timers for active banners, 5★ and 4★ character rosters with visual avatars, and historical rerun intervals.
- Full Honkai Impact 3rd Support: added 4th HoYoverse title with complete gacha logic, custom pity thresholds (90/100), Crystals currency, and Battlesuit Supply passes.
- Visual Character Catalog & Wish Avatars: item database with high-quality character portraits, autocompletion search suggestions in Journal, and automatic patch version tagging under each summon.
- Floating Island Navigation & Polished UI: modern elevated bottom navigation bar, harmonized Material 3 card styling, smoother game transitions, and elimination of progress gauge flicker.
- Express Onboarding: fast initial setup on first launch to easily pick active games and configure preferences in seconds.
- Enhanced Piggy Bank & Quick Converter: exact remainder currency tracking (+120 gems/jades/polychromes), built-in two-way currency converter, and refined cascade deductions for subscription/daily savings.
- Smart Notifications & Deep Linking: tapping notifications now navigates directly into the target screen and game context; added silent filtering for disabled games and timely alerts for promo codes and expiring banners.
- Dedicated Project Support Screen: new section in the More menu featuring an interactive Hall of Fame of supporters and options to contribute to ongoing development.
- Performance & Architecture: upgraded to Room database schema v5, implemented bandwidth-friendly HTTP caching (ETag / If-None-Match), and improved overall background worker reliability.

# v0.3.1
- Tracker & Subscriptions: fixed erroneous deletion of extended subscriptions during database sync, preserved daily statuses during batch updates, fixed `OLD_RECEIVED` day handling and bottom-sheet switch toggling, and isolated active subscription counts per game.
- Piggy Bank & Savings: switched auto-progress and deductions to exact gem accounting across manual, subscription, and daily buckets so spent remainders are never restored on resync; clamped additions near 100% target and prevented `int` overflow in converter previews.
- Badges & Notifications: filtered unviewed promo code and banner counts by enabled games, fixed inverted `isGameEnabled` check, replaced static `"NEW"` badges with exact `+N` counts, and refined `DataSyncWorker` reminder thresholds.
- Localization & Data Sync: completed RU/EN localization for banner reruns, catalog pools, feedback emails, and Genshin redemption URLs; synced updated catalog, promo codes, and Honkai Impact 3rd v1.0–v6.7+ banner history.
- Quality & Documentation: added unit test suites for `Preferences`, `CalendarRepository`, and `PiggyBankRepository`, and updated README screenshots.

# v0.3.2
- Search & Filtering: added in-content search and context-aware filtering across Journal (including a dedicated filter bottom sheet), Banners, and Promo Codes screens.
- Banners & Journal: labeled Chronicled Wish banners in the schedule, fixed Chronicled Wish banner resolution and separated 4★ character chips in Journal, and synced updated banner, catalog, and promo code assets.
- Tracker & Piggy Bank: pruned expired subscriptions from chains to allow replenishment up to the limit, resolved subscription overlaps and disappearing entries, fixed past-date recalculation, and prevented spent gem remainders from reappearing on sync.
- Database & Performance: upgraded to Room schema v6 with optimized queries and faster startup synchronization across Home, Calendar, Journal, and Promo Codes.
- UI & Theme Polish: refined the light theme palette and card glow gradients, unified game carousel alignment, improved empty states and offline notices, and refreshed layouts across Feedback, Help, Piggy Bank, and Settings.

# v0.3.3
### Added
- **What's New Sheet**: added a "What's New" modal bottom sheet triggered automatically after app updates (skipping fresh onboarding) and by tapping the version badge on the Home screen, with a direct link to the full update history on the website.
- **Active Subscription Restore**: added a flow to restore an active subscription by entering remaining days, including past-day handling and optional Piggy Bank spent-gems offset.
- **Expiring Promo Code Alerts**: added a `<24h` countdown badge for non-permanent promo codes expiring within 24 hours and grouped expiring promo alerts per game into a single summary notification in `DataSyncWorker`.
- **Coming Soon & Official Website Links**: added a Coming Soon bottom sheet in the More menu, a Knowledge Base card on the Help screen, a Data Sources bottom sheet on the About screen, and official website links across the app.

### Changed
- **Onboarding Redesign**: updated the welcome screen with three core feature highlights and quick `.db` backup restoration, switched game selection to a 2×2 grid with primary game pills, moved default reminder time to 21:00, and synchronized database warm-up.
- **Menu, Help, About & Feedback**: reorganized More menu sections, moved the feedback form into a modal bottom sheet, simplified Help and About layouts (extracting the Developer card), decluttered the Banners screen with game-specific labels, and replaced remaining `Toast` calls with hybrid feedback patterns.
- **Build, Backup & Data Sync**: updated organization links to `GachaPoint`, bumped AGP to 9.5.3, configured `backup_rules.xml` and `data_extraction_rules.xml`, and synced bundled offline JSON assets (`banners_schedule.json`, `weapon_banners.json`, `game_catalog.json`, `promocodes.json`), including ZZZ 3.4 data.

### Fixed
- **Tracker & Promocodes**: computed `subDaysRemaining` dynamically in `CalendarRepository.getDay()` from active subscription chains and prevented clearing the promo code list when tapping the already selected game pill in `PromocodesView`.
- **Stability & Worker Guards**: fixed potential context race in `PromocodesView`, guarded null ViewModel in `MainActivityView`, capped `DataSyncWorker` retries to 3 attempts, and guarded null banner IDs.
- **UI & Layout**: disabled `includeFontPadding` globally via theme `textViewStyle`, removed excess vertical spacing between filter chips, and fixed Home quick-action icon alignment, empty state placeholders, and game pill settings button alignment.

### Optimization
- **R8 & APK Size**: enabled R8 code minification (`isMinifyEnabled`) and resource shrinking (`isShrinkResources`) for release builds, disabled unused `viewBinding`, added Gson `@SerializedName` / ProGuard rules, and converted large PNG/JPG drawable assets to WebP.
- **Cold Start & Main-Thread Offloading**: moved repository warm-up, WorkManager periodic scheduling, and `AppLogger` file initialization off the main thread, and removed duplicate `updatePromocodesBadge()` call in `MainActivityView.onCreate()`.
- **JSON & Database Queries**: eliminated redundant full JSON DOM parsing on validated disk cache and HTTP 304 responses, added in-memory caching in `PromocodeRepository`, replaced regex `cleanKey()` in `CatalogRepository`, precomputed patch `epochDay` ranges in `BannerScheduleRepository`, and batched calendar DB queries (`getGameStatusesInYearRange()` and transactional batch updates).

# v0.3.4
### Added
- **Collaboration Banner Label**: added `isCollab()` in `BannerScheduleItem` and formatted `COLLAB` banners with a dedicated `Collaboration` label without a phase number in `BannersScheduleAdapter` and `BannerPickerAdapter`.
- **Past Subscription Warning**: added a confirmation dialog in `TrackerView` when adding a backdated subscription that has already expired before today, warning that it cannot be removed via the delete button.

### Changed
- **Support Screen Redesign**: replaced the boxed hero card with a centered hero section featuring a primary one-time Boosty tip button, moved Boosty subscription prices into right-aligned badges, updated tier descriptions, and wired direct Boosty links in `DonationView`.
- **Offline Data Sync**: updated bundled offline JSON assets (`banners_schedule.json`, `game_catalog.json`, `promocodes.json`).

### Fixed
- **Rerun History Calculation**: excluded announced/not-yet-started future banners from `BannerScheduleRepository.getDaysSinceLastRerun()` and `calculateCharacterRerunHistory()` (including the fallback branch), and added unit tests in `BannerScheduleRepositoryTest`.
- **UI & Layout Spacing**: increased Settings card row vertical padding to `@dimen/card_inner_padding` (`16dp`), increased bottom scroll clearance in Statistics (`96dp`) and Journal (`160dp`) to prevent floating buttons from overlapping content, anchored game pill carousels below wrapped headers in Statistics and Piggy Bank, and vertically centered the widget customization button label on Home.

# v0.4.0
### Added
- **UIGF/SRGF Import & Export**: added pull history import and export in UIGF and SRGF JSON formats (`UigfSrgfParser`, `UigfSrgfExporter`, `ImportHistoryBottomSheet`), backed by Room migration `6 → 7` (`record_id`, `uid`, `item_id`) and `WishMergeEngine` for previewing, deduplicating overlapping pulls, and recalculating 50/50 pity.
- **HoYoverse `getGachaLog` URL Import**: added direct pull history fetching via HoYoverse authkey links (`GachaLogApiClient`) with strict HTTPS and `.hoyoverse.com` / `.mihoyo.com` allowlist validation, disabled redirects, and a 4 MB response limit.
- **Batch Pull Entry**: added `BatchAddPullsBottomSheet` with configurable pull counts, rare drop slots, a full-width searchable character/weapon picker (`PickerDropAdapter`), and transactional batch inserts (`DatabaseRepository.addPullsBatch`).
- **Configurable 5★ Pity Goal**: added Hard, Soft, and Custom 5★ pity bar targets in Settings, reflected in the Journal pity dashboard and sticky collapsed bar.
- **Unit Test Coverage**: added unit tests for `WishMergeEngine`, `GachaLogApiClient`, `UigfSrgfParser`, `JsonDataLoader`, `DatabaseRepository` batch chunking, and `DailyChecklistItem`.

### Changed
- **Pull Journal Redesign**: refreshed the Journal screen with a sticky collapsed pity bar, collapsible header search bar, borderless banner selector (`ListPopupWindow`), date/patch-grouped pull cards with contiguous 3★ blocks, crossfade transitions on game/banner switches, and automatic hiding of empty `SPECIAL` banners.
- **Statistics Screen Redesign**: rebuilt Overall Statistics with Pulls and Economy tabs, banner-type filter chips, Pity & 50/50 luck assessment bars, 5★ pity distribution chart, and an updated `StatsReportGenerator` share card.
- **Settings & Unified Bottom Sheets**: reorganized Settings into General, Notifications, and Data sections with compact value badges and `Games & Order`; replaced framework `AlertDialog`, `NumberPicker`, and `MaterialDatePicker` with unified modal bottom sheets (`ConfirmBottomSheetDialog`, `WheelPickerView`, custom option/time/subscription sheets).
- **Home & Localization**: renamed the Home banner widget to `Current Banner` (`Текущий баннер`), updated What's New entries and `versionCode` 15 (`v0.4.0`), unified Project Sponsors terminology, and added Honkai Impact 3rd details in Help & Pity Goal.

### Fixed
- **Lifecycle, Insets & Flicker**: replaced `ConfirmBottomSheetDialog` `Runnable` callbacks with the `FragmentResult` API to survive configuration changes, fixed combined IME and navigation bar bottom sheet insets (`BottomSheetHelper`), eliminated screen/tab/game-switch flicker, and restored Piggy Bank / Home `NumberCountAnimator` progress animations.
- **Data, Threading & Stability**: added `BannerScheduleRepository.ensureLoaded()` startup guard, enforced 16 MB import / 8 MB JSON stream limits, hardened Gson `@SerializedName` annotations for R8, chunked `deletePullsBatch` in batches of 500, and fixed `StatisticsCalculator` luck-index alignment.

### Optimization
- **Architecture & Rendering**: reorganized `data`, `domain`, and `journal` packages, unified `RareType`, removed main-thread blocking calls, eliminated `DrawAllocation` in custom chart views, and cached item-type lookups during pull imports.

# v0.4.1
### Added
- **ZZZ `getGachaLogV3` Support**: allowed the `/getGachaLogV3` endpoint in `GachaLogApiClient` and preserved the source endpoint during pagination (keeping HSR `getLdGachaLog` intact).
- **Expanded Import Tests**: added unit tests in `GachaLogApiClientTest` covering ZZZ `getGachaLogV3` URLs, short script URLs, pagination without `begin_id`, unknown JSON fields, optional HSR collab non-zero `retcode` handling, stuck `end_id` loop guard, and rate-limit (`-110`) responses.

### Changed
- **Banner Picker Layout**: moved the banner date range to a second line in the banner picker card layout.
- **What's New Sheet**: updated `WhatsNewSheetDialog` entries (icon and RU/EN descriptions) for `v0.4.1`.

### Fixed
- **ZZZ Import Query Parameters**: stripped `begin_id` from paginated request URLs in `GachaLogApiClient.ParsedGachaUrl.buildPageUrl()` so it is not sent alongside `end_id`.
- **Import Sheet Tab State**: tracked `isUrlMode` in `ImportHistoryBottomSheet` so the URL/File containers remain synchronized with the selected segmented tab across preview, progress, and reset transitions.
- **Journal Game & Banner Sync**: restricted `JournalViewModel.commitPendingImport` refresh to `currentGameType == gameToCommit` so importing another or disabled game does not overwrite the active list, and synced `updatePillsVisibility()`, `onResume()`, `subTypeLiveData`, and `applyUiState()` in `JournalView` to refresh `tvBannerSelector`, dismiss stale banner popups, and clear previous `wishesLiveData` on load.
- **Banner Picker Sorting**: sorted the merged banner list in `BatchAddPullsBottomSheet.openBannerPicker()` by `startDate` descending (`LocalDate`), with numeric version and phase descending as tie-breakers, preventing Chronicled Wish banners from appearing above newer patches.
- **Active Game Propagation & Validation**: passed `game_type` in navigation arguments from `HomeView` cards (banners, piggy bank, promo codes), aligned `BannersView`/`BannersViewModel` and `PromocodesView`/`PromocodesViewModel` with `MainActivityView.getSubType()`, and validated selected games against `enabledGames` across `JournalView`/`JournalViewModel`, `StatisticsView`/`StatisticsViewModel`, `TrackerView`/`TrackerViewModel`, `PiggyBankView`/`PiggyBankViewModel`, and `BatchAddPullsBottomSheet`.
- **Home Screen Refresh**: removed the `isFirstLaunch = true` reset from `HomeView.onDestroyView()`, added `onHiddenChanged(false)` handling, and triggered `viewModel.loadData()` after closing `GamesConfigBottomSheetDialog` so data refreshes reliably on return.

# v0.4.2
### Changed
- **Statistics Title**: renamed the screen title from `Overall Statistics` to `Statistics`.
- **Edit Pull Sheet Selectors**: restyled both the rarity and drop outcome selectors as compact segmented cards matching `dialog_import_history`, with muted `badge_*_bg`/accent colors and smooth `TransitionManager` height/visibility animations.

### Fixed
- **ZZZ `getGachaLogV3` Pagination**: stopped aborting on `list.size() < PAGE_SIZE` for `getGachaLogV3` (server caps pages at 5 items while ignoring `size=20`), tracked seen record IDs per banner, capped pages at 1000, and stopped cleanly on empty list, no new records, or stuck `end_id`. Added unit tests covering 5-item pagination, duplicate/overlap handling, and regular `getGachaLog` short-page stops.
- **Custom Drop Rarity**: preserved the current `RareType` when entering a custom name outside the catalog in `JournalView`, added a conditional rarity selector shown only for custom items (hiding `3★` on `BANGBOO` banners), and synced the 50/50 outcome section on switch to `LEGENDARY`.
- **Edit Sheet Pickers Height**: fixed character and banner-by-date picker sheets expanding to full screen when opened from the Edit Pull sheet.
- **Single-Game Carousel Crash**: fixed a crash in `CarouselAnimator` and `PillsAdapter` when collapsing the game carousel to a single enabled game.

# v0.4.3 (2026-12-21)
### Added
- **Paimon.moe Import (Genshin Impact)**: added support for importing Genshin Impact wish history from Paimon.moe local data JSON exports, including duplicate detection against existing pulls and clear errors for empty or multi-account files.
- **WebView History URL Conversion**: pasting an official in-game WebView history link (including `#/log` fragments, quotes, or whitespace) now automatically converts it to the corresponding `getGachaLog` endpoint for Genshin Impact, Honkai: Star Rail, and Zenless Zone Zero.

### Changed
- **Subscription Limit**: raised the maximum active subscription duration from 180 days (6 passes) to 210 days (7 passes) across all supported games.
- **Journal Import/Export Icon**: replaced the swap arrows icon with a clearer download tray icon in the Pull Journal.
- **Feedback Screen**: removed the Google Form feedback channel.
- **Support Screen**: migrated donations from Boosty to CloudTips (one-time support without subscriptions), removed the Project Sponsors section, and added free ways to support the project (GitHub, Telegram, and Share).
- **What's New Sheet**: updated entries (RU/EN) for `v0.4.3`.

### Fixed
- **Floating Bottom Navigation Bar**: stabilized height and system bar insets so the bar stays compact and no longer stretches on narrow screens or with large font scales.
- **In-App Data Reset**: cleared Calendar, Promo Codes, and Piggy Bank in-memory caches and committed preference resets atomically so all sections work cleanly right after clearing data without restarting the app.

# v0.4.4 (2026-12-26)
### Changed
- **Performance & Cold Start**: optimized list rendering, statistics charts, promo code lookup caching, and cold-start loading order across Home, Journal, and Statistics.
- **Animations**: refined `NumberCountAnimator` progress bars, counters, and toggle animations for smoother transitions without flicker or stale frames.
- **List Headers & Scroll**: unloaded collapsible headers and improved scroll behavior across Pulls History, Banners, and Promo Codes.
- **Streaming UIGF/SRGF Exchange**: switched `UigfSrgfParser` and `UigfSrgfExporter` to Gson streaming (`JsonReader` / `JsonWriter`) to reduce memory usage on large wish histories.
- **What's New Sheet**: updated entries (RU/EN) for `v0.4.4`.

### Fixed
- **Cross-Tab Data Sync**: fixed `DataRevisionManager` propagation so edits and imports appear immediately across tabs without manual switching.
- **File Size Error Reporting**: properly surfaced `import_file_error_too_large` when streaming UIGF/SRGF import exceeds the file size limit.
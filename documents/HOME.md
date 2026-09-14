# Home

*Part of the [Solid Share documentation set](README.md).*

> Home is the first tab and the app's overview: what changed, what needs a decision, and the
> shortest path to the things you do most. Everything on it is read from data the app already
> holds on the device, so the page paints at once and works offline. The one sentence to remember:
> Home fetches nothing of its own except the inbox count; every card is another feature's cache.

## 1. Pod shape

Home owns nothing on the pod. It owns one table on the device, `recent_open` (`webId`,
`identifier`, `openedAt`), which records the files the user opened from the file browser or from
Home itself. Everything else it shows belongs to another feature: `cached_resource` for recent
files, the share index for the sharing card, the inbox feed for the badge, the two outboxes for
the sync strip, and each data module's `cached_entity` rows for its card.

## 2. Surface

**App:** `presentation/main/Home.kt` (the page and its state), `presentation/main/HomeCards.kt`
(one composable per card) and `presentation/main/HomeViewModel.kt` (the flows). Top to bottom:

| Piece | Shows | Reads | Tap |
|---|---|---|---|
| Greeting | Given name and avatar of the active account | `AuthRepository.activeProfileFlow` | — |
| Sync strip | "You're offline", "*n* changes waiting to upload", "*n* changes failed to sync", with *Retry* | `NetworkMonitor`, `FileRepository.observePendingUris` / `observeErrorUris`, `ModuleOutbox.observePendingCount` for every registered module | *Retry* asks `OutboxTrigger` to drain both queues |
| Quick actions | Upload · New folder · Scan, then every module action (Wallet adds *Add ticket*) | `SharedEntityRegistry.homeQuickActions()` | Upload and New folder queue into the pod root; Scan opens the scanner; a module action navigates to its route |
| Inbox row | "*n* unread · *n* requests", or "All caught up" | `NotificationsBadgeStore.state` | Opens the notifications hub; *Review* opens the Requests tab directly |
| Recent files | *Opened*: the last files opened. *Changed*: the files with the newest `lastModified` in the cache | `FileRepository.observeRecentlyOpened` / `observeRecentlyModified` | Opens the file; the folder icon opens its container on the Files tab |
| Module cards | The hub card each module contributes, with optional live content — Wallet shows the next upcoming pass | `SharedEntityRegistry.homeCards()` | The header opens the module; the content is the module's own |
| Sharing | The three newest shares received and the three newest resources shared by you | the shared `ShareViewModel` state | A received share opens as on the Share tab; a given one opens Manage access |

The strip only appears when there is something to say. The *Changed* list is honest about its
scope — the cache only knows the folders the user has visited — and its empty state says so.

**Library:** nothing directly; every read goes through an app repository.

## 3. How it flows

### Opening a recent file

1. `HomeViewModel.openFile` downloads through `FileRepository.downloadFile` (cache-first, as on
   Files) and records the open with `FileRepository.recordOpened`.
2. `Home` receives `Event.OpenFile` and hands the file to the system chooser through
   `Context.openDownloadedFile` (`presentation/util/OpenFile.kt`) — the one helper Files, Share,
   Notifications and Home all use.
3. The Room flow behind *Opened* emits the new order.

The file browser records the same way: `ContainerViewModel.onFileClick` calls `recordOpened` after
a successful download. Sending a copy and downloading to the device do not count as opens.
`recordOpened` keeps the fifty newest rows per WebID.

### Uploading from Home

1. The Upload tile launches the system file picker. New folder asks `HomeViewModel.rootFolderNames`
   for the cached names in the pod root, then shows the same `CreateNewFolderDialog` as Files.
2. Both resolve the root through `AuthRepository.getStorages(webId)` and enqueue on
   `OutboxRepository`, exactly as Files does, so the write queues offline and the Files tab shows
   the pending row when it is next opened.
3. A snackbar confirms ("Upload queued") with a *View* action that switches to the Files tab.

### A module card with content

`TicketSharedEntityUi.homeCard` carries `content = { onOpen -> WalletHomeCardContent(onOpen) }`.
That composable resolves its own `WalletHomeViewModel`, observes `TicketsRepository.observeTickets`,
splits upcoming from past with `splitUpcoming` — the same function the Wallet screen uses — and
renders the first upcoming pass as a `PassCard`. `Home` never imports the wallet package; the
architecture test fails the build if it does.

### Opening a received share

`Home` shares the tab-scoped `ShareViewModel` with the Share tab and calls its
`openReceivedShare`; `HandleShareOpenEvents` (`presentation/main/ShareOpenEvents.kt`) turns the
result into a chooser, a shared-container page or an entity route on both tabs. A share the owner
has since revoked switches to the Share tab, where the lost-access dialog lives.

## 4. Offline and failure behaviour

- Every card is cache-first. Offline, Home shows what the last session left in the database, and
  the sync strip says so.
- The inbox count is the one network read: `NotificationsBadgeStore.refresh()` on every resume,
  shared with the bell on the other tabs. A failed pull keeps the last count.
- Opening a file that is not cached needs the network; the failure is a snackbar built by
  `ErrorPresenter` for `AppOperation.OPEN_FILE`.
- Upload and New folder never fail for lack of network: they queue. They fail only when the
  account has no storage (`AppError.NoPodStorage`) or the queue write itself fails.
- *Retry* on the strip is a drain request, not a promise: a change that fails again stays counted.

## 5. Extension points

- **A module wants a Home card:** set `homeCard` on its `SharedEntityUi`, optionally with
  `content`. The content composable is the module's own and may resolve its own ViewModel.
- **A module wants a quick action:** add a `HomeQuickAction` to `homeQuickActions` on the same
  handler; `order` decides its place after the three generic tiles.
- **Another surface wants recent files:** `FileRepository.observeRecentlyOpened` and
  `observeRecentlyModified` take a limit and return domain items; nothing on Home is special.

Neither of the first two touches a generic file. A card that needs `Home.kt` itself to change is
the defect this page exists to prevent.

## 6. Tests

- `data/local/cache/RecentOpenDaoTest` — newest-first join with the resource cache; folders,
  pending-delete rows and files no longer cached are excluded; re-opening moves a file to the
  front; `trim` and the per-WebID purge.
- `data/local/cache/ResourceDaoTest` (`observeRecentlyModified…`) — files only, newest first,
  undated rows excluded.
- `data/local/cache/CacheMigrationTest` — `MIGRATION_7_8` adds `recent_open` empty and leaves the
  queues untouched; the migrated schema equals what Room itself generates.
- `data/repo/file/FileRepositoryCacheTest` (`recordOpened…`) — an open lands in the recent flow as
  a domain item.

## 7. Specifications

None. Home composes other features; their pod-facing behaviour is documented on their own pages.
